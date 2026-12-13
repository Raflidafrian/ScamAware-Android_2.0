package id.rafli.scamaware;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import id.rafli.scamaware.data.api.ApiClient;
import id.rafli.scamaware.data.session.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MessageScannerActivity extends AppCompatActivity {

    private DatabaseHelper databaseHelper;
    private SessionManager sessionManager;

    private EditText edtMessage;
    private LinearLayout btnAnalyzeMessage;
    private LinearLayout layoutResult;

    private TextView txtRiskLevel;
    private TextView txtRiskScore;
    private TextView txtIndicators;
    private TextView txtRecommendation;

    private boolean isAnalyzing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_message_scanner);

        databaseHelper = new DatabaseHelper(this);
        sessionManager = new SessionManager(this);

        initializeViews();

        btnAnalyzeMessage.setOnClickListener(v -> analyzeMessage());
    }

    private void initializeViews() {

        edtMessage = findViewById(R.id.edtMessage);
        btnAnalyzeMessage = findViewById(R.id.btnAnalyzeMessage);
        layoutResult = findViewById(R.id.layoutResult);

        txtRiskLevel = findViewById(R.id.txtRiskLevel);
        txtRiskScore = findViewById(R.id.txtRiskScore);
        txtIndicators = findViewById(R.id.txtIndicators);
        txtRecommendation = findViewById(R.id.txtRecommendation);
    }

    // ==========================================
    // ANALYZE MESSAGE
    // ==========================================

    private void analyzeMessage() {

        if (isAnalyzing) {
            return;
        }

        String message = edtMessage.getText().toString().trim();

        if (message.isEmpty()) {
            edtMessage.setError("Pesan harus diisi");
            edtMessage.requestFocus();
            return;
        }

        if (message.length() < 3) {
            edtMessage.setError("Pesan minimal 3 karakter");
            edtMessage.requestFocus();
            return;
        }

        if (message.length() > 10000) {
            edtMessage.setError("Pesan maksimal 10.000 karakter");
            return;
        }

        String token = sessionManager.getToken();

        if (token == null || token.trim().isEmpty()) {
            redirectToLogin();
            return;
        }

        sendMessageToServer(message, token);
    }

    // ==========================================
    // SEND MESSAGE TO LARAVEL API
    // ==========================================

    private void sendMessageToServer(String message, String token) {

        isAnalyzing = true;
        btnAnalyzeMessage.setEnabled(false);
        btnAnalyzeMessage.setAlpha(0.5f);

        Toast.makeText(
                this,
                "Sedang menganalisis pesan...",
                Toast.LENGTH_SHORT
        ).show();

        JsonObject request = new JsonObject();
        request.addProperty("message", message);

        ApiClient.getApiService()
                .scanMessage("Bearer " + token, request)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            Call<JsonObject> call,
                            Response<JsonObject> response
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        isAnalyzing = false;
                        btnAnalyzeMessage.setEnabled(true);
                        btnAnalyzeMessage.setAlpha(1f);

                        if (response.isSuccessful()
                                && response.body() != null) {

                            try {
                                handleAnalysisResponse(
                                        response.body(),
                                        message
                                );

                            } catch (Exception e) {

                                Toast.makeText(
                                        MessageScannerActivity.this,
                                        "Format hasil analisis tidak sesuai.",
                                        Toast.LENGTH_LONG
                                ).show();
                            }

                        } else if (response.code() == 401) {

                            sessionManager.clearSession();

                            Toast.makeText(
                                    MessageScannerActivity.this,
                                    "Sesi login berakhir. Silakan login kembali.",
                                    Toast.LENGTH_LONG
                            ).show();

                            redirectToLogin();

                        } else {

                            String errorMessage =
                                    "Analisis gagal. HTTP "
                                            + response.code();

                            try {
                                if (response.errorBody() != null) {
                                    String errorBody =
                                            response.errorBody().string();

                                    JsonObject errorJson =
                                            com.google.gson.JsonParser
                                                    .parseString(errorBody)
                                                    .getAsJsonObject();

                                    if (errorJson.has("message")) {
                                        errorMessage =
                                                errorJson.get("message")
                                                        .getAsString();
                                    }
                                }
                            } catch (Exception ignored) {
                                // Gunakan pesan error default.
                            }

                            Toast.makeText(
                                    MessageScannerActivity.this,
                                    errorMessage,
                                    Toast.LENGTH_LONG
                            ).show();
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

                        isAnalyzing = false;
                        btnAnalyzeMessage.setEnabled(true);
                        btnAnalyzeMessage.setAlpha(1f);

                        Toast.makeText(
                                MessageScannerActivity.this,
                                "Tidak dapat terhubung ke server: "
                                        + t.getLocalizedMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    // ==========================================
    // HANDLE RESPONSE FROM LARAVEL
    // ==========================================

    private void handleAnalysisResponse(
            JsonObject response,
            String originalMessage
    ) {

        if (!response.has("success")
                || !response.get("success").getAsBoolean()) {

            throw new IllegalStateException(
                    "Analisis tidak berhasil."
            );
        }

        JsonObject data = response.getAsJsonObject("data");

        if (data == null || !data.has("analysis")) {
            throw new IllegalStateException(
                    "Data analisis tidak ditemukan."
            );
        }

        JsonObject analysis = data.getAsJsonObject("analysis");

        String detectionResult =
                analysis.get("detection_result").getAsString();

        String riskLevel =
                analysis.get("risk_level").getAsString();

        int riskScore =
                analysis.get("risk_score").getAsInt();

        JsonArray explanation =
                analysis.getAsJsonArray("explanation");

        // ======================================
        // FORMAT RISK LEVEL
        // ======================================

        String displayRisk;
        int riskColor;

        switch (riskLevel.toLowerCase()) {

            case "high":
                displayRisk = "HIGH RISK";
                riskColor = Color.rgb(240, 100, 100);
                break;

            case "medium":
                displayRisk = "MEDIUM RISK";
                riskColor = Color.rgb(242, 184, 75);
                break;

            default:
                displayRisk = "LOW RISK";
                riskColor = Color.rgb(40, 209, 124);
                break;
        }

        // ======================================
        // FORMAT EXPLANATION
        // ======================================

        StringBuilder indicatorBuilder = new StringBuilder();

        if (explanation != null && explanation.size() > 0) {

            for (int i = 0; i < explanation.size(); i++) {

                indicatorBuilder
                        .append("• ")
                        .append(explanation.get(i).getAsString())
                        .append("\n\n");
            }

        } else {

            indicatorBuilder.append(
                    "Tidak ditemukan indikator mencurigakan."
            );
        }

        String indicatorText = indicatorBuilder.toString().trim();

        // ======================================
        // RECOMMENDATION
        // ======================================

        String recommendation;

        switch (detectionResult.toLowerCase()) {

            case "scam":

                recommendation =
                        "WASPADA! Pesan terindikasi sebagai penipuan. "
                                + "Jangan klik tautan, jangan berikan OTP, PIN, "
                                + "atau password, dan jangan melakukan transfer. "
                                + "Verifikasi informasi melalui saluran resmi.";

                break;

            case "suspicious":

                recommendation =
                        "Berhati-hatilah. Pesan memiliki beberapa indikator "
                                + "mencurigakan. Periksa identitas pengirim dan "
                                + "verifikasi informasi melalui saluran resmi "
                                + "sebelum melakukan tindakan.";

                break;

            default:

                recommendation =
                        "Tidak ditemukan pola mencurigakan yang cukup "
                                + "berdasarkan aturan deteksi yang tersedia. "
                                + "Namun, hasil ini bukan jaminan bahwa pesan aman. "
                                + "Tetap periksa identitas pengirim.";

                break;
        }

        // ======================================
        // DISPLAY RESULT
        // ======================================

        layoutResult.setVisibility(LinearLayout.VISIBLE);

        txtRiskLevel.setText(displayRisk);
        txtRiskLevel.setTextColor(riskColor);

        txtRiskScore.setText(
                "Risk Score: " + riskScore + " / 100"
        );

        txtIndicators.setText(indicatorText);

        txtRecommendation.setText(
                "RECOMMENDATION\n\n" + recommendation
        );

        // ======================================
        // SAVE RESULT TO LOCAL SQLITE
        // ======================================

        boolean saved = false;

        try {

            saved = databaseHelper.insertScanHistory(
                    "MESSAGE",
                    originalMessage,
                    displayRisk,
                    riskScore,
                    indicatorText,
                    recommendation
            );

        } catch (Exception e) {

            // Hasil tetap ditampilkan walaupun SQLite gagal.
        }

        if (saved) {

            Toast.makeText(
                    this,
                    "Analisis berhasil dan salinan tersimpan di perangkat.",
                    Toast.LENGTH_LONG
            ).show();

        } else {

            Toast.makeText(
                    this,
                    "Analisis berhasil. Riwayat tersimpan di server, "
                            + "tetapi penyimpanan lokal gagal.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    // ==========================================
    // REDIRECT TO LOGIN
    // ==========================================

    private void redirectToLogin() {

        Intent intent = new Intent(
                MessageScannerActivity.this,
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
