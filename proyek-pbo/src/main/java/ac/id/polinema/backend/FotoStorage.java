package ac.id.polinema.backend;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Properties;
import java.util.UUID;

/**
 * Upload foto produk ke Supabase Storage.
 * Kolom produk.gambar_produk wajib berformat supabase://bucket/nama-file.
 * Konfigurasi Supabase dibaca dari supabase.properties di direktori kerja aplikasi.
 */
public final class FotoStorage {
    private static final String FILE_KONFIGURASI = "supabase.properties";
    private static final String ALAMAT_BAWAAN = "https://jvoxcqadydisajdfzujf.supabase.co";
    private static final String BUCKET_BAWAAN = "foto-produk";

    private FotoStorage() {
    }

    private static Properties bacaKonfigurasi() throws IOException {
        File file = cariFileKonfigurasi();
        if (file == null) {
            throw new IllegalStateException("File " + FILE_KONFIGURASI + " belum ada. "
                    + "Salin supabase.properties.example menjadi supabase.properties "
                    + "lalu isi supabase.key. Direktori kerja aplikasi: "
                    + System.getProperty("user.dir"));
        }
        Properties konfigurasi = new Properties();
        try (InputStream input = new FileInputStream(file)) {
            konfigurasi.load(input);
        }
        return konfigurasi;
    }

    private static File cariFileKonfigurasi() {
        File direktori = new File(System.getProperty("user.dir"));
        for (int tingkat = 0; direktori != null && tingkat < 6; tingkat++, direktori = direktori.getParentFile()) {
            File langsung = new File(direktori, FILE_KONFIGURASI);
            if (langsung.isFile()) {
                return langsung;
            }
            File folderProyek = new File(new File(direktori, "proyek-pbo"), FILE_KONFIGURASI);
            if (folderProyek.isFile()) {
                return folderProyek;
            }
        }
        return null;
    }

    /**
     * Mengubah nilai kolom gambar_produk (supabase://bucket/file) menjadi URL HTTPS publik.
     * Kembalikan null jika nilaiKolom kosong atau bukan format supabase://.
     */
    public static String urlPublik(String nilaiKolom) {
        if (nilaiKolom == null || !nilaiKolom.startsWith("supabase://")) {
            return null;
        }
        // supabase://bucket/nama-file → https://<host>/storage/v1/object/public/bucket/nama-file
        String sisa = nilaiKolom.substring("supabase://".length());
        return ALAMAT_BAWAAN + "/storage/v1/object/public/" + sisa;
    }

    /** Mengunggah foto dan mengembalikan nilai untuk kolom gambar_produk. */
    public static String upload(File file) throws IOException {
        Properties konfigurasi = bacaKonfigurasi();
        String alamat = konfigurasi.getProperty("supabase.url", ALAMAT_BAWAAN).trim();
        String bucket = konfigurasi.getProperty("supabase.bucket", BUCKET_BAWAAN).trim();
        String kunci = konfigurasi.getProperty("supabase.key", "").trim();
        if (kunci.isEmpty()) {
            throw new IllegalStateException("Isi supabase.key di file " + FILE_KONFIGURASI
                    + " dengan Supabase publishable/anon key.");
        }
        if (kunci.startsWith("sb_secret_")) {
            throw new IllegalStateException("Jangan gunakan Supabase secret/service_role key di aplikasi desktop. "
                    + "Gunakan publishable key.");
        }
        if (!file.isFile()) {
            throw new IOException("File foto tidak ditemukan.");
        }
        if (file.length() > 2L * 1024 * 1024) {
            throw new IOException("Ukuran foto maksimal 2 MB.");
        }
        boolean png = file.getName().toLowerCase(Locale.ROOT).endsWith(".png");
        String nama = UUID.randomUUID() + (png ? ".png" : ".jpg");

        URL url = new URL(alamat + "/storage/v1/object/" + bucket + "/" + nama);
        HttpURLConnection http = (HttpURLConnection) url.openConnection();
        http.setRequestMethod("POST");
        http.setDoOutput(true);
        http.setRequestProperty("apikey", kunci);
        if (!kunci.startsWith("sb_publishable_")) {
            http.setRequestProperty("Authorization", "Bearer " + kunci);
        }
        http.setRequestProperty("Content-Type", png ? "image/png" : "image/jpeg");
        try (OutputStream out = http.getOutputStream()) {
            out.write(Files.readAllBytes(file.toPath()));
        }
        int status = http.getResponseCode();
        if (status >= 300) {
            String detail = bacaPesanError(http);
            throw new IOException("Upload foto gagal (HTTP " + status + ")."
                    + (detail.isEmpty() ? "" : "\nDetail Supabase: " + detail));
        }
        return "supabase://" + bucket + "/" + nama;
    }

    private static String bacaPesanError(HttpURLConnection http) throws IOException {
        InputStream error = http.getErrorStream();
        if (error == null) {
            return "";
        }
        StringBuilder pesan = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(error, StandardCharsets.UTF_8))) {
            String baris;
            while ((baris = reader.readLine()) != null) {
                if (pesan.length() > 0) {
                    pesan.append(' ');
                }
                pesan.append(baris);
            }
        }
        return pesan.toString();
    }
}