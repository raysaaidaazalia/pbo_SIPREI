package ac.id.polinema.backend;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.util.Locale;
import java.util.UUID;

/**
 * Upload foto produk ke Supabase Storage.
 * Kolom produk.gambar_produk wajib berformat supabase://bucket/nama-file.
 * Isi environment variable SUPABASE_KEY (wajib), SUPABASE_URL dan SUPABASE_BUCKET (opsional).
 */
public final class FotoStorage {
    private static final String ALAMAT = env("SUPABASE_URL", "https://jvoxcqadydisajdfzujf.supabase.co");
    private static final String BUCKET = env("SUPABASE_BUCKET", "foto-produk");
    private static final String KUNCI = System.getenv("SUPABASE_KEY");

    private FotoStorage() {
    }

    private static String env(String nama, String bawaan) {
        String nilai = System.getenv(nama);
        return nilai == null ? bawaan : nilai;
    }

    /** Mengunggah foto dan mengembalikan nilai untuk kolom gambar_produk. */
    public static String upload(File file) throws IOException {
        if (KUNCI == null) {
            throw new IllegalStateException("Isi dulu environment variable SUPABASE_KEY,\n"
                    + "atau ketik langsung supabase://bucket/nama-file.jpg di kolom foto.");
        }
        if (!file.isFile()) {
            throw new IOException("File foto tidak ditemukan.");
        }
        if (file.length() > 2L * 1024 * 1024) {
            throw new IOException("Ukuran foto maksimal 2 MB.");
        }
        boolean png = file.getName().toLowerCase(Locale.ROOT).endsWith(".png");
        String nama = UUID.randomUUID() + (png ? ".png" : ".jpg");

        URL url = new URL(ALAMAT + "/storage/v1/object/" + BUCKET + "/" + nama);
        HttpURLConnection http = (HttpURLConnection) url.openConnection();
        http.setRequestMethod("POST");
        http.setDoOutput(true);
        http.setRequestProperty("apikey", KUNCI);
        http.setRequestProperty("Authorization", "Bearer " + KUNCI);
        http.setRequestProperty("Content-Type", png ? "image/png" : "image/jpeg");
        try (OutputStream out = http.getOutputStream()) {
            out.write(Files.readAllBytes(file.toPath()));
        }
        if (http.getResponseCode() >= 300) {
            throw new IOException("Upload foto gagal (HTTP " + http.getResponseCode() + ").");
        }
        return "supabase://" + BUCKET + "/" + nama;
    }
}