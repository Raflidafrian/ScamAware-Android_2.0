package id.rafli.scamaware;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import id.rafli.scamaware.data.api.ApiClient;
import id.rafli.scamaware.data.api.ApiService;
import id.rafli.scamaware.data.session.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HistoryActivity extends AppCompatActivity {

    // ==========================================
    // UI COMPONENTS
    // ==========================================

    private LinearLayout layoutHistoryList;
    private LinearLayout layoutEmptyHistory;

    private TextView txtHistoryCount;
    private TextView txtEmptyHistory;

    private Button btnClearHistory;

    // ==========================================
    // API AND SESSION
    // ==========================================

    private SessionManager sessionManager;
    private ApiService apiService;

    // ==========================================
    // STATE
    // ==========================================

    private int totalHistory = 0;
    private boolean isLoading = false;
    private boolean isDeleting = false;

    // ==========================================
    // ON CREATE
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        initializeComponents();

        sessionManager = new SessionManager(this);
        apiService = ApiClient.getApiService();

        btnClearHistory.setEnabled(false);
        btnClearHistory.setAlpha(0.5f);

        btnClearHistory.setOnClickListener(v -> confirmDeleteAll());
    }

    // ==========================================
    // INITIALIZE COMPONENTS
    // ==========================================

    private void initializeComponents() {

        layoutHistoryList = findViewById(R.id.layoutHistoryList);
        layoutEmptyHistory = findViewById(R.id.layoutEmptyHistory);

        txtHistoryCount = findViewById(R.id.txtHistoryCount);
        txtEmptyHistory = findViewById(R.id.txtEmptyHistory);

        btnClearHistory = findViewById(R.id.btnClearHistory);
    }

    // ==========================================
    // ON RESUME
    // ==========================================

    @Override
    protected void onResume() {
        super.onResume();

        if (sessionManager == null) {
            return;
        }

        if (!sessionManager.isLoggedIn()) {
            redirectToLogin();
            return;
        }

        loadHistory();
    }

    // ==========================================
    // LOAD HISTORY FROM LARAVEL API
    // ==========================================

    private void loadHistory() {

        if (isLoading || isDeleting) {
            return;
        }

        if (!sessionManager.isLoggedIn()
                || sessionManager.getToken() == null
                || sessionManager.getToken().isEmpty()) {

            redirectToLogin();
            return;
        }

        isLoading = true;

        btnClearHistory.setEnabled(false);
        btnClearHistory.setAlpha(0.5f);

        layoutHistoryList.removeAllViews();
        layoutHistoryList.setVisibility(View.GONE);

        layoutEmptyHistory.setVisibility(View.VISIBLE);
        txtEmptyHistory.setText("Sedang mengambil riwayat pemeriksaan...");

        txtHistoryCount.setText("Memuat riwayat pemeriksaan...");

        String token = "Bearer " + sessionManager.getToken();

        apiService.getScanHistories(token).enqueue(
                new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            Call<JsonObject> call,
                            Response<JsonObject> response
                    ) {

                        isLoading = false;

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (response.code() == 401) {
                            handleUnauthorized();
                            return;
                        }

                        if (!response.isSuccessful()
                                || response.body() == null) {

                            showEmptyState(
                                    "Gagal mengambil riwayat dari server. " +
                                            "Silakan coba kembali."
                            );
                            return;
                        }

                        JsonObject root = response.body();

                        if (!root.has("success")
                                || root.get("success").isJsonNull()
                                || !root.get("success").getAsBoolean()
                                || !root.has("data")
                                || !root.get("data").isJsonObject()) {

                            showEmptyState(
                                    "Format respons server tidak sesuai."
                            );
                            return;
                        }

                        JsonObject pagination =
                                root.getAsJsonObject("data");

                        if (!pagination.has("data")
                                || !pagination.get("data").isJsonArray()) {

                            showEmptyState(
                                    "Data riwayat tidak ditemukan."
                            );
                            return;
                        }

                        JsonArray histories =
                                pagination.getAsJsonArray("data");

                        int serverTotal = getIntValue(
                                pagination,
                                "total",
                                histories.size()
                        );

                        displayHistories(histories, serverTotal);
                    }

                    @Override
                    public void onFailure(
                            Call<JsonObject> call,
                            Throwable t
                    ) {

                        isLoading = false;

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        showEmptyState(
                                "Tidak dapat terhubung ke server. " +
                                        "Periksa koneksi internet dan server Laravel."
                        );
                    }
                }
        );
    }

    // ==========================================
    // DISPLAY HISTORY
    // ==========================================

    private void displayHistories(
            JsonArray histories,
            int serverTotal
    ) {

        layoutHistoryList.removeAllViews();

        totalHistory = serverTotal;

        if (histories == null || histories.size() == 0) {

            totalHistory = 0;

            txtHistoryCount.setText("Total pemeriksaan: 0");

            showEmptyState(
                    "Belum ada riwayat pemeriksaan. " +
                            "Hasil analisis pesan atau URL akan muncul di sini."
            );

            return;
        }

        layoutEmptyHistory.setVisibility(View.GONE);
        layoutHistoryList.setVisibility(View.VISIBLE);

        txtHistoryCount.setText(
                "Menampilkan " + histories.size()
                        + " dari " + totalHistory + " pemeriksaan"
        );

        btnClearHistory.setEnabled(true);
        btnClearHistory.setAlpha(1f);

        for (JsonElement element : histories) {

            if (element == null || !element.isJsonObject()) {
                continue;
            }

            JsonObject history = element.getAsJsonObject();

            int id = getIntValue(history, "id", 0);

            if (id <= 0) {
                continue;
            }

            String scanType = getStringValue(
                    history,
                    "scan_type",
                    "unknown"
            );

            String content = getStringValue(
                    history,
                    "input_content",
                    "-"
            );

            String detectionResult = getStringValue(
                    history,
                    "detection_result",
                    "safe"
            );

            int riskScore = getIntValue(
                    history,
                    "risk_score",
                    0
            );

            String explanation = getExplanation(history);

            String scannedAt = getFormattedDate(
                    getStringValue(
                            history,
                            "scanned_at",
                            "-"
                    )
            );

            String riskLevel = getDisplayRisk(detectionResult);

            String recommendation =
                    getRecommendation(detectionResult);

            addHistoryCard(
                    id,
                    scanType,
                    content,
                    riskLevel,
                    riskScore,
                    explanation,
                    recommendation,
                    scannedAt
            );
        }

        if (layoutHistoryList.getChildCount() == 0) {

            showEmptyState(
                    "Tidak ada data riwayat yang dapat ditampilkan."
            );
        }
    }

    // ==========================================
    // CREATE HISTORY CARD
    // ==========================================

    private void addHistoryCard(
            int id,
            String scanType,
            String content,
            String riskLevel,
            int riskScore,
            String indicators,
            String recommendation,
            String createdAt
    ) {

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(24, 24, 24, 24);
        card.setBackgroundResource(R.drawable.bg_security_card);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.setMargins(0, 0, 0, 20);

        card.setLayoutParams(cardParams);

        // SCAN TYPE

        String typeLabel;

        if (scanType.equalsIgnoreCase("message")) {
            typeLabel = "MESSAGE SCAN";
        } else if (scanType.equalsIgnoreCase("url")) {
            typeLabel = "URL SCAN";
        } else {
            typeLabel = scanType.toUpperCase();
        }

        card.addView(createTextView(
                typeLabel,
                14,
                "#86E6B2",
                true
        ));

        // RISK LEVEL

        TextView txtRisk = createTextView(
                riskLevel,
                24,
                getRiskColor(riskLevel),
                true
        );

        LinearLayout.LayoutParams riskParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        riskParams.setMargins(0, 14, 0, 8);

        txtRisk.setLayoutParams(riskParams);

        card.addView(txtRisk);

        // RISK SCORE

        card.addView(createTextView(
                "Risk Score: " + riskScore + " / 100",
                15,
                "#A2B0C2",
                true
        ));

        // DATE

        TextView txtDate = createTextView(
                "Tanggal: " + createdAt,
                13,
                "#A2B0C2",
                false
        );

        LinearLayout.LayoutParams dateParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        dateParams.setMargins(0, 12, 0, 14);

        txtDate.setLayoutParams(dateParams);

        card.addView(txtDate);

        // CONTENT LABEL

        card.addView(createTextView(
                "Konten yang diperiksa:",
                15,
                "#F3F7FA",
                true
        ));

        // CONTENT

        TextView txtContent = createTextView(
                content,
                14,
                "#A2B0C2",
                false
        );

        txtContent.setMaxLines(6);
        txtContent.setEllipsize(
                android.text.TextUtils.TruncateAt.END
        );

        txtContent.setPadding(0, 8, 0, 8);

        card.addView(txtContent);

        // EXPLANATION

        if (indicators != null
                && !indicators.trim().isEmpty()) {

            TextView txtLabel = createTextView(
                    "Indikator Terdeteksi:",
                    15,
                    "#F3F7FA",
                    true
            );

            LinearLayout.LayoutParams labelParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            labelParams.setMargins(0, 12, 0, 0);

            txtLabel.setLayoutParams(labelParams);

            card.addView(txtLabel);

            TextView txtIndicators = createTextView(
                    indicators,
                    13,
                    "#A2B0C2",
                    false
            );

            txtIndicators.setPadding(0, 8, 0, 8);

            card.addView(txtIndicators);
        }

        // RECOMMENDATION BOX

        LinearLayout recommendationBox =
                new LinearLayout(this);

        recommendationBox.setOrientation(
                LinearLayout.VERTICAL
        );

        recommendationBox.setPadding(16, 16, 16, 16);

        recommendationBox.setBackgroundColor(
                Color.parseColor("#172438")
        );

        LinearLayout.LayoutParams recommendationParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        recommendationParams.setMargins(0, 16, 0, 0);

        recommendationBox.setLayoutParams(
                recommendationParams
        );

        recommendationBox.addView(createTextView(
                "SECURITY RECOMMENDATION",
                13,
                "#86E6B2",
                true
        ));

        TextView txtRecommendation = createTextView(
                recommendation,
                13,
                "#A2B0C2",
                false
        );

        LinearLayout.LayoutParams recommendationTextParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        recommendationTextParams.setMargins(0, 10, 0, 0);

        txtRecommendation.setLayoutParams(
                recommendationTextParams
        );

        recommendationBox.addView(txtRecommendation);

        card.addView(recommendationBox);

        // DELETE BUTTON

        Button btnDelete = new Button(this);

        btnDelete.setText("HAPUS RIWAYAT INI");
        btnDelete.setTextColor(Color.parseColor("#F3F7FA"));

        btnDelete.setBackgroundResource(
                R.drawable.bg_button_secondary
        );

        LinearLayout.LayoutParams buttonParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        56
                );

        buttonParams.setMargins(0, 18, 0, 0);

        btnDelete.setLayoutParams(buttonParams);

        btnDelete.setOnClickListener(v ->
                confirmDeleteSingle(id)
        );

        card.addView(btnDelete);

        layoutHistoryList.addView(card);
    }

    // ==========================================
    // CONFIRM DELETE SINGLE
    // ==========================================

    private void confirmDeleteSingle(int id) {

        if (isDeleting || isLoading) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Hapus Riwayat")
                .setMessage(
                        "Apakah Anda yakin ingin menghapus " +
                                "riwayat pemeriksaan ini?"
                )
                .setNegativeButton("Batal", null)
                .setPositiveButton(
                        "Hapus",
                        (dialog, which) ->
                                deleteSingleHistory(id)
                )
                .show();
    }

    // ==========================================
    // DELETE SINGLE HISTORY
    // ==========================================

    private void deleteSingleHistory(int id) {

        isDeleting = true;

        String token = "Bearer " + sessionManager.getToken();

        apiService.deleteScanHistory(token, id).enqueue(
                new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            Call<JsonObject> call,
                            Response<JsonObject> response
                    ) {

                        isDeleting = false;

                        if (response.code() == 401) {
                            handleUnauthorized();
                            return;
                        }

                        if (response.isSuccessful()
                                && response.body() != null
                                && isSuccess(response.body())) {

                            Toast.makeText(
                                    HistoryActivity.this,
                                    "Riwayat berhasil dihapus.",
                                    Toast.LENGTH_SHORT
                            ).show();

                            loadHistory();

                        } else {

                            Toast.makeText(
                                    HistoryActivity.this,
                                    "Gagal menghapus riwayat.",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<JsonObject> call,
                            Throwable t
                    ) {

                        isDeleting = false;

                        Toast.makeText(
                                HistoryActivity.this,
                                "Tidak dapat terhubung ke server.",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );
    }

    // ==========================================
    // CONFIRM DELETE ALL
    // ==========================================

    private void confirmDeleteAll() {

        if (totalHistory <= 0 || isDeleting || isLoading) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Hapus Semua Riwayat")
                .setMessage(
                        "Apakah Anda yakin ingin menghapus seluruh " +
                                "riwayat pemeriksaan dari akun ini? " +
                                "Data yang dihapus tidak dapat dikembalikan."
                )
                .setNegativeButton("Batal", null)
                .setPositiveButton(
                        "Hapus Semua",
                        (dialog, which) -> deleteAllHistory()
                )
                .show();
    }

    // ==========================================
    // DELETE ALL HISTORY
    // ==========================================

    private void deleteAllHistory() {

        if (isDeleting || isLoading) {
            return;
        }

        isDeleting = true;

        btnClearHistory.setEnabled(false);
        btnClearHistory.setAlpha(0.5f);

        String token = "Bearer " + sessionManager.getToken();

        apiService.deleteAllScanHistories(token).enqueue(
                new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            Call<JsonObject> call,
                            Response<JsonObject> response
                    ) {

                        isDeleting = false;

                        if (response.code() == 401) {
                            handleUnauthorized();
                            return;
                        }

                        if (response.isSuccessful()
                                && response.body() != null
                                && isSuccess(response.body())) {

                            Toast.makeText(
                                    HistoryActivity.this,
                                    "Semua riwayat berhasil dihapus.",
                                    Toast.LENGTH_SHORT
                            ).show();

                            loadHistory();

                        } else {

                            btnClearHistory.setEnabled(true);
                            btnClearHistory.setAlpha(1f);

                            Toast.makeText(
                                    HistoryActivity.this,
                                    "Gagal menghapus seluruh riwayat.",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<JsonObject> call,
                            Throwable t
                    ) {

                        isDeleting = false;

                        btnClearHistory.setEnabled(true);
                        btnClearHistory.setAlpha(1f);

                        Toast.makeText(
                                HistoryActivity.this,
                                "Tidak dapat terhubung ke server.",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );
    }

    // ==========================================
    // SHOW EMPTY STATE
    // ==========================================

    private void showEmptyState(String message) {

        totalHistory = 0;

        layoutHistoryList.removeAllViews();
        layoutHistoryList.setVisibility(View.GONE);

        layoutEmptyHistory.setVisibility(View.VISIBLE);

        txtEmptyHistory.setText(message);

        btnClearHistory.setEnabled(false);
        btnClearHistory.setAlpha(0.5f);
    }

    // ==========================================
    // CREATE TEXT VIEW
    // ==========================================

    private TextView createTextView(
            String text,
            int size,
            String color,
            boolean bold
    ) {

        TextView textView = new TextView(this);

        textView.setText(text);
        textView.setTextSize(size);

        textView.setTextColor(
                Color.parseColor(color)
        );

        if (bold) {
            textView.setTypeface(
                    null,
                    Typeface.BOLD
            );
        }

        textView.setLineSpacing(4, 1f);

        return textView;
    }

    // ==========================================
    // GET DISPLAY RISK
    // ==========================================

    private String getDisplayRisk(String result) {

        if (result == null) {
            return "LOW RISK";
        }

        switch (result.toLowerCase()) {

            case "scam":
                return "HIGH RISK";

            case "suspicious":
                return "MEDIUM RISK";

            default:
                return "LOW RISK";
        }
    }

    // ==========================================
    // GET RISK COLOR
    // ==========================================

    private String getRiskColor(String riskLevel) {

        if (riskLevel == null) {
            return "#A2B0C2";
        }

        if (riskLevel.equalsIgnoreCase("HIGH RISK")) {
            return "#F06464";
        }

        if (riskLevel.equalsIgnoreCase("MEDIUM RISK")) {
            return "#F2B84B";
        }

        return "#28D17C";
    }

    // ==========================================
    // GET RECOMMENDATION
    // ==========================================

    private String getRecommendation(String result) {

        if (result == null) {
            result = "safe";
        }

        switch (result.toLowerCase()) {

            case "scam":

                return "Terdapat indikator berisiko tinggi. " +
                        "Jangan membuka tautan atau mengikuti instruksi " +
                        "yang mencurigakan. Jangan memasukkan informasi " +
                        "pribadi, password, atau kode OTP.";

            case "suspicious":

                return "Ditemukan beberapa indikator yang perlu diperiksa. " +
                        "Pastikan keaslian pesan atau alamat website " +
                        "melalui sumber resmi sebelum mengambil tindakan.";

            default:

                return "Indikator risiko yang diperiksa relatif sedikit. " +
                        "Namun, hasil ini bukan jaminan bahwa pesan atau " +
                        "website aman. Tetap berhati-hati.";
        }
    }

    // ==========================================
    // GET EXPLANATION
    // ==========================================

    private String getExplanation(JsonObject history) {

        if (!history.has("explanation")
                || history.get("explanation").isJsonNull()) {

            return "Tidak ada penjelasan tambahan.";
        }

        JsonElement element = history.get("explanation");

        if (element.isJsonArray()) {

            JsonArray array = element.getAsJsonArray();

            if (array.size() == 0) {
                return "Tidak ada indikator tambahan.";
            }

            StringBuilder result = new StringBuilder();

            for (JsonElement item : array) {

                if (item == null || item.isJsonNull()) {
                    continue;
                }

                result.append("• ")
                        .append(item.getAsString())
                        .append("\n\n");
            }

            return result.toString().trim();

        } else if (element.isJsonPrimitive()) {

            return element.getAsString();
        }

        return "Tidak ada penjelasan tambahan.";
    }

    // ==========================================
    // GET STRING VALUE
    // ==========================================

    private String getStringValue(
            JsonObject object,
            String key,
            String defaultValue
    ) {

        if (object != null
                && object.has(key)
                && !object.get(key).isJsonNull()) {

            try {
                return object.get(key).getAsString();
            } catch (Exception ignored) {
                return defaultValue;
            }
        }

        return defaultValue;
    }

    // ==========================================
    // GET INTEGER VALUE
    // ==========================================

    private int getIntValue(
            JsonObject object,
            String key,
            int defaultValue
    ) {

        try {

            if (object != null
                    && object.has(key)
                    && !object.get(key).isJsonNull()) {

                return object.get(key).getAsInt();
            }

        } catch (Exception ignored) {
        }

        return defaultValue;
    }

    // ==========================================
    // CHECK API SUCCESS
    // ==========================================

    private boolean isSuccess(JsonObject response) {

        try {

            return response.has("success")
                    && !response.get("success").isJsonNull()
                    && response.get("success").getAsBoolean();

        } catch (Exception ignored) {
            return false;
        }
    }

    // ==========================================
    // FORMAT DATE
    // ==========================================

    private String getFormattedDate(String date) {

        if (date == null || date.equals("-")) {
            return "-";
        }

        // Example:
        // 2026-12-13T12:56:21.000000Z

        return date
                .replace("T", " ")
                .replace("Z", "")
                .replace(".000000", "")
                .replace(".000", "");
    }

    // ==========================================
    // HANDLE UNAUTHORIZED
    // ==========================================

    private void handleUnauthorized() {

        sessionManager.clearSession();

        Toast.makeText(
                this,
                "Sesi login berakhir. Silakan login kembali.",
                Toast.LENGTH_LONG
        ).show();

        redirectToLogin();
    }

    // ==========================================
    // REDIRECT TO LOGIN
    // ==========================================

    private void redirectToLogin() {

        Intent intent = new Intent(
                HistoryActivity.this,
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
