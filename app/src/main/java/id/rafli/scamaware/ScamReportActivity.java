package id.rafli.scamaware;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import id.rafli.scamaware.data.api.ApiClient;
import id.rafli.scamaware.data.session.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ScamReportActivity extends AppCompatActivity {

    // Form
    private Spinner spinnerCategory;
    private EditText etReportedContent;
    private EditText etDescription;
    private EditText etEvidenceUrl;
    private Button btnSubmitReport;

    // Report list
    private LinearLayout layoutReportList;
    private TextView tvReportCount;
    private TextView tvEmptyReports;
    private Button btnRefreshReports;

    private SessionManager sessionManager;

    private boolean isSubmitting = false;
    private boolean isLoading = false;

    private final String[] categories = {
            "Pesan Penipuan",
            "Nomor Telepon Mencurigakan",
            "Website / URL Palsu",
            "Penipuan Transaksi",
            "Phishing",
            "Penipuan Lowongan Kerja",
            "Penipuan Hadiah",
            "Lainnya"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scam_report);

        sessionManager = new SessionManager(this);

        initializeViews();
        setupCategorySpinner();
        setupListeners();
    }

    // ==========================================
    // INITIALIZE VIEWS
    // ==========================================

    private void initializeViews() {

        spinnerCategory = findViewById(R.id.spinnerCategory);
        etReportedContent = findViewById(R.id.etReportedContent);
        etDescription = findViewById(R.id.etDescription);
        etEvidenceUrl = findViewById(R.id.etEvidenceUrl);

        btnSubmitReport = findViewById(R.id.btnSubmitReport);
        btnRefreshReports = findViewById(R.id.btnRefreshReports);

        layoutReportList = findViewById(R.id.layoutReportList);
        tvReportCount = findViewById(R.id.tvReportCount);
        tvEmptyReports = findViewById(R.id.tvEmptyReports);
    }

    // ==========================================
    // CATEGORY SPINNER
    // ==========================================

    private void setupCategorySpinner() {

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                categories
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerCategory.setAdapter(adapter);
    }

    // ==========================================
    // BUTTON LISTENERS
    // ==========================================

    private void setupListeners() {

        btnSubmitReport.setOnClickListener(v -> submitReport());

        btnRefreshReports.setOnClickListener(v -> loadReports());
    }

    // ==========================================
    // SUBMIT REPORT
    // ==========================================

    private void submitReport() {

        if (isSubmitting) {
            return;
        }

        String token = sessionManager.getToken();

        if (token == null || token.trim().isEmpty()) {
            redirectToLogin();
            return;
        }

        String category = spinnerCategory.getSelectedItem().toString();
        String reportedContent =
                etReportedContent.getText().toString().trim();

        String description =
                etDescription.getText().toString().trim();

        String evidenceUrl =
                etEvidenceUrl.getText().toString().trim();

        // Validate reported content
        if (TextUtils.isEmpty(reportedContent)) {
            etReportedContent.setError(
                    "Konten yang dilaporkan wajib diisi"
            );
            etReportedContent.requestFocus();
            return;
        }

        if (reportedContent.length() > 10000) {
            etReportedContent.setError(
                    "Maksimal 10.000 karakter"
            );
            return;
        }

        if (description.length() > 5000) {
            etDescription.setError(
                    "Maksimal 5.000 karakter"
            );
            return;
        }

        if (evidenceUrl.length() > 255) {
            etEvidenceUrl.setError(
                    "Maksimal 255 karakter"
            );
            return;
        }

        if (!TextUtils.isEmpty(evidenceUrl)
                && !android.util.Patterns.WEB_URL.matcher(evidenceUrl).matches()) {

            etEvidenceUrl.setError(
                    "Masukkan tautan bukti yang valid"
            );
            etEvidenceUrl.requestFocus();
            return;
        }

        // Prepare JSON request
        JsonObject request = new JsonObject();

        request.addProperty("category", category);
        request.addProperty("reported_content", reportedContent);

        if (!TextUtils.isEmpty(description)) {
            request.addProperty("description", description);
        }

        if (!TextUtils.isEmpty(evidenceUrl)) {
            request.addProperty("evidence_url", evidenceUrl);
        }

        setSubmitting(true);

        ApiClient.getApiService()
                .createScamReport("Bearer " + token, request)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            Call<JsonObject> call,
                            Response<JsonObject> response
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        setSubmitting(false);

                        if (response.isSuccessful()
                                && response.body() != null) {

                            Toast.makeText(
                                    ScamReportActivity.this,
                                    "Laporan berhasil dikirim!",
                                    Toast.LENGTH_LONG
                            ).show();

                            clearForm();
                            loadReports();

                        } else if (response.code() == 401) {

                            handleUnauthorized();

                        } else {

                            String message = getErrorMessage(response);

                            Toast.makeText(
                                    ScamReportActivity.this,
                                    message,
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

                        setSubmitting(false);

                        Toast.makeText(
                                ScamReportActivity.this,
                                "Gagal mengirim laporan: "
                                        + t.getLocalizedMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    // ==========================================
    // SUBMIT BUTTON STATE
    // ==========================================

    private void setSubmitting(boolean submitting) {

        isSubmitting = submitting;

        btnSubmitReport.setEnabled(!submitting);

        btnSubmitReport.setText(
                submitting ? "Mengirim laporan..." : "Kirim Laporan"
        );
    }

    // ==========================================
    // CLEAR FORM
    // ==========================================

    private void clearForm() {

        spinnerCategory.setSelection(0);
        etReportedContent.setText("");
        etDescription.setText("");
        etEvidenceUrl.setText("");
    }

    // ==========================================
    // LOAD REPORTS FROM LARAVEL
    // ==========================================

    private void loadReports() {

        if (isLoading) {
            return;
        }

        String token = sessionManager.getToken();

        if (token == null || token.trim().isEmpty()) {
            redirectToLogin();
            return;
        }

        isLoading = true;

        tvEmptyReports.setVisibility(View.VISIBLE);
        tvEmptyReports.setText("Memuat laporan...");

        layoutReportList.removeAllViews();

        ApiClient.getApiService()
                .getScamReports("Bearer " + token)
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            Call<JsonObject> call,
                            Response<JsonObject> response
                    ) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        isLoading = false;

                        if (response.isSuccessful()
                                && response.body() != null) {

                            try {
                                displayReports(response.body());

                            } catch (Exception e) {

                                tvEmptyReports.setText(
                                        "Gagal membaca data laporan."
                                );
                                tvEmptyReports.setVisibility(View.VISIBLE);
                            }

                        } else if (response.code() == 401) {

                            handleUnauthorized();

                        } else {

                            tvEmptyReports.setText(
                                    "Gagal mengambil laporan. HTTP "
                                            + response.code()
                            );

                            tvEmptyReports.setVisibility(View.VISIBLE);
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

                        isLoading = false;

                        tvEmptyReports.setText(
                                "Tidak dapat terhubung ke server."
                        );

                        tvEmptyReports.setVisibility(View.VISIBLE);
                    }
                });
    }

    // ==========================================
    // DISPLAY REPORTS
    // ==========================================

    private void displayReports(JsonObject response) {

        layoutReportList.removeAllViews();

        if (!response.has("data")
                || !response.get("data").isJsonObject()) {

            throw new IllegalStateException(
                    "Format data laporan tidak sesuai"
            );
        }

        JsonObject pagination = response.getAsJsonObject("data");

        JsonArray reports = pagination.has("data")
                && pagination.get("data").isJsonArray()
                ? pagination.getAsJsonArray("data")
                : new JsonArray();

        int total = pagination.has("total")
                && !pagination.get("total").isJsonNull()
                ? pagination.get("total").getAsInt()
                : reports.size();

        tvReportCount.setText(total + " laporan");

        if (reports.size() == 0) {

            tvEmptyReports.setText(
                    "Belum ada laporan penipuan.\n"
                            + "Silakan buat laporan pertama kamu."
            );

            tvEmptyReports.setVisibility(View.VISIBLE);
            return;
        }

        tvEmptyReports.setVisibility(View.GONE);

        for (JsonElement element : reports) {

            if (element == null || !element.isJsonObject()) {
                continue;
            }

            JsonObject report = element.getAsJsonObject();

            addReportCard(report);
        }
    }

    // ==========================================
    // CREATE REPORT CARD
    // ==========================================

    private void addReportCard(JsonObject report) {

        int reportId = getInt(report, "id");

        String category = getString(report, "category");
        String content = getString(report, "reported_content");
        String status = getString(report, "status");
        String date = getString(report, "created_at");

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(12);

        card.setLayoutParams(cardParams);
        card.setBackgroundResource(R.drawable.bg_feature);

        // Header
        LinearLayout header = new LinearLayout(this);

        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView categoryView = new TextView(this);

        categoryView.setText(category);
        categoryView.setTextColor(Color.WHITE);
        categoryView.setTextSize(15);
        categoryView.setTypeface(null, Typeface.BOLD);

        LinearLayout.LayoutParams categoryParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                );

        categoryView.setLayoutParams(categoryParams);

        TextView statusView = new TextView(this);

        statusView.setText(formatStatus(status));
        statusView.setTextSize(11);
        statusView.setTypeface(null, Typeface.BOLD);
        statusView.setPadding(
                dp(10), dp(6), dp(10), dp(6)
        );

        statusView.setTextColor(getStatusColor(status));

        header.addView(categoryView);
        header.addView(statusView);

        card.addView(header);

        // Report content
        TextView contentView = new TextView(this);

        contentView.setText(content);
        contentView.setTextColor(Color.LTGRAY);
        contentView.setTextSize(13);
        contentView.setMaxLines(3);
        contentView.setEllipsize(TextUtils.TruncateAt.END);

        LinearLayout.LayoutParams contentParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        contentParams.topMargin = dp(12);

        contentView.setLayoutParams(contentParams);

        card.addView(contentView);

        // Date
        TextView dateView = new TextView(this);

        dateView.setText("Tanggal: " + formatDate(date));
        dateView.setTextColor(Color.GRAY);
        dateView.setTextSize(11);

        LinearLayout.LayoutParams dateParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        dateParams.topMargin = dp(10);

        dateView.setLayoutParams(dateParams);

        card.addView(dateView);

        // Buttons
        LinearLayout buttonRow = new LinearLayout(this);

        buttonRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout.LayoutParams buttonRowParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        buttonRowParams.topMargin = dp(14);

        buttonRow.setLayoutParams(buttonRowParams);

        Button detailButton = new Button(this);

        detailButton.setText("Detail");
        detailButton.setTextSize(12);

        Button deleteButton = new Button(this);

        deleteButton.setText("Hapus");
        deleteButton.setTextSize(12);

        LinearLayout.LayoutParams detailParams =
                new LinearLayout.LayoutParams(
                        0,
                        dp(44),
                        1
                );

        detailParams.rightMargin = dp(5);

        LinearLayout.LayoutParams deleteParams =
                new LinearLayout.LayoutParams(
                        0,
                        dp(44),
                        1
                );

        deleteParams.leftMargin = dp(5);

        detailButton.setLayoutParams(detailParams);
        deleteButton.setLayoutParams(deleteParams);

        detailButton.setOnClickListener(v ->
                loadReportDetail(reportId)
        );

        deleteButton.setOnClickListener(v ->
                confirmDeleteReport(reportId)
        );

        buttonRow.addView(detailButton);
        buttonRow.addView(deleteButton);

        card.addView(buttonRow);

        layoutReportList.addView(card);
    }

    // ==========================================
    // LOAD REPORT DETAIL
    // ==========================================

    private void loadReportDetail(int reportId) {

        String token = sessionManager.getToken();

        if (token == null || token.trim().isEmpty()) {
            redirectToLogin();
            return;
        }

        ApiClient.getApiService()
                .getScamReportDetail(
                        "Bearer " + token,
                        reportId
                )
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

                                JsonObject data =
                                        response.body().getAsJsonObject("data");

                                showReportDetail(data);

                            } catch (Exception e) {

                                Toast.makeText(
                                        ScamReportActivity.this,
                                        "Gagal membaca detail laporan.",
                                        Toast.LENGTH_SHORT
                                ).show();
                            }

                        } else if (response.code() == 401) {

                            handleUnauthorized();

                        } else {

                            Toast.makeText(
                                    ScamReportActivity.this,
                                    "Gagal mengambil detail laporan.",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<JsonObject> call,
                            Throwable t
                    ) {

                        Toast.makeText(
                                ScamReportActivity.this,
                                "Koneksi gagal: " + t.getLocalizedMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    // ==========================================
    // SHOW DETAIL DIALOG
    // ==========================================

    private void showReportDetail(JsonObject report) {

        String category = getString(report, "category");
        String content = getString(report, "reported_content");
        String description = getString(report, "description");
        String evidence = getString(report, "evidence_url");
        String status = getString(report, "status");
        String adminNotes = getString(report, "admin_notes");
        String date = getString(report, "created_at");

        StringBuilder detail = new StringBuilder();

        detail.append("Kategori:\n")
                .append(category)
                .append("\n\n");

        detail.append("Konten yang dilaporkan:\n")
                .append(content)
                .append("\n\n");

        detail.append("Deskripsi:\n")
                .append(isEmptyValue(description)
                        ? "Tidak ada deskripsi"
                        : description)
                .append("\n\n");

        detail.append("Tautan bukti:\n")
                .append(isEmptyValue(evidence)
                        ? "Tidak ada bukti"
                        : evidence)
                .append("\n\n");

        detail.append("Status:\n")
                .append(formatStatus(status))
                .append("\n\n");

        detail.append("Catatan admin:\n")
                .append(isEmptyValue(adminNotes)
                        ? "Belum ada catatan admin"
                        : adminNotes)
                .append("\n\n");

        detail.append("Tanggal laporan:\n")
                .append(formatDate(date));

        new AlertDialog.Builder(this)
                .setTitle("Detail Laporan")
                .setMessage(detail.toString())
                .setPositiveButton("Tutup", null)
                .show();
    }

    // ==========================================
    // CONFIRM DELETE
    // ==========================================

    private void confirmDeleteReport(int reportId) {

        new AlertDialog.Builder(this)
                .setTitle("Hapus Laporan?")
                .setMessage(
                        "Apakah kamu yakin ingin menghapus laporan ini? "
                                + "Data yang dihapus tidak dapat dikembalikan."
                )
                .setNegativeButton("Batal", null)
                .setPositiveButton("Hapus", (dialog, which) -> {
                    deleteReport(reportId);
                })
                .show();
    }

    // ==========================================
    // DELETE REPORT
    // ==========================================

    private void deleteReport(int reportId) {

        String token = sessionManager.getToken();

        if (token == null || token.trim().isEmpty()) {
            redirectToLogin();
            return;
        }

        ApiClient.getApiService()
                .deleteScamReport(
                        "Bearer " + token,
                        reportId
                )
                .enqueue(new Callback<JsonObject>() {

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
                                    ScamReportActivity.this,
                                    "Laporan berhasil dihapus.",
                                    Toast.LENGTH_SHORT
                            ).show();

                            loadReports();

                        } else if (response.code() == 401) {

                            handleUnauthorized();

                        } else {

                            Toast.makeText(
                                    ScamReportActivity.this,
                                    "Gagal menghapus laporan. HTTP "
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

                        Toast.makeText(
                                ScamReportActivity.this,
                                "Koneksi gagal: " + t.getLocalizedMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    // ==========================================
    // HELPER: JSON STRING
    // ==========================================

    private String getString(JsonObject object, String key) {

        if (object == null
                || !object.has(key)
                || object.get(key).isJsonNull()) {

            return "";
        }

        return object.get(key).getAsString();
    }

    // ==========================================
    // HELPER: JSON INTEGER
    // ==========================================

    private int getInt(JsonObject object, String key) {

        try {

            if (object != null
                    && object.has(key)
                    && !object.get(key).isJsonNull()) {

                return object.get(key).getAsInt();
            }

        } catch (Exception ignored) {
        }

        return 0;
    }

    // ==========================================
    // STATUS FORMAT
    // ==========================================

    private String formatStatus(String status) {

        if ("pending".equalsIgnoreCase(status)) {
            return "MENUNGGU";
        }

        if ("processing".equalsIgnoreCase(status)) {
            return "DIPROSES";
        }

        if ("resolved".equalsIgnoreCase(status)) {
            return "SELESAI";
        }

        return TextUtils.isEmpty(status)
                ? "TIDAK DIKETAHUI"
                : status.toUpperCase(Locale.getDefault());
    }

    private int getStatusColor(String status) {

        if ("pending".equalsIgnoreCase(status)) {
            return Color.rgb(255, 193, 7);
        }

        if ("processing".equalsIgnoreCase(status)) {
            return Color.rgb(33, 150, 243);
        }

        if ("resolved".equalsIgnoreCase(status)) {
            return Color.rgb(76, 175, 80);
        }

        return Color.LTGRAY;
    }

    // ==========================================
    // DATE FORMAT
    // ==========================================

    private String formatDate(String date) {

        if (TextUtils.isEmpty(date)) {
            return "-";
        }

        try {

            String value = date.replace("T", " ");

            if (value.endsWith("Z")) {
                value = value.substring(0, value.length() - 1);
            }

            if (value.length() >= 19) {
                value = value.substring(0, 19);
            }

            SimpleDateFormat inputFormat =
                    new SimpleDateFormat(
                            "yyyy-MM-dd HH:mm:ss",
                            Locale.getDefault()
                    );

            SimpleDateFormat outputFormat =
                    new SimpleDateFormat(
                            "dd MMM yyyy, HH:mm",
                            new Locale("id", "ID")
                    );

            Date parsed = inputFormat.parse(value);

            return parsed != null
                    ? outputFormat.format(parsed)
                    : value;

        } catch (Exception e) {

            return date;
        }
    }

    private boolean isEmptyValue(String value) {

        return TextUtils.isEmpty(value)
                || "null".equalsIgnoreCase(value);
    }

    // ==========================================
    // ERROR MESSAGE
    // ==========================================

    private String getErrorMessage(Response<JsonObject> response) {

        try {

            if (response.errorBody() != null) {

                String error = response.errorBody().string();

                JsonObject json = com.google.gson.JsonParser
                        .parseString(error)
                        .getAsJsonObject();

                if (json.has("message")) {
                    return json.get("message").getAsString();
                }
            }

        } catch (Exception ignored) {
        }

        return "Gagal mengirim laporan. HTTP " + response.code();
    }

    // ==========================================
    // UNAUTHORIZED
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

    private void redirectToLogin() {

        Intent intent = new Intent(
                ScamReportActivity.this,
                LoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    // ==========================================
    // DP HELPER
    // ==========================================

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    // ==========================================
    // LOAD REPORTS WHEN ACTIVITY OPENS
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

        loadReports();
    }
}
