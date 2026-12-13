package id.rafli.scamaware.data.session;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionManager {

    private static final String PREF_NAME = "ScamAwareSession";

    private static final String KEY_TOKEN = "auth_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_NAME = "user_name";
    private static final String KEY_EMAIL = "user_email";
    private static final String KEY_ROLE = "user_role";
    private static final String KEY_LOGGED_IN = "is_logged_in";

    private final SharedPreferences preferences;

    public SessionManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Menyimpan sesi menggunakan format lama.
     * Role otomatis diatur menjadi user.
     */
    public void saveSession(
            String token,
            int userId,
            String name,
            String email
    ) {
        saveSession(token, userId, name, email, "user");
    }

    /**
     * Menyimpan sesi pengguna beserta role.
     */
    public void saveSession(
            String token,
            int userId,
            String name,
            String email,
            String role
    ) {
        if (token == null || token.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Token autentikasi tidak boleh kosong."
            );
        }

        if (userId <= 0) {
            throw new IllegalArgumentException(
                    "User ID tidak valid."
            );
        }

        String normalizedRole = normalizeRole(role);

        preferences.edit()
                .putString(KEY_TOKEN, token.trim())
                .putInt(KEY_USER_ID, userId)
                .putString(KEY_NAME, name == null ? "" : name)
                .putString(KEY_EMAIL, email == null ? "" : email)
                .putString(KEY_ROLE, normalizedRole)
                .putBoolean(KEY_LOGGED_IN, true)
                .apply();
    }

    /**
     * Memperbarui informasi profil pengguna.
     */
    public void updateSession(
            int userId,
            String name,
            String email
    ) {
        preferences.edit()
                .putInt(KEY_USER_ID, userId)
                .putString(KEY_NAME, name == null ? "" : name)
                .putString(KEY_EMAIL, email == null ? "" : email)
                .apply();
    }

    /**
     * Mengambil token autentikasi.
     */
    public String getToken() {
        return preferences.getString(KEY_TOKEN, null);
    }

    /**
     * Mengambil ID pengguna.
     */
    public int getUserId() {
        return preferences.getInt(KEY_USER_ID, -1);
    }

    /**
     * Mengambil nama pengguna.
     */
    public String getName() {
        return preferences.getString(KEY_NAME, "");
    }

    /**
     * Mengambil email pengguna.
     */
    public String getEmail() {
        return preferences.getString(KEY_EMAIL, "");
    }

    /**
     * Mengambil role pengguna.
     */
    public String getRole() {
        return normalizeRole(
                preferences.getString(KEY_ROLE, "user")
        );
    }

    /**
     * Memeriksa apakah pengguna memiliki role admin.
     */
    public boolean isAdmin() {
        return "admin".equalsIgnoreCase(getRole());
    }

    /**
     * Memeriksa apakah pengguna sudah login
     * dan memiliki token serta ID yang valid.
     */
    public boolean isLoggedIn() {
        String token = getToken();

        return preferences.getBoolean(KEY_LOGGED_IN, false)
                && token != null
                && !token.trim().isEmpty()
                && getUserId() > 0;
    }

    /**
     * Menghapus seluruh informasi sesi saat logout.
     */
    public void clearSession() {
        preferences.edit()
                .clear()
                .apply();
    }

    /**
     * Menormalisasi role agar tidak kosong.
     */
    private String normalizeRole(String role) {
        if (role == null || role.trim().isEmpty()) {
            return "user";
        }

        return role.trim().toLowerCase();
    }
}
