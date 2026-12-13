package id.rafli.scamaware;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import id.rafli.scamaware.data.api.ApiClient;
import id.rafli.scamaware.data.api.ApiService;
import id.rafli.scamaware.data.session.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class URLCheckerActivity extends AppCompatActivity {

    private DatabaseHelper databaseHelper;
    private SessionManager sessionManager;
    private ApiService apiService;

    private EditText edtUrl;
    private LinearLayout btnAnalyzeUrl;
    private LinearLayout layoutUrlResult;

    private TextView txtUrlRiskLevel;
    private TextView txtUrlRiskScore;
    private TextView txtUrlIndicators;
    private TextView txtUrlRecommendation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_url_checker);

        databaseHelper = new DatabaseHelper(this);
        sessionManager = new SessionManager(this);
        apiService = ApiClient.getApiService();

        edtUrl = findViewById(R.id.edtUrl);
        btnAnalyzeUrl = findViewById(R.id.btnAnalyzeUrl);
        layoutUrlResult = findViewById(R.id.layoutUrlResult);

        txtUrlRiskLevel = findViewById(R.id.txtUrlRiskLevel);
        txtUrlRiskScore = findViewById(R.id.txtUrlRiskScore);
        txtUrlIndicators = findViewById(R.id.txtUrlIndicators);
        txtUrlRecommendation = findViewById(R.id.txtUrlRecommendation);

        btnAnalyzeUrl.setOnClickListener(v -> analyzeUrl());
    }

    private void analyzeUrl() {

        String input = edtUrl.getText().toString().trim();

        if (input.isEmpty()) {
            Toast.makeText(
                    this,
                    "Silakan masukkan URL terlebih dahulu.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        // Tambahkan HTTPS jika pengguna belum memasukkan protokol.
        String url = input;

        if (!url.matches("(?i)^https?://.*")) {
            url = "https://" + url;
        }

        final String finalUrl = url;

        // Validasi dasar URL di Android.
        Uri uri = Uri.parse(url);
        String scheme = uri.getScheme();
        String host = uri.getHost();

        if (host == null || host.isEmpty()
                || scheme == null
                || (!scheme.equalsIgnoreCase("http")
                && !scheme.equalsIgnoreCase("https"))) {

            Toast.makeText(
                    this,
                    "Format URL tidak valid.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        // Pastikan pengguna sudah login.
        if (!sessionManager.isLoggedIn()) {
            Toast.makeText(
                    this,
                    "Sesi login telah berakhir. Silakan login kembali.",
                    Toast.LENGTH_LONG
            ).show();

            redirectToLogin();
            return;
        }

        // Siapkan request JSON.
        JsonObject request = new JsonObject();
        request.addProperty("url", url);

        // Tampilkan status proses.
        btnAnalyzeUrl.setEnabled(false);
        btnAnalyzeUrl.setAlpha(0.6f);

        Toast.makeText(
                this,
                "Sedang menganalisis URL...",
                Toast.LENGTH_SHORT
        ).show();

        String token = "Bearer " + sessionManager.getToken();

        // Kirim URL ke Laravel API.
        apiService.scanUrl(token, request).enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    Call<JsonObject> call,
                    Response<JsonObject> response
            ) {

                btnAnalyzeUrl.setEnabled(true);
                btnAnalyzeUrl.setAlpha(1f);

                if (response.isSuccessful() && response.body() != null) {

                    JsonObject root = response.body();

                    boolean success = root.has("success")
                            && root.get("success").getAsBoolean();

                    if (!success) {
                        showApiError(
                                root.has("message")
                                        ? root.get("message").getAsString()
                                        : "Analisis URL gagal."
                        );
                        return;
                    }

                    if (!root.has("data")
                            || !root.getAsJsonObject("data").has("analysis")) {

                        showApiError("Format respons server tidak sesuai.");
                        return;
                    }

                    JsonObject data = root.getAsJsonObject("data");
                    JsonObject analysis = data.getAsJsonObject("analysis");

                    displayAnalysis(analysis, finalUrl);

                } else {

                    if (response.code() == 401) {
                        sessionManager.clearSession();
                        Toast.makeText(
                                URLCheckerActivity.this,
                                "Sesi login telah berakhir.",
                                Toast.LENGTH_LONG
                        ).show();
                        redirectToLogin();
                        return;
                    }

                    String errorMessage = "Gagal menganalisis URL.";

                    try {
                        if (response.errorBody() != null) {
                            JsonObject error = com.google.gson.JsonParser
                                    .parseString(response.errorBody().string())
                                    .getAsJsonObject();

                            if (error.has("message")) {
                                errorMessage = error.get("message").getAsString();
                            }
                        }
                    } catch (Exception ignored) {
                    }

                    showApiError(errorMessage);
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {

                btnAnalyzeUrl.setEnabled(true);
                btnAnalyzeUrl.setAlpha(1f);

                showApiError(
                        "Tidak dapat terhubung ke server. " +
                                "Periksa koneksi internet dan server Laravel."
                );
            }
        });
    }

    private void displayAnalysis(JsonObject analysis, String inputUrl) {

        String detectionResult = getStringValue(
                analysis, "detection_result", "safe"
        );

        String riskLevel = getStringValue(
                analysis, "risk_level", "low"
        );

        int riskScore = analysis.has("risk_score")
                ? analysis.get("risk_score").getAsInt()
                : 0;

        // Konversi tingkat risiko ke tampilan.
        String displayRisk;
        int riskColor;
        String recommendation;

        switch (riskLevel.toLowerCase()) {

            case "high":
                displayRisk = "HIGH RISK";
                riskColor = 0xFFF06464;

                recommendation =
                        "URL memiliki beberapa indikator berisiko tinggi. " +
                                "Jangan membuka tautan atau memasukkan informasi pribadi. " +
                                "Verifikasi alamat website melalui sumber resmi.";
                break;

            case "medium":
                displayRisk = "MEDIUM RISK";
                riskColor = 0xFFF2B84B;

                recommendation =
                        "URL memiliki indikator yang perlu diperiksa. " +
                                "Pastikan alamat domain benar dan verifikasi " +
                                "website melalui sumber resmi sebelum mengaksesnya.";
                break;

            default:
                displayRisk = "LOW RISK";
                riskColor = 0xFF28D17C;

                recommendation =
                        "Indikator risiko yang diperiksa relatif sedikit. " +
                                "Namun, hasil ini bukan jaminan bahwa website aman. " +
                                "Tetap berhati-hati sebelum memasukkan data pribadi.";
                break;
        }

        // Ambil indikator dari respons Laravel.
        StringBuilder indicatorData = new StringBuilder();

        if (analysis.has("explanation")
                && analysis.get("explanation").isJsonArray()) {

            JsonArray explanations =
                    analysis.getAsJsonArray("explanation");

            for (int i = 0; i < explanations.size(); i++) {
                indicatorData
                        .append("• ")
                        .append(explanations.get(i).getAsString())
                        .append("\n\n");
            }
        }

        if (indicatorData.length() == 0) {
            indicatorData.append(
                    "Tidak ditemukan karakteristik mencurigakan " +
                            "berdasarkan aturan deteksi yang tersedia."
            );
        }

        // Tampilkan hasil analisis.
        layoutUrlResult.setVisibility(View.VISIBLE);

        txtUrlRiskLevel.setText(displayRisk);
        txtUrlRiskLevel.setTextColor(riskColor);

        txtUrlRiskScore.setText(
                "Risk Score: " + riskScore + " / 100"
        );

        txtUrlIndicators.setText(
                indicatorData.toString().trim()
        );

        txtUrlRecommendation.setText(
                "RECOMMENDATION\n\n" + recommendation
        );

        // Tetap simpan salinan lokal ke SQLite.
        // Laravel juga sudah menyimpan hasil ke MySQL.
        boolean saved = databaseHelper.insertScanHistory(
                "URL",
                inputUrl,
                displayRisk,
                riskScore,
                indicatorData.toString().trim(),
                recommendation
        );

        if (saved) {
            Toast.makeText(
                    this,
                    "Analisis berhasil dan riwayat lokal tersimpan.",
                    Toast.LENGTH_SHORT
            ).show();
        } else {
            Toast.makeText(
                    this,
                    "Analisis berhasil. Riwayat lokal gagal disimpan.",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private String getStringValue(
            JsonObject object,
            String key,
            String defaultValue
    ) {
        if (object != null
                && object.has(key)
                && !object.get(key).isJsonNull()) {
            return object.get(key).getAsString();
        }

        return defaultValue;
    }

    private void showApiError(String message) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    private void redirectToLogin() {
        android.content.Intent intent =
                new android.content.Intent(
                        URLCheckerActivity.this,
                        LoginActivity.class
                );

        intent.setFlags(
                android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                        | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}
