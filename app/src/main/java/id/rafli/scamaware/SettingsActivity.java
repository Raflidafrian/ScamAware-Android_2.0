package id.rafli.scamaware;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonObject;

import id.rafli.scamaware.data.api.ApiClient;
import id.rafli.scamaware.data.session.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SettingsActivity extends AppCompatActivity {

    private LinearLayout btnResetHistory;
    private LinearLayout btnLogout;

    private DatabaseHelper databaseHelper;
    private SessionManager sessionManager;

    private boolean isLoggingOut = false;

    private Call<JsonObject> logoutCall;

    // ==========================================
    // ON CREATE
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_settings);

        // Inisialisasi
        databaseHelper = new DatabaseHelper(this);
        sessionManager = new SessionManager(this);

        // Hubungkan komponen XML
        btnResetHistory = findViewById(R.id.btnResetHistory);
        btnLogout = findViewById(R.id.btnLogout);

        // Event reset history
        btnResetHistory.setOnClickListener(
                v -> confirmResetHistory()
        );

        // Event logout
        btnLogout.setOnClickListener(
                v -> confirmLogout()
        );
    }

    // ==========================================
    // CONFIRM RESET HISTORY
    // ==========================================

    private void confirmResetHistory() {

        new AlertDialog.Builder(this)
                .setTitle("Reset Scan History")
                .setMessage(
                        "Apakah Anda yakin ingin menghapus "
                                + "seluruh riwayat analisis? "
                                + "Data yang dihapus tidak dapat dikembalikan."
                )
                .setNegativeButton("Batal", (dialog, which) -> {
                    dialog.dismiss();
                })
                .setPositiveButton("Hapus", (dialog, which) -> {
                    resetHistory();
                })
                .show();
    }

    // ==========================================
    // RESET HISTORY
    // ==========================================

    private void resetHistory() {

        boolean deleted = databaseHelper.deleteAllScanHistory();

        if (deleted) {

            Toast.makeText(
                    this,
                    "Scan history berhasil dihapus",
                    Toast.LENGTH_SHORT
            ).show();

        } else {

            Toast.makeText(
                    this,
                    "Gagal menghapus scan history",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // ==========================================
    // CONFIRM LOGOUT
    // ==========================================

    private void confirmLogout() {

        if (isLoggingOut) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Konfirmasi Logout")
                .setMessage(
                        "Apakah Anda yakin ingin keluar dari "
                                + "akun ScamAware?\n\n"
                                + "Anda harus login kembali untuk "
                                + "mengakses akun."
                )
                .setNegativeButton("Batal", (dialog, which) -> {
                    dialog.dismiss();
                })
                .setPositiveButton("Ya, Logout", (dialog, which) -> {
                    performLogout();
                })
                .show();
    }

    // ==========================================
    // PERFORM LOGOUT
    // ==========================================

    private void performLogout() {

        if (isLoggingOut) {
            return;
        }

        isLoggingOut = true;

        btnLogout.setEnabled(false);

        String token = sessionManager.getToken();

        // Jika token tidak tersedia, langsung logout lokal.
        if (token == null || token.trim().isEmpty()) {

            finishLogout(
                    "Berhasil keluar dari akun."
            );

            return;
        }

        // Kirim permintaan logout ke Laravel Sanctum.
        logoutCall = ApiClient.getApiService()
                .logout("Bearer " + token);

        logoutCall.enqueue(new Callback<JsonObject>() {

            @Override
            public void onResponse(
                    Call<JsonObject> call,
                    Response<JsonObject> response
            ) {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                if (response.isSuccessful()) {

                    finishLogout(
                            "Logout berhasil."
                    );

                } else {

                    // Tetap hapus sesi lokal agar pengguna
                    // tidak tertahan di aplikasi.
                    finishLogout(
                            "Sesi lokal telah dihapus. "
                                    + "Server merespons HTTP "
                                    + response.code() + "."
                    );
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

                // Logout lokal tetap dilakukan ketika
                // koneksi internet tidak tersedia.
                finishLogout(
                        "Logout lokal berhasil. "
                                + "Server tidak dapat dihubungi."
                );
            }
        });
    }

    // ==========================================
    // FINISH LOGOUT
    // ==========================================

    private void finishLogout(String message) {

        // Hapus seluruh data sesi lokal.
        sessionManager.clearSession();

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();

        // Kembali ke LoginActivity.
        Intent intent = new Intent(
                SettingsActivity.this,
                LoginActivity.class
        );

        // Menghapus Dashboard dan halaman sebelumnya
        // dari back stack.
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

        if (logoutCall != null) {
            logoutCall.cancel();
        }

        super.onDestroy();
    }
}
