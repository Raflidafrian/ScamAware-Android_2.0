package id.rafli.scamaware.data.api;

import com.google.gson.JsonObject;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.DELETE;
import retrofit2.http.Path;
import retrofit2.http.PATCH;

public interface ApiService {

    // Tes koneksi API
    @GET("education-articles")
    Call<JsonObject> testConnection();

    // Registrasi
    @POST("auth/register")
    Call<JsonObject> register(
            @Body JsonObject request
    );

    // Login
    @POST("auth/login")
    Call<JsonObject> login(
            @Body JsonObject request
    );

    // Profil pengguna
    @GET("auth/profile")
    Call<JsonObject> getProfile(
            @Header("Authorization") String token
    );

    // Logout
    @POST("auth/logout")
    Call<JsonObject> logout(
            @Header("Authorization") String token
    );

    // Dashboard
    @GET("dashboard")
    Call<JsonObject> getDashboard(
            @Header("Authorization") String token
    );

    // Analisis pesan
    @POST("scan/message")
    Call<JsonObject> scanMessage(
            @Header("Authorization") String token,
            @Body JsonObject request
    );

    // Analisis URL
    @POST("scan/url")
    Call<JsonObject> scanUrl(
            @Header("Authorization") String token,
            @Body JsonObject request
    );

    // Mengambil seluruh riwayat pemindaian
    @GET("scan-histories")
    Call<JsonObject> getScanHistories(
            @Header("Authorization") String token
    );

    // Mengambil detail riwayat berdasarkan ID
    @GET("scan-histories/{id}")
    Call<JsonObject> getScanHistoryDetail(
            @Header("Authorization") String token,
            @Path("id") int id
    );

    // Menghapus riwayat berdasarkan ID
    @DELETE("scan-histories/{id}")
    Call<JsonObject> deleteScanHistory(
            @Header("Authorization") String token,
            @Path("id") int id
    );

    // Menghapus seluruh riwayat pemindaian
    @DELETE("scan-histories")
    Call<JsonObject> deleteAllScanHistories(
            @Header("Authorization") String token
    );


    // ==========================================
    // SCAM REPORTS
    // ==========================================

    // Mengambil seluruh laporan penipuan milik pengguna
    @GET("scam-reports")
    Call<JsonObject> getScamReports(
            @Header("Authorization") String token
    );

    // Mengirim laporan penipuan baru
    @POST("scam-reports")
    Call<JsonObject> createScamReport(
            @Header("Authorization") String token,
            @Body JsonObject request
    );

    // Mengambil detail laporan berdasarkan ID
    @GET("scam-reports/{id}")
    Call<JsonObject> getScamReportDetail(
            @Header("Authorization") String token,
            @Path("id") int id
    );

    // Menghapus laporan berdasarkan ID
    @DELETE("scam-reports/{id}")
    Call<JsonObject> deleteScamReport(
            @Header("Authorization") String token,
            @Path("id") int id
    );

    // ==========================================
// ADMIN SCAM REPORT
// ==========================================

    // Mengambil seluruh laporan pengguna
    @GET("admin/scam-reports")
    Call<JsonObject> getAdminScamReports(
            @Header("Authorization") String token
    );

    // Mengambil detail laporan berdasarkan ID
    @GET("admin/scam-reports/{id}")
    Call<JsonObject> getAdminScamReportDetail(
            @Header("Authorization") String token,
            @Path("id") int id
    );

    // Memperbarui status dan catatan pemeriksaan
    @PATCH("admin/scam-reports/{id}/status")
    Call<JsonObject> updateAdminScamReport(
            @Header("Authorization") String token,
            @Path("id") int id,
            @Body JsonObject request
    );

}
