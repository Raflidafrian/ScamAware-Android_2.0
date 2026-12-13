package id.rafli.scamaware;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import id.rafli.scamaware.data.api.ApiClient;
import id.rafli.scamaware.data.session.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {

    private static final String LOCAL_NETWORK_PERMISSION =
            "android.permission.ACCESS_LOCAL_NETWORK";

    private EditText etEmail;
    private EditText etPassword;

    private Button btnLogin;
    private TextView tvGoRegister;

    private SessionManager sessionManager;

    private boolean isLoggingIn = false;

    private Call<JsonObject> loginCall;

    private Runnable pendingLoginAction;

    // ==========================================
    // LOCAL NETWORK PERMISSION
    // ==========================================

    private final ActivityResultLauncher<String>
            localNetworkPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    isGranted -> {

                        if (isGranted) {

                            Toast.makeText(
                                    this,
                                    "Izin jaringan lokal diberikan.",
                                    Toast.LENGTH_SHORT
                            ).show();

                            if (pendingLoginAction != null) {

                                Runnable action = pendingLoginAction;
                                pendingLoginAction = null;

                                action.run();
                            }

                        } else {

                            pendingLoginAction = null;

                            Toast.makeText(
                                    this,
                                    "Izin jaringan lokal diperlukan "
                                            + "untuk terhubung ke server.",
                                    Toast.LENGTH_LONG
                            ).show();

                            resetLoginButton();
                        }
                    }
            );

    // ==========================================
    // ON CREATE
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        // Periksa apakah pengguna masih memiliki sesi aktif.
        if (sessionManager.isLoggedIn()) {

            openDashboard();
            return;
        }

        setContentView(R.layout.activity_login);

        initializeViews();

        setupListeners();
    }

    // ==========================================
    // INITIALIZE VIEWS
    // ==========================================

    private void initializeViews() {

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);

        btnLogin = findViewById(R.id.btnLogin);
        tvGoRegister = findViewById(R.id.tvGoRegister);
    }

    // ==========================================
    // SETUP LISTENERS
    // ==========================================

    private void setupListeners() {

        btnLogin.setOnClickListener(v -> login());

        tvGoRegister.setOnClickListener(v -> {

            Intent intent = new Intent(
                    LoginActivity.this,
                    RegisterActivity.class
            );

            startActivity(intent);
        });
    }

    // ==========================================
    // CHECK LOCAL NETWORK PERMISSION
    // ==========================================

    private void ensureLocalNetworkPermission(Runnable action) {

        // Android versi sebelum API 37 tidak meminta
        // permission local network ini.
        if (Build.VERSION.SDK_INT < 37) {

            action.run();
            return;
        }

        if (checkSelfPermission(LOCAL_NETWORK_PERMISSION)
                == PackageManager.PERMISSION_GRANTED) {

            action.run();

        } else {

            pendingLoginAction = action;

            localNetworkPermissionLauncher.launch(
                    LOCAL_NETWORK_PERMISSION
            );
        }
    }

    // ==========================================
    // LOGIN VALIDATION
    // ==========================================

    private void login() {

        if (isLoggingIn) {
            return;
        }

        String email = etEmail.getText()
                .toString()
                .trim();

        String password = etPassword.getText()
                .toString();

        // Validasi email kosong.
        if (email.isEmpty()) {

            etEmail.setError("Email wajib diisi");
            etEmail.requestFocus();
            return;
        }

        // Validasi format email.
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            etEmail.setError("Format email tidak valid");
            etEmail.requestFocus();
            return;
        }

        // Validasi password kosong.
        if (password.isEmpty()) {

            etPassword.setError("Password wajib diisi");
            etPassword.requestFocus();
            return;
        }

        ensureLocalNetworkPermission(
                () -> sendLoginRequest(email, password)
        );
    }

    // ==========================================
    // SEND LOGIN REQUEST
    // ==========================================

    private void sendLoginRequest(
            String email,
            String password
    ) {

        if (isLoggingIn || isFinishing() || isDestroyed()) {
            return;
        }

        isLoggingIn = true;

        btnLogin.setEnabled(false);
        btnLogin.setText("MEMPROSES...");

        JsonObject request = new JsonObject();

        request.addProperty("email", email);
        request.addProperty("password", password);

        loginCall = ApiClient.getApiService()
                .login(request);

        loginCall.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    Call<JsonObject> call,
                    Response<JsonObject> response
            ) {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                resetLoginButton();

                if (response.isSuccessful()
                        && response.body() != null) {

                    handleLoginSuccess(response.body());

                } else {

                    showApiError(response);
                }
            }

            @Override
            public void onFailure(
                    Call<JsonObject> call,
                    Throwable t
            ) {

                if (call.isCanceled()
                        || isFinishing()
                        || isDestroyed()) {
                    return;
                }

                resetLoginButton();

                String errorMessage = t.getLocalizedMessage();

                if (errorMessage == null
                        || errorMessage.trim().isEmpty()) {

                    errorMessage = "Periksa koneksi jaringan kamu.";
                }

                Toast.makeText(
                        LoginActivity.this,
                        "Gagal terhubung ke server: " + errorMessage,
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    // ==========================================
    // HANDLE LOGIN SUCCESS
    // ==========================================

    private void handleLoginSuccess(JsonObject response) {

        try {

            // Mendukung respons Laravel dengan pembungkus data
            // maupun respons langsung.

            JsonObject data = response;

            if (response.has("data")
                    && response.get("data").isJsonObject()) {

                data = response.getAsJsonObject("data");
            }

            // Periksa keberadaan token dan user.
            if (!data.has("token")
                    || data.get("token").isJsonNull()
                    || !data.has("user")
                    || !data.get("user").isJsonObject()) {

                Toast.makeText(
                        this,
                        "Token atau data pengguna tidak ditemukan.",
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

            // Ambil token autentikasi.
            String token = data.get("token").getAsString();

            if (token == null || token.trim().isEmpty()) {

                Toast.makeText(
                        this,
                        "Token autentikasi tidak valid.",
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

            JsonObject user = data.getAsJsonObject("user");

            // Validasi data pengguna.
            if (!user.has("id")
                    || user.get("id").isJsonNull()
                    || !user.has("name")
                    || user.get("name").isJsonNull()
                    || !user.has("email")
                    || user.get("email").isJsonNull()) {

                Toast.makeText(
                        this,
                        "Data pengguna dari server tidak lengkap.",
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

            // Ambil ID pengguna.
            int userId = user.get("id").getAsInt();

            if (userId <= 0) {

                Toast.makeText(
                        this,
                        "ID pengguna tidak valid.",
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

            // Ambil nama pengguna.
            String name = user.get("name").getAsString();

            // Ambil email pengguna.
            String userEmail = user.get("email").getAsString();

            // Ambil role dari Laravel.
            String role = "user";

            if (user.has("role")
                    && !user.get("role").isJsonNull()) {

                String serverRole = user.get("role").getAsString();

                if (serverRole != null
                        && !serverRole.trim().isEmpty()) {

                    role = serverRole.trim().toLowerCase();
                }
            }

            // Simpan sesi pengguna.
            sessionManager.saveSession(
                    token,
                    userId,
                    name,
                    userEmail,
                    role
            );

            Toast.makeText(
                    this,
                    "Login berhasil. Selamat datang, " + name,
                    Toast.LENGTH_LONG
            ).show();

            // Arahkan berdasarkan role pengguna.
            openDashboard();

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Gagal membaca respons server: "
                            + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    // ==========================================
    // HANDLE API ERROR
    // ==========================================

    private void showApiError(Response<JsonObject> response) {

        String message =
                "Login gagal. Periksa email dan password.";

        try {

            if (response.errorBody() != null) {

                String errorJson =
                        response.errorBody().string();

                JsonObject error = JsonParser
                        .parseString(errorJson)
                        .getAsJsonObject();

                if (error.has("message")
                        && !error.get("message").isJsonNull()) {

                    message = error.get("message")
                            .getAsString();
                }
            }

        } catch (Exception ignored) {

            // Gunakan pesan default.
        }

        Toast.makeText(
                this,
                "HTTP " + response.code() + ": " + message,
                Toast.LENGTH_LONG
        ).show();
    }

    // ==========================================
    // RESET LOGIN BUTTON
    // ==========================================

    private void resetLoginButton() {

        isLoggingIn = false;

        if (btnLogin != null) {

            btnLogin.setEnabled(true);
            btnLogin.setText("LOGIN");
        }
    }

    // ==========================================
    // OPEN DASHBOARD BASED ON ROLE
    // ==========================================

    private void openDashboard() {

        Intent intent;

        if (sessionManager.isAdmin()) {

            // Dashboard administrator.
            intent = new Intent(
                    LoginActivity.this,
                    AdminDashboardActivity.class
            );

        } else {

            // Dashboard pengguna biasa.
            intent = new Intent(
                    LoginActivity.this,
                    MainActivity.class
            );
        }

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    // ==========================================
    // ACTIVITY DESTROYED
    // ==========================================

    @Override
    protected void onDestroy() {

        if (loginCall != null) {

            loginCall.cancel();
            loginCall = null;
        }

        pendingLoginAction = null;

        super.onDestroy();
    }
}
