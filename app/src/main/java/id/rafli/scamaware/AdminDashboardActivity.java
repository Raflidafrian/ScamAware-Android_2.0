package id.rafli.scamaware;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import id.rafli.scamaware.data.api.ApiClient;
import id.rafli.scamaware.data.session.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminDashboardActivity extends AppCompatActivity {

// ==========================================
    // CYBERSECURITY COLOR PALETTE
    // ==========================================

    private static final int COLOR_BACKGROUND =
            Color.rgb(7, 24, 42);

    private static final int COLOR_CARD =
            Color.rgb(16, 38, 59);

    private static final int COLOR_GREEN =
            Color.rgb(54, 224, 161);

    private static final int COLOR_GREEN_DARK =
            Color.rgb(16, 145, 103);

    private static final int COLOR_WHITE =
            Color.rgb(240, 247, 255);

    private static final int COLOR_TEXT =
            Color.rgb(228, 237, 245);

    private static final int COLOR_SECONDARY =
            Color.rgb(168, 187, 208);

    private static final int COLOR_MUTED =
            Color.rgb(143, 168, 191);

    private static final int COLOR_DARK_TEXT =
            Color.rgb(28, 43, 61);

    private static final int COLOR_BORDER =
            Color.rgb(32, 120, 99);

    // ==========================================
    // VIEWS
    // ==========================================

    private TextView tvAdminName;
    private TextView tvTotalReports;
    private TextView tvEmptyReports;
    private TextView tvPendingReports, tvProcessingReports;
    private TextView tvVerifiedReports, tvRejectedReports;
    private EditText etSearchReport;
    private Spinner spinnerReportStatus;

    private JsonArray allReports = new JsonArray();
    private String selectedStatus = "all";
    private String searchKeyword = "";

    private Button btnRefreshReports;
    private Button btnLogout;
    private ProgressBar progressBar;

    private LinearLayout layoutReportList;

    private SessionManager sessionManager;

    private Call<JsonObject> currentCall;

    private AlertDialog activeDialog;

    // Status harus sesuai dengan validasi Laravel.
    private final String[] reportStatuses = {
            "pending",
            "processing",
            "verified",
            "rejected"
    };

    // ==========================================
    // ON CREATE
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);

        if (!sessionManager.isLoggedIn()) {

            redirectToLogin();
            return;
        }

        // Pemeriksaan role di Android.
        // Laravel tetap wajib melakukan otorisasi di server.

        if (!sessionManager.isAdmin()) {

            Toast.makeText(
                    this,
                    "Akses ditolak. Khusus administrator.",
                    Toast.LENGTH_LONG
            ).show();

            redirectToLogin();
            return;
        }

        setContentView(R.layout.activity_admin_dashboard);

        initializeViews();

        setupListeners();

        tvAdminName.setText(
                "Selamat datang, " + sessionManager.getName()
        );

        loadReports();
    }

    // ==========================================
    // INITIALIZE VIEWS
    // ==========================================

    private void initializeViews() {

        tvAdminName = findViewById(R.id.tvAdminName);

        tvTotalReports = findViewById(R.id.tvTotalReports);

        tvEmptyReports = findViewById(R.id.tvEmptyReports);
        tvPendingReports = findViewById(R.id.tvPendingReports);
        tvProcessingReports = findViewById(R.id.tvProcessingReports);
        tvVerifiedReports = findViewById(R.id.tvVerifiedReports);
        tvRejectedReports = findViewById(R.id.tvRejectedReports);
        etSearchReport = findViewById(R.id.etSearchReport);
        spinnerReportStatus = findViewById(R.id.spinnerReportStatus);

        ArrayAdapter<String> filterAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item,
                new String[]{"Semua Status", "Pending", "Processing", "Verified", "Rejected"});
        filterAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerReportStatus.setAdapter(filterAdapter);

        btnRefreshReports = findViewById(R.id.btnRefreshReports);

        btnLogout = findViewById(R.id.btnLogout);

        progressBar = findViewById(R.id.progressBar);

        layoutReportList = findViewById(R.id.layoutReportList);
    }

    // ==========================================
    // SETUP LISTENERS
    // ==========================================

    private void setupListeners() {

        btnRefreshReports.setOnClickListener(
                v -> loadReports()
        );

        btnLogout.setOnClickListener(v -> logout());

        etSearchReport.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchKeyword = s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT);
                applyReportFilters();
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        spinnerReportStatus.setOnItemSelectedListener(
                new android.widget.AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(android.widget.AdapterView<?> parent,
                                               View view, int position, long id) {
                        selectedStatus = position == 0 ? "all" : reportStatuses[position - 1];
                        applyReportFilters();
                    }
                    @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
                });
    }

    // ==========================================
    // AUTHORIZATION TOKEN
    // ==========================================

    private String getAuthorizationToken() {

        String token = sessionManager.getToken();

        if (token == null || token.trim().isEmpty()) {
            return null;
        }

        return "Bearer " + token;
    }

    // ==========================================
    // LOAD ALL REPORTS
    // ==========================================

    private void loadReports() {

        String authorization = getAuthorizationToken();

        if (authorization == null) {

            sessionManager.clearSession();

            redirectToLogin();
            return;
        }

        if (currentCall != null) {
            currentCall.cancel();
        }

        showLoading(true);

        tvEmptyReports.setVisibility(View.GONE);

        currentCall = ApiClient.getApiService()
                .getAdminScamReports(authorization);

        currentCall.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    Call<JsonObject> call,
                    Response<JsonObject> response
            ) {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                showLoading(false);

                if (response.isSuccessful()
                        && response.body() != null) {

                    displayReports(response.body());

                } else {

                    handleApiError(response);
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

                showLoading(false);

                Toast.makeText(
                        AdminDashboardActivity.this,
                        "Gagal mengambil laporan: "
                                + t.getLocalizedMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    // ==========================================
    // DISPLAY REPORTS
    // ==========================================

    private void displayReports(JsonObject response) {
        JsonArray reports = extractReportsArray(response);
        if (reports == null) {
            allReports = new JsonArray();
            updateReportStatistics();
            applyReportFilters();
            Toast.makeText(this, "Format data laporan dari server tidak dikenali.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        allReports = reports;
        updateReportStatistics();
        applyReportFilters();
    }

    private void updateReportStatistics() {
        int pending = 0, processing = 0, verified = 0, rejected = 0;
        for (JsonElement element : allReports) {
            if (element == null || !element.isJsonObject()) continue;
            String status = getString(element.getAsJsonObject(), "status")
                    .toLowerCase(Locale.ROOT);
            switch (status) {
                case "pending": pending++; break;
                case "processing": processing++; break;
                case "verified": verified++; break;
                case "rejected": rejected++; break;
                default: break;
            }
        }

        tvTotalReports.setText(String.valueOf(allReports.size()));
        tvPendingReports.setText(String.valueOf(pending));
        tvProcessingReports.setText(String.valueOf(processing));
        tvVerifiedReports.setText(String.valueOf(verified));
        tvRejectedReports.setText(String.valueOf(rejected));
    }

    private void applyReportFilters() {
        layoutReportList.removeAllViews();
        int displayed = 0;
        for (JsonElement element : allReports) {
            if (element == null || !element.isJsonObject()) continue;
            JsonObject report = element.getAsJsonObject();
            String status = getString(report, "status").toLowerCase(Locale.ROOT);
            String category = getString(report, "category");
            String content = getString(report, "reported_content");
            String reporter = "Pengguna";
            if (report.has("user") && report.get("user").isJsonObject()) {
                String name = getString(report.getAsJsonObject("user"), "name");
                if (!name.isEmpty()) reporter = name;
            }
            boolean statusMatches = "all".equals(selectedStatus)
                    || selectedStatus.equalsIgnoreCase(status);
            String searchable = (category + " " + content + " " + reporter)
                    .toLowerCase(Locale.ROOT);
            boolean searchMatches = searchKeyword.isEmpty()
                    || searchable.contains(searchKeyword);
            if (statusMatches && searchMatches) {
                addReportCard(report);
                displayed++;
            }
        }
        tvEmptyReports.setVisibility(displayed == 0 ? View.VISIBLE : View.GONE);
        if (displayed == 0) {
            tvEmptyReports.setText(allReports.size() == 0
                    ? "Belum ada laporan scam."
                    : "Tidak ada laporan yang sesuai dengan pencarian atau filter.");
        }
    }

    // ==========================================
    // ==========================================
    // EXTRACT REPORT ARRAY
    // ==========================================

    private JsonArray extractReportsArray(JsonObject response) {

        if (response == null) {
            return null;
        }

        if (response.has("data")
                && response.get("data").isJsonArray()) {

            return response.getAsJsonArray("data");
        }

        if (response.has("data")
                && response.get("data").isJsonObject()) {

            JsonObject data = response.getAsJsonObject("data");

            if (data.has("data")
                    && data.get("data").isJsonArray()) {

                return data.getAsJsonArray("data");
            }

            if (data.has("reports")
                    && data.get("reports").isJsonArray()) {

                return data.getAsJsonArray("reports");
            }
        }

        if (response.has("reports")
                && response.get("reports").isJsonArray()) {

            return response.getAsJsonArray("reports");
        }

        return null;
    }

    // ==========================================
    // GET PAGINATION TOTAL
    // ==========================================

    private int getPaginationTotal(JsonObject response) {

        if (response == null) {
            return -1;
        }

        JsonObject data = response;

        if (response.has("data")
                && response.get("data").isJsonObject()) {

            data = response.getAsJsonObject("data");
        }

        if (data.has("total")
                && !data.get("total").isJsonNull()) {

            try {
                return data.get("total").getAsInt();
            } catch (Exception ignored) {
                return -1;
            }
        }

        return -1;
    }

    // ==========================================
    // CREATE REPORT CARD
    // ==========================================

    private void addReportCard(JsonObject report) {

        int reportId = getInt(report, "id", -1);

        String category = getString(report, "category");

        String content = getString(report, "reported_content");

        String status = getString(report, "status");

        String createdAt = getString(report, "created_at");

        String userName = "Pengguna";

        if (report.has("user")
                && report.get("user").isJsonObject()) {

            JsonObject user = report.getAsJsonObject("user");

            String name = getString(user, "name");

            if (!name.isEmpty()) {
                userName = name;
            }
        }

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);

        card.setPadding(
                dp(18),
                dp(18),
                dp(18),
                dp(18)
        );

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        cardParams.setMargins(
                0,
                0,
                0,
                dp(16)
        );

        card.setLayoutParams(cardParams);

        // Background kartu cyber.
        GradientDrawable background = new GradientDrawable();

        background.setColor(COLOR_CARD);

        background.setCornerRadius(dp(17));

        background.setStroke(
                dp(1),
                COLOR_BORDER
        );

        card.setBackground(background);

        // Kategori.
        TextView tvCategory = createText(
                category.isEmpty()
                        ? "Tanpa kategori"
                        : category,
                17,
                COLOR_GREEN,
                true
        );

        // Isi laporan.
        TextView tvContent = createText(
                content.isEmpty()
                        ? "Tidak ada isi laporan."
                        : content,
                14,
                COLOR_TEXT,
                false
        );

        tvContent.setMaxLines(4);

        // Pelapor.
        TextView tvUser = createText(
                "Pelapor: " + userName,
                13,
                COLOR_SECONDARY,
                false
        );

        // Tanggal.
        TextView tvDate = createText(
                "Tanggal: " + formatDate(createdAt),
                12,
                COLOR_MUTED,
                false
        );

        // Status.
        TextView tvStatus = createText(
                "STATUS: " + status.toUpperCase(Locale.ROOT),
                12,
                getStatusColor(status),
                true
        );

        // Tombol detail.
        Button btnDetail = createCyberButton(
                "LIHAT DETAIL",
                COLOR_GREEN,
                Color.rgb(6, 27, 32)
        );

        btnDetail.setOnClickListener(v -> {

            if (reportId > 0) {

                loadReportDetail(reportId);

            } else {

                Toast.makeText(
                        this,
                        "ID laporan tidak valid.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });


        card.addView(tvCategory);

        addSpacing(card, 10);

        card.addView(tvContent);

        addSpacing(card, 12);

        card.addView(tvUser);

        addSpacing(card, 5);

        card.addView(tvDate);

        addSpacing(card, 7);

        card.addView(tvStatus);

        addSpacing(card, 12);

        card.addView(btnDetail);

        layoutReportList.addView(card);
    }

    // ==========================================
    // LOAD REPORT DETAIL
    // ==========================================

    private void loadReportDetail(int reportId) {

        String authorization = getAuthorizationToken();

        if (authorization == null) {

            sessionManager.clearSession();

            redirectToLogin();
            return;
        }

        if (currentCall != null) {
            currentCall.cancel();
        }

        showLoading(true);

        currentCall = ApiClient.getApiService()
                .getAdminScamReportDetail(
                        authorization,
                        reportId
                );

        currentCall.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    Call<JsonObject> call,
                    Response<JsonObject> response
            ) {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                showLoading(false);

                if (response.isSuccessful()
                        && response.body() != null) {

                    JsonObject report =
                            extractReportObject(response.body());

                    if (report != null) {

                        showReportDetail(report);

                    } else {

                        Toast.makeText(
                                AdminDashboardActivity.this,
                                "Data detail laporan tidak ditemukan.",
                                Toast.LENGTH_LONG
                        ).show();
                    }

                } else {

                    handleApiError(response);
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

                showLoading(false);

                Toast.makeText(
                        AdminDashboardActivity.this,
                        "Gagal mengambil detail laporan: "
                                + t.getLocalizedMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    // ==========================================
    // EXTRACT DETAIL OBJECT
    // ==========================================

    private JsonObject extractReportObject(JsonObject response) {

        if (response == null) {
            return null;
        }

        JsonObject data = response;

        if (response.has("data")
                && response.get("data").isJsonObject()) {

            data = response.getAsJsonObject("data");

            if (data.has("data")
                    && data.get("data").isJsonObject()) {

                data = data.getAsJsonObject("data");
            }
        }

        if (data.has("report")
                && data.get("report").isJsonObject()) {

            data = data.getAsJsonObject("report");
        }

        if (data.has("id")) {
            return data;
        }

        return null;
    }

    // ==========================================
    // SHOW REPORT DETAIL
    // ==========================================

    private void showReportDetail(JsonObject report) {

        int reportId = getInt(report, "id", -1);

        String category = getString(report, "category");

        String content = getString(report, "reported_content");

        String description = getString(report, "description");

        String evidenceUrl = getString(report, "evidence_url");

        String status = getString(report, "status");

        String adminNotes = getString(report, "admin_notes");

        String createdAt = getString(report, "created_at");

        String userName = "Pengguna";

        String userEmail = "";

        if (report.has("user")
                && report.get("user").isJsonObject()) {

            JsonObject user = report.getAsJsonObject("user");

            userName = getString(user, "name");

            userEmail = getString(user, "email");
        }

        // Layout isi dialog.
        LinearLayout detailLayout = new LinearLayout(this);

        detailLayout.setOrientation(LinearLayout.VERTICAL);

        detailLayout.setPadding(
                dp(22),
                dp(18),
                dp(22),
                dp(18)
        );

        detailLayout.setBackgroundColor(Color.WHITE);

        addDetailSection(
                detailLayout,
                "ID LAPORAN",
                "#" + reportId
        );

        addDetailSection(
                detailLayout,
                "KATEGORI",
                category
        );

        addDetailSection(
                detailLayout,
                "ISI LAPORAN",
                content
        );

        addDetailSection(
                detailLayout,
                "DESKRIPSI",
                description.isEmpty() ? "-" : description
        );

        addDetailSection(
                detailLayout,
                "URL BUKTI",
                evidenceUrl.isEmpty() ? "-" : evidenceUrl
        );

        addDetailSection(
                detailLayout,
                "NAMA PELAPOR",
                userName
        );

        if (!userEmail.isEmpty()) {

            addDetailSection(
                    detailLayout,
                    "EMAIL PELAPOR",
                    userEmail
            );
        }

        addDetailSection(
                detailLayout,
                "STATUS LAPORAN",
                status.toUpperCase(Locale.ROOT)
        );

        addDetailSection(
                detailLayout,
                "CATATAN ADMIN",
                adminNotes.isEmpty()
                        ? "Belum ada catatan."
                        : adminNotes
        );

        addDetailSection(
                detailLayout,
                "TANGGAL LAPORAN",
                formatDate(createdAt)
        );

        ScrollView scrollView = new ScrollView(this);

        scrollView.setFillViewport(false);

        scrollView.setBackgroundColor(Color.WHITE);

        scrollView.addView(detailLayout);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Detail Laporan #" + reportId)
                .setView(scrollView)
                .setPositiveButton("UBAH STATUS", null)
                .setNegativeButton("TUTUP", null)
                .create();

        dialog.setOnShowListener(d -> {

            if (dialog.getWindow() != null) {

                GradientDrawable dialogBackground =
                        new GradientDrawable();

                dialogBackground.setColor(Color.WHITE);

                dialogBackground.setCornerRadius(dp(18));

                dialog.getWindow().setBackgroundDrawable(
                        dialogBackground
                );
            }

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setTextColor(COLOR_GREEN_DARK);

            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                    .setTextColor(
                            Color.rgb(70, 85, 105)
                    );

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        dialog.dismiss();

                        showUpdateDialog(report);
                    });
        });

        dialog.show();

        activeDialog = dialog;
    }

    // ==========================================
    // DETAIL SECTION
    // ==========================================

    private void addDetailSection(
            LinearLayout layout,
            String label,
            String value
    ) {

        TextView tvLabel = createText(
                label,
                11,
                COLOR_GREEN_DARK,
                true
        );

        tvLabel.setLetterSpacing(0.06f);

        TextView tvValue = createText(
                value.isEmpty() ? "-" : value,
                15,
                COLOR_DARK_TEXT,
                false
        );

        tvValue.setLineSpacing(
                dp(3),
                1.0f
        );

        tvValue.setPadding(
                0,
                dp(5),
                0,
                0
        );

        layout.addView(tvLabel);

        layout.addView(tvValue);

        addSpacing(layout, 17);

        View divider = new View(this);

        divider.setBackgroundColor(
                Color.rgb(229, 234, 240)
        );

        layout.addView(
                divider,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(1)
                )
        );

        addSpacing(layout, 14);
    }

    // ==========================================
    // UPDATE STATUS DIALOG
    // ==========================================

    private void showUpdateDialog(JsonObject report) {

        int reportId = getInt(report, "id", -1);

        if (reportId <= 0) {
            return;
        }

        LinearLayout form = new LinearLayout(this);

        form.setOrientation(LinearLayout.VERTICAL);

        form.setPadding(
                dp(22),
                dp(12),
                dp(22),
                dp(12)
        );

        form.setBackgroundColor(Color.WHITE);

        TextView tvStatusLabel = createText(
                "STATUS LAPORAN",
                12,
                COLOR_GREEN_DARK,
                true
        );

        Spinner spinnerStatus = new Spinner(this);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                reportStatuses
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerStatus.setAdapter(adapter);

        String currentStatus = getString(report, "status");

        int selectedPosition = 0;

        for (int i = 0; i < reportStatuses.length; i++) {

            if (reportStatuses[i].equalsIgnoreCase(currentStatus)) {

                selectedPosition = i;
                break;
            }
        }

        spinnerStatus.setSelection(selectedPosition);

        TextView tvNotesLabel = createText(
                "CATATAN PEMERIKSAAN ADMINISTRATOR",
                12,
                COLOR_GREEN_DARK,
                true
        );

        EditText etAdminNotes = new EditText(this);

        etAdminNotes.setTextColor(COLOR_DARK_TEXT);

        etAdminNotes.setHintTextColor(
                Color.rgb(140, 150, 165)
        );

        etAdminNotes.setHint(
                "Tuliskan hasil pemeriksaan laporan..."
        );

        etAdminNotes.setGravity(Gravity.TOP);

        etAdminNotes.setMinLines(4);

        etAdminNotes.setPadding(
                dp(12),
                dp(12),
                dp(12),
                dp(12)
        );

        etAdminNotes.setBackground(
                createRoundedBackground(
                        Color.rgb(247, 249, 252),
                        Color.rgb(210, 220, 230),
                        10
                )
        );

        etAdminNotes.setText(
                getString(report, "admin_notes")
        );

        form.addView(tvStatusLabel);

        addSpacing(form, 8);

        form.addView(
                spinnerStatus,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(50)
                )
        );

        addSpacing(form, 18);

        form.addView(tvNotesLabel);

        addSpacing(form, 8);

        form.addView(
                etAdminNotes,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                )
        );

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Perbarui Laporan #" + reportId)
                .setView(form)
                .setPositiveButton("SIMPAN", null)
                .setNegativeButton("BATAL", null)
                .create();

        dialog.setOnShowListener(d -> {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setTextColor(COLOR_GREEN_DARK);

            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                    .setTextColor(
                            Color.rgb(70, 85, 105)
                    );

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        String selectedStatus =
                                spinnerStatus.getSelectedItem().toString();

                        String notes = etAdminNotes.getText()
                                .toString()
                                .trim();

                        updateReportStatus(
                                reportId,
                                selectedStatus,
                                notes,
                                dialog
                        );
                    });
        });

        dialog.show();

        activeDialog = dialog;
    }

    // ==========================================
    // UPDATE REPORT STATUS API
    // ==========================================

    private void updateReportStatus(
            int reportId,
            String status,
            String notes,
            AlertDialog dialog
    ) {

        String authorization = getAuthorizationToken();

        if (authorization == null) {

            sessionManager.clearSession();

            redirectToLogin();
            return;
        }

        JsonObject request = new JsonObject();

        request.addProperty("status", status);

        request.addProperty("admin_notes", notes);

        Toast.makeText(
                this,
                "Menyimpan perubahan...",
                Toast.LENGTH_SHORT
        ).show();

        if (currentCall != null) {
            currentCall.cancel();
        }

        currentCall = ApiClient.getApiService()
                .updateAdminScamReport(
                        authorization,
                        reportId,
                        request
                );

        currentCall.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    Call<JsonObject> call,
                    Response<JsonObject> response
            ) {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                if (response.isSuccessful()) {

                    dialog.dismiss();

                    Toast.makeText(
                            AdminDashboardActivity.this,
                            "Status laporan berhasil diperbarui.",
                            Toast.LENGTH_LONG
                    ).show();

                    loadReports();

                } else {

                    handleApiError(response);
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
                        AdminDashboardActivity.this,
                        "Gagal memperbarui laporan: "
                                + t.getLocalizedMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    // ==========================================
    // HANDLE API ERROR
    // ==========================================

    private void handleApiError(Response<JsonObject> response) {

        String message = "Terjadi kesalahan pada server.";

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

        if (response.code() == 401) {

            sessionManager.clearSession();

            Toast.makeText(
                    this,
                    "Sesi login berakhir. Silakan login kembali.",
                    Toast.LENGTH_LONG
            ).show();

            redirectToLogin();
            return;
        }

        if (response.code() == 403) {

            message = "Akses ditolak. Khusus administrator.";
        }

        Toast.makeText(
                this,
                "HTTP " + response.code() + ": " + message,
                Toast.LENGTH_LONG
        ).show();
    }

    // ==========================================
    // LOADING
    // ==========================================

    private void showLoading(boolean loading) {

        progressBar.setVisibility(
                loading ? View.VISIBLE : View.GONE
        );

        btnRefreshReports.setEnabled(!loading);
    }

    // ==========================================
    // LOGOUT
    // ==========================================

    private void logout() {

        new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Apakah kamu yakin ingin keluar?")
                .setPositiveButton(
                        "YA, LOGOUT",
                        (dialog, which) -> {

                            if (currentCall != null) {
                                currentCall.cancel();
                            }

                            sessionManager.clearSession();

                            redirectToLogin();
                        }
                )
                .setNegativeButton("BATAL", null)
                .show();
    }

    // ==========================================
    // REDIRECT TO LOGIN
    // ==========================================

    private void redirectToLogin() {

        Intent intent = new Intent(
                AdminDashboardActivity.this,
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
    // CREATE TEXT
    // ==========================================

    private TextView createText(
            String text,
            float size,
            int color,
            boolean bold
    ) {

        TextView view = new TextView(this);

        view.setText(text);

        view.setTextSize(size);

        view.setTextColor(color);

        if (bold) {

            view.setTypeface(
                    null,
                    Typeface.BOLD
            );
        }

        return view;
    }

    // ==========================================
    // CYBER BUTTON
    // ==========================================

    private Button createCyberButton(
            String text,
            int backgroundColor,
            int textColor
    ) {

        Button button = new Button(this);

        button.setText(text);

        button.setTextSize(13);

        button.setTextColor(textColor);

        button.setTypeface(

                null,
                Typeface.BOLD
        );

        button.setAllCaps(false);

        button.setBackgroundTintList(
                ColorStateList.valueOf(backgroundColor)
        );

        return button;
    }

    // ==========================================
    // ROUNDED BACKGROUND
    // ==========================================

    private GradientDrawable createRoundedBackground(
            int backgroundColor,
            int strokeColor,
            int radius
    ) {

        GradientDrawable drawable = new GradientDrawable();

        drawable.setColor(backgroundColor);

        drawable.setCornerRadius(dp(radius));

        drawable.setStroke(
                dp(1),
                strokeColor
        );

        return drawable;
    }

    // ==========================================
    // SPACING
    // ==========================================

    private void addSpacing(
            LinearLayout layout,
            int heightDp
    ) {

        View space = new View(this);

        layout.addView(
                space,
                new LinearLayout.LayoutParams(
                        1,
                        dp(heightDp)
                )
        );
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
    // JSON STRING HELPER
    // ==========================================

    private String getString(
            JsonObject object,
            String key
    ) {

        if (object == null
                || !object.has(key)
                || object.get(key).isJsonNull()) {

            return "";
        }

        try {

            return object.get(key).getAsString();

        } catch (Exception e) {

            return "";
        }
    }

    // ==========================================
    // JSON INTEGER HELPER
    // ==========================================

    private int getInt(
            JsonObject object,
            String key,
            int defaultValue
    ) {

        if (object == null
                || !object.has(key)
                || object.get(key).isJsonNull()) {

            return defaultValue;
        }

        try {

            return object.get(key).getAsInt();

        } catch (Exception e) {

            return defaultValue;
        }
    }

    // ==========================================
    // STATUS COLOR
    // ==========================================

    private int getStatusColor(String status) {

        if (status == null) {
            return COLOR_SECONDARY;
        }

        switch (status.toLowerCase(Locale.ROOT)) {

            case "verified":

                return Color.rgb(54, 224, 161);

            case "processing":

                return Color.rgb(255, 193, 80);

            case "rejected":

                return Color.rgb(255, 105, 105);

            case "pending":
            default:

                return Color.rgb(115, 185, 255);
        }
    }

    // ==========================================
    // DATE FORMAT
    // ==========================================

    private String formatDate(String dateString) {

        if (dateString == null || dateString.isEmpty()) {
            return "-";
        }

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd HH:mm:ss"
        };

        for (String pattern : patterns) {

            try {

                SimpleDateFormat inputFormat =
                        new SimpleDateFormat(
                                pattern,
                                Locale.US
                        );

                inputFormat.setTimeZone(
                        TimeZone.getTimeZone("UTC")
                );

                Date date = inputFormat.parse(dateString);

                if (date != null) {

                    SimpleDateFormat outputFormat =
                            new SimpleDateFormat(
                                    "dd MMM yyyy, HH:mm",
                                    new Locale("id", "ID")
                            );

                    outputFormat.setTimeZone(
                            TimeZone.getDefault()
                    );

                    return outputFormat.format(date);
                }

            } catch (Exception ignored) {
                // Coba pola tanggal berikutnya.
            }
        }

        return dateString;
    }

    // ==========================================
    // ACTIVITY DESTROYED
    // ==========================================

    @Override
    protected void onDestroy() {

        if (currentCall != null) {

            currentCall.cancel();

            currentCall = null;
        }

        if (activeDialog != null && activeDialog.isShowing()) {

            activeDialog.dismiss();

            activeDialog = null;
        }

        super.onDestroy();
    }
}
