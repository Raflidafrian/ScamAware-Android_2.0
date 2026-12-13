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

public class RegisterActivity extends AppCompatActivity {

    private static final String LOCAL_NETWORK_PERMISSION =
            "android.permission.ACCESS_LOCAL_NETWORK";

    private EditText etName;
    private EditText etEmail;
    private EditText etPassword;
    private EditText etPasswordConfirmation;

    private Button btnRegister;
    private TextView tvGoLogin;

    private SessionManager sessionManager;

    private boolean isRegistering = false;

    private Runnable pendingNetworkAction;

    private Call<JsonObject> connectionCall;
    private Call<JsonObject> registerCall;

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

                            if (pendingNetworkAction != null) {

                                Runnable action = pendingNetworkAction;
                                pendingNetworkAction = null;

                                action.run();
                            }

                        } else {

                            pendingNetworkAction = null;

                            Toast.makeText(
                                    this,
                                    "Izin jaringan lokal diperlukan "
                                            + "untuk mengakses server.",
                                    Toast.LENGTH_LONG
                            ).show();

                            resetRegisterButton();
                        }
                    }
            );

    // ==========================================
    // ON CREATE
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_register);

        sessionManager = new SessionManager(this);

        initializeViews();

        setupListeners();

        ensureLocalNetworkPermission(this::testApiConnection);
    }

    // ==========================================
    // INITIALIZE VIEWS
    // ==========================================

    private void initializeViews() {

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);

        etPasswordConfirmation =
                findViewById(R.id.etPasswordConfirmation);

        btnRegister = findViewById(R.id.btnRegister);
        tvGoLogin = findViewById(R.id.tvGoLogin);
    }

    // ==========================================
    // SETUP LISTENERS
    // ==========================================

    private void setupListeners() {

        btnRegister.setOnClickListener(v -> register());

        tvGoLogin.setOnClickListener(v -> finish());
    }

    // ==========================================
    // CHECK LOCAL NETWORK PERMISSION
    // ==========================================

    private void ensureLocalNetworkPermission(Runnable action) {

        if (Build.VERSION.SDK_INT < 37) {

            action.run();
            return;
        }

        if (checkSelfPermission(LOCAL_NETWORK_PERMISSION)
                == PackageManager.PERMISSION_GRANTED) {

            action.run();

        } else {

            pendingNetworkAction = action;

            localNetworkPermissionLauncher.launch(
                    LOCAL_NETWORK_PERMISSION
            );
        }
    }

    // ==========================================
    // TEST API CONNECTION
    // ==========================================

    private void testApiConnection() {

        if (isFinishing() || isDestroyed()) {
            return;
        }

        if (connectionCall != null && !connectionCall.isCanceled()) {
            connectionCall.cancel();
        }

        connectionCall = ApiClient.getApiService()
                .testConnection();

        connectionCall.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    Call<JsonObject> call,
                    Response<JsonObject> response
            ) {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                if (response.isSuccessful()) {

                    Toast.makeText(
                            RegisterActivity.this,
                            "Koneksi API berhasil. HTTP "
                                    + response.code(),
                            Toast.LENGTH_LONG
                    ).show();

                } else {

                    Toast.makeText(
                            RegisterActivity.this,
                            "Server merespons HTTP "
                                    + response.code(),
                            Toast.LENGTH_LONG
                    ).show();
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

                Toast.makeText(
                        RegisterActivity.this,
                        "Koneksi API gagal: "
                                + t.getLocalizedMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    // ==========================================
    // REGISTER VALIDATION
    // ==========================================

    private void register() {

        if (isRegistering) {
            return;
        }

        String name = etName.getText()
                .toString()
                .trim();

        String email = etEmail.getText()
                .toString()
                .trim();

        String password = etPassword.getText()
                .toString();

        String confirmation = etPasswordConfirmation
                .getText()
                .toString();

        // Validasi nama
        if (name.isEmpty()) {

            etName.setError("Nama lengkap wajib diisi");
            etName.requestFocus();
            return;
        }

        // Validasi email
        if (email.isEmpty()
                || !Patterns.EMAIL_ADDRESS
                .matcher(email)
                .matches()) {

            etEmail.setError("Masukkan alamat email yang valid");
            etEmail.requestFocus();
            return;
        }

        // Validasi password
        if (password.length() < 8) {

            etPassword.setError(
                    "Password minimal 8 karakter"
            );

            etPassword.requestFocus();
            return;
        }

        // Validasi konfirmasi password
        if (!password.equals(confirmation)) {

            etPasswordConfirmation.setError(
                    "Konfirmasi password tidak cocok"
            );

            etPasswordConfirmation.requestFocus();
            return;
        }

        ensureLocalNetworkPermission(
                () -> sendRegisterRequest(
                        name,
                        email,
                        password,
                        confirmation
                )
        );
    }

    // ==========================================
    // SEND REGISTER REQUEST
    // ==========================================

    private void sendRegisterRequest(
            String name,
            String email,
            String password,
            String confirmation
    ) {

        if (isRegistering || isFinishing() || isDestroyed()) {
            return;
        }

        isRegistering = true;

        btnRegister.setEnabled(false);
        btnRegister.setText("MEMPROSES...");

        JsonObject request = new JsonObject();

        request.addProperty("name", name);
        request.addProperty("email", email);
        request.addProperty("password", password);

        request.addProperty(
                "password_confirmation",
                confirmation
        );

        // Tidak mengirim role dari Android.
        // Role user harus ditetapkan oleh Laravel.

        registerCall = ApiClient.getApiService()
                .register(request);

        registerCall.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    Call<JsonObject> call,
                    Response<JsonObject> response
            ) {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                resetRegisterButton();

                if (response.isSuccessful()
                        && response.body() != null) {

                    handleRegisterSuccess(response.body());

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

                resetRegisterButton();

                Toast.makeText(
                        RegisterActivity.this,
                        "Gagal menghubungi server: "
                                + t.getLocalizedMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    // ==========================================
    // HANDLE REGISTER SUCCESS
    // ==========================================

    private void handleRegisterSuccess(JsonObject response) {

        try {

            JsonObject data;

            if (response.has("data")
                    && response.get("data").isJsonObject()) {

                data = response.getAsJsonObject("data");

            } else {

                data = response;
            }

            // Periksa token dan user
            if (!data.has("token")
                    || data.get("token").isJsonNull()
                    || !data.has("user")
                    || !data.get("user").isJsonObject()) {

                Toast.makeText(
                        this,
                        "Registrasi berhasil, tetapi token "
                                + "atau data pengguna tidak ditemukan.",
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

            String token = data.get("token").getAsString();

            if (token.trim().isEmpty()) {

                Toast.makeText(
                        this,
                        "Token autentikasi tidak valid.",
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

            JsonObject user = data.getAsJsonObject("user");

            // Periksa data pengguna
            if (!user.has("id")
                    || !user.has("name")
                    || !user.has("email")
                    || user.get("id").isJsonNull()
                    || user.get("name").isJsonNull()
                    || user.get("email").isJsonNull()) {

                Toast.makeText(
                        this,
                        "Data pengguna dari server tidak lengkap.",
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

            int userId = user.get("id").getAsInt();

            String userName = user.get("name").getAsString();

            String userEmail = user.get("email").getAsString();

            // Ambil role dari server.
            // Jika tidak tersedia, gunakan user.
            String role = user.has("role")
                    && !user.get("role").isJsonNull()
                    ? user.get("role").getAsString()
                    : "user";

            // Keamanan: registrasi publik tidak boleh
            // menghasilkan akun administrator.
            if (!"user".equalsIgnoreCase(role)) {

                Toast.makeText(
                        this,
                        "Role akun hasil registrasi tidak valid. "
                                + "Hubungi administrator.",
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

            // Simpan sesi pengguna
            sessionManager.saveSession(
                    token,
                    userId,
                    userName,
                    userEmail,
                    role
            );

            Toast.makeText(
                    this,
                    "Registrasi berhasil! Selamat datang, "
                            + userName,
                    Toast.LENGTH_LONG
            ).show();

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
                "Registrasi gagal. Silakan periksa data kamu.";

        try {

            if (response.errorBody() != null) {

                String errorJson = response.errorBody().string();

                JsonObject error = JsonParser
                        .parseString(errorJson)
                        .getAsJsonObject();

                if (error.has("message")
                        && !error.get("message").isJsonNull()) {

                    message = error.get("message").getAsString();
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
    // RESET REGISTER BUTTON
    // ==========================================

    private void resetRegisterButton() {

        isRegistering = false;

        if (btnRegister != null) {

            btnRegister.setEnabled(true);
            btnRegister.setText("BUAT AKUN");
        }
    }

    // ==========================================
    // OPEN DASHBOARD
    // ==========================================

    private void openDashboard() {

        Intent intent = new Intent(
                RegisterActivity.this,
                MainActivity.class
        );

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

        if (connectionCall != null) {
            connectionCall.cancel();
        }

        if (registerCall != null) {
            registerCall.cancel();
        }

        super.onDestroy();
    }
}
