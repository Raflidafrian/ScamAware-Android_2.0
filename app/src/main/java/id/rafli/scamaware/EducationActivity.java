package id.rafli.scamaware;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

public class EducationActivity extends AppCompatActivity {

    private LinearLayout cardPhishing;
    private LinearLayout cardSocialEngineering;
    private LinearLayout cardOtp;
    private LinearLayout cardMarketplace;
    private LinearLayout cardPrivacy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_education);

        cardPhishing = findViewById(R.id.cardPhishing);
        cardSocialEngineering = findViewById(R.id.cardSocialEngineering);
        cardOtp = findViewById(R.id.cardOtp);
        cardMarketplace = findViewById(R.id.cardMarketplace);
        cardPrivacy = findViewById(R.id.cardPrivacy);

        // 1. Phishing
        cardPhishing.setOnClickListener(v -> openDetail(
                "Phishing",
                "Kenali pesan dan website palsu yang mencoba mencuri informasi.",
                "PHISHING\n\n" +
                        "Phishing adalah teknik penipuan digital yang digunakan " +
                        "untuk memperoleh informasi sensitif seperti username, " +
                        "password, kode OTP, atau informasi keuangan.\n\n" +

                        "INDIKATOR PHISHING\n\n" +
                        "• Pesan mengaku berasal dari layanan resmi.\n" +
                        "• Terdapat tautan yang tidak dikenal.\n" +
                        "• Meminta informasi rahasia.\n" +
                        "• Menggunakan bahasa yang mendesak.\n" +
                        "• Menawarkan hadiah yang tidak masuk akal.\n\n" +

                        "CARA MENGHINDARI\n\n" +
                        "• Periksa alamat pengirim.\n" +
                        "• Jangan klik tautan sembarangan.\n" +
                        "• Buka website melalui alamat resmi.\n" +
                        "• Jangan membagikan kode OTP.\n" +
                        "• Verifikasi informasi melalui saluran resmi."
        ));

        // 2. Social Engineering
        cardSocialEngineering.setOnClickListener(v -> openDetail(
                "Social Engineering",
                "Pelajari teknik manipulasi psikologis yang digunakan penipu.",
                "SOCIAL ENGINEERING\n\n" +
                        "Social engineering adalah teknik manipulasi psikologis " +
                        "yang digunakan untuk memengaruhi seseorang agar " +
                        "memberikan informasi atau melakukan tindakan tertentu.\n\n" +

                        "TEKNIK YANG SERING DIGUNAKAN\n\n" +
                        "• Mengaku sebagai petugas bank.\n" +
                        "• Mengaku sebagai customer service.\n" +
                        "• Memanfaatkan rasa takut atau panik.\n" +
                        "• Menawarkan hadiah atau keuntungan.\n" +
                        "• Memanfaatkan kepercayaan korban.\n\n" +

                        "CARA MENGHINDARI\n\n" +
                        "• Jangan terburu-buru mengambil keputusan.\n" +
                        "• Verifikasi identitas melalui saluran resmi.\n" +
                        "• Jangan memberikan informasi rahasia.\n" +
                        "• Abaikan tekanan atau ancaman yang tidak terverifikasi.\n" +
                        "• Hubungi pihak terkait secara langsung."
        ));

        // 3. OTP & Password Security
        cardOtp.setOnClickListener(v -> openDetail(
                "OTP & Password Security",
                "Lindungi kode OTP, password, PIN, dan akun digital.",
                "OTP & PASSWORD SECURITY\n\n" +
                        "OTP dan password merupakan informasi penting " +
                        "untuk melindungi akun digital.\n\n" +

                        "PRINSIP KEAMANAN\n\n" +
                        "• Jangan membagikan OTP kepada siapa pun.\n" +
                        "• Gunakan password yang kuat.\n" +
                        "• Hindari menggunakan password yang sama pada banyak akun.\n" +
                        "• Aktifkan autentikasi multifaktor jika tersedia.\n" +
                        "• Jangan menggunakan PIN yang mudah ditebak.\n" +
                        "• Hindari menyimpan password pada perangkat yang tidak aman.\n\n" +

                        "TIPS PASSWORD\n\n" +
                        "Gunakan kombinasi karakter yang panjang dan unik. " +
                        "Pertimbangkan penggunaan password manager yang terpercaya."
        ));

        // 4. Marketplace Scam
        cardMarketplace.setOnClickListener(v -> openDetail(
                "Marketplace Scam",
                "Hindari penipuan dalam transaksi jual beli online.",
                "MARKETPLACE SCAM\n\n" +
                        "Marketplace scam merupakan penipuan yang terjadi " +
                        "dalam aktivitas jual beli online.\n\n" +

                        "INDIKATOR YANG PERLU DIWASPADAI\n\n" +
                        "• Harga barang tidak wajar.\n" +
                        "• Penjual meminta transaksi di luar platform.\n" +
                        "• Bukti pembayaran palsu.\n" +
                        "• Tautan pembayaran tidak resmi.\n" +
                        "• Meminta biaya tambahan yang tidak jelas.\n\n" +

                        "CARA MENGHINDARI\n\n" +
                        "• Gunakan sistem transaksi resmi.\n" +
                        "• Periksa reputasi penjual.\n" +
                        "• Jangan percaya bukti transfer tanpa verifikasi.\n" +
                        "• Jangan mengakses tautan pembayaran yang tidak terverifikasi.\n" +
                        "• Simpan bukti transaksi."
        ));

        // 5. Data Privacy
        cardPrivacy.setOnClickListener(v -> openDetail(
                "Data Privacy",
                "Ketahui cara menjaga informasi pribadi di dunia digital.",
                "DATA PRIVACY\n\n" +
                        "Data privacy merupakan perlindungan terhadap " +
                        "informasi pribadi agar tidak disalahgunakan.\n\n" +

                        "CONTOH DATA PRIBADI\n\n" +
                        "• Nomor telepon.\n" +
                        "• Alamat rumah.\n" +
                        "• Nomor identitas.\n" +
                        "• Informasi rekening.\n" +
                        "• Password dan kode OTP.\n" +
                        "• Informasi pribadi lainnya.\n\n" +

                        "CARA MENJAGA PRIVASI\n\n" +
                        "• Batasi informasi pribadi yang dibagikan.\n" +
                        "• Periksa izin aplikasi.\n" +
                        "• Gunakan password yang kuat.\n" +
                        "• Hindari Wi-Fi publik untuk transaksi sensitif.\n" +
                        "• Periksa keamanan akun secara berkala.\n" +
                        "• Jangan mengunggah dokumen pribadi sembarangan."
        ));
    }

    private void openDetail(String title, String description, String content) {

        Intent intent = new Intent(EducationActivity.this,
                EducationDetailActivity.class);

        intent.putExtra("title", title);
        intent.putExtra("description", description);
        intent.putExtra("content", content);

        startActivity(intent);
    }
}