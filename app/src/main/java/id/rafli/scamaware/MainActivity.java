package id.rafli.scamaware;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonObject;

import id.rafli.scamaware.data.api.ApiClient;
import id.rafli.scamaware.data.session.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {

    // ==========================================
    // NAVIGATION BUTTONS
    // ==========================================

    private LinearLayout btnSettings;
    private LinearLayout btnMessageScanner;
    private LinearLayout btnUrlChecker;
    private LinearLayout btnEducation;
    private LinearLayout btnHistory;
    private LinearLayout btnScamReports;

    // ==========================================
    // USER INFORMATION
    // ==========================================

    private TextView tvWelcomeName;
    private TextView tvUserEmail;
    private TextView tvServerStatus;

    // ==========================================
    // DASHBOARD STATISTICS
    // ==========================================

    private TextView tvTotalScans;
    private TextView tvSafeScans;
    private TextView tvSuspiciousScans;
    private TextView tvScamScans;
    private TextView tvTotalReports;

    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        sessionManager = new SessionManager(this);

        initializeViews();
        setupNavigation();
    }

    // ==========================================
    // INITIALIZE VIEWS
    // ==========================================

    private void initializeViews() {

        // Navigation
        btnSettings = findViewById(R.id.btnSettings);
        btnMessageScanner = findViewById(R.id.btnMessageScanner);
        btnUrlChecker = findViewById(R.id.btnUrlChecker);
        btnEducation = findViewById(R.id.btnEducation);
        btnHistory = findViewById(R.id.btnHistory);
        btnScamReports = findViewById(R.id.btnScamReports);

        // User information
        tvWelcomeName = findViewById(R.id.tvWelcomeName);
        tvUserEmail = findViewById(R.id.tvUserEmail);
        tvServerStatus = findViewById(R.id.tvServerStatus);

        // Statistics
        tvTotalScans = findViewById(R.id.tvTotalScans);
        tvSafeScans = findViewById(R.id.tvSafeScans);
        tvSuspiciousScans = findViewById(R.id.tvSuspiciousScans);
        tvScamScans = findViewById(R.id.tvScamScans);
        tvTotalReports = findViewById(R.id.tvTotalReports);
    }

    // ==========================================
    // NAVIGATION
    // ==========================================

    private void setupNavigation() {

        // Settings
        btnSettings.setOnClickListener(v -> {
            startActivity(
                    new Intent(this, SettingsActivity.class)
            );
        });

        // Message Scanner
        btnMessageScanner.setOnClickListener(v -> {
            startActivity(
                    new Intent(this, MessageScannerActivity.class)
            );
        });

        // URL Checker
        btnUrlChecker.setOnClickListener(v -> {
            startActivity(
                    new Intent(this, URLCheckerActivity.class)
            );
        });

        // Cyber Education
        btnEducation.setOnClickListener(v -> {
            startActivity(
                    new Intent(this, EducationActivity.class)
            );
        });

        // Scan History
        btnHistory.setOnClickListener(v -> {
            startActivity(
                    new Intent(this, HistoryActivity.class)
            );
        });

        // Scam Reports
        btnScamReports.setOnClickListener(v -> {
            startActivity(
                    new Intent(this, ScamReportActivity.class)
            );
        });
    }

    // ==========================================
    // ACTIVITY RESUME
    // ==========================================

    @Override
    protected void onResume() {
        super.onResume();

        if (!sessionManager.isLoggedIn()) {
            redirectToLogin();
            return;
        }

        loadDashboard();
    }

    // ==========================================
    // LOAD DASHBOARD FROM LARAVEL
    // ==========================================

    private void loadDashboard() {

        String token = sessionManager.getToken();

        if (token == null || token.trim().isEmpty()) {
            redirectToLogin();
            return;
        }

        tvServerStatus.setText("Menghubungkan ke server...");

        ApiClient.getApiService()
                .getDashboard("Bearer " + token)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            Call<JsonObject> call,
                            Response<JsonObject> response
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (response.isSuccessful()
                                && response.body() != null) {

                            try {
                                updateDashboard(response.body());

                            } catch (Exception e) {

                                tvServerStatus.setText(
                                        "Format data server tidak sesuai"
                                );
                            }

                        } else if (response.code() == 401) {

                            sessionManager.clearSession();

                            Toast.makeText(
                                    MainActivity.this,
                                    "Sesi login berakhir. Silakan login kembali.",
                                    Toast.LENGTH_LONG
                            ).show();

                            redirectToLogin();

                        } else {

                            tvServerStatus.setText(
                                    "Server merespons HTTP " + response.code()
                            );
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<JsonObject> call,
                            Throwable t
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        tvServerStatus.setText(
                                "Tidak dapat terhubung ke server"
                        );

                        Toast.makeText(
                                MainActivity.this,
                                "Gagal mengambil dashboard: "
                                        + t.getLocalizedMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    // ==========================================
    // UPDATE DASHBOARD DATA
    // ==========================================

    private void updateDashboard(JsonObject response) {

        if (!response.has("data")
                || !response.get("data").isJsonObject()) {

            throw new IllegalStateException(
                    "Data dashboard tidak ditemukan"
            );
        }

        JsonObject data = response.getAsJsonObject("data");

        // ======================================
        // USER PROFILE
        // ======================================

        if (data.has("user")
                && data.get("user").isJsonObject()) {

            JsonObject user = data.getAsJsonObject("user");

            String name = getStringValue(user, "name");
            String email = getStringValue(user, "email");

            tvWelcomeName.setText("Halo, " + name + "!");
            tvUserEmail.setText(email);
        }

        // ======================================
        // SCAN STATISTICS
        // ======================================

        JsonObject scanStatistics = null;

        if (data.has("scan_statistics")
                && data.get("scan_statistics").isJsonObject()) {

            scanStatistics = data.getAsJsonObject("scan_statistics");
        }

        tvTotalScans.setText(
                getNumber(scanStatistics, "total")
        );

        tvSafeScans.setText(
                getNumber(scanStatistics, "safe")
        );

        tvSuspiciousScans.setText(
                getNumber(scanStatistics, "suspicious")
        );

        tvScamScans.setText(
                getNumber(scanStatistics, "scam")
        );

        // ======================================
        // REPORT STATISTICS
        // ======================================

        JsonObject reportStatistics = null;

        if (data.has("report_statistics")
                && data.get("report_statistics").isJsonObject()) {

            reportStatistics =
                    data.getAsJsonObject("report_statistics");
        }

        tvTotalReports.setText(
                getNumber(reportStatistics, "total") + " laporan"
        );

        // ======================================
        // SERVER STATUS
        // ======================================

        tvServerStatus.setText("● Terhubung ke server");
    }

    // ==========================================
    // GET JSON STRING SAFELY
    // ==========================================

    private String getStringValue(
            JsonObject object,
            String key
    ) {

        if (object == null
                || !object.has(key)
                || object.get(key).isJsonNull()) {

            return "-";
        }

        return object.get(key).getAsString();
    }

    // ==========================================
    // GET JSON NUMBER SAFELY
    // ==========================================

    private String getNumber(
            JsonObject object,
            String key
    ) {

        if (object == null
                || !object.has(key)
                || object.get(key).isJsonNull()) {

            return "0";
        }

        return object.get(key).getAsString();
    }

    // ==========================================
    // REDIRECT TO LOGIN
    // ==========================================

    private void redirectToLogin() {

        Intent intent = new Intent(
                MainActivity.this,
                LoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}
