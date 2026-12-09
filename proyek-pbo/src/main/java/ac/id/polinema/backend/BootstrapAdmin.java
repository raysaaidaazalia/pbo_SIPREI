package ac.id.polinema.backend;

import java.io.Console;
import java.sql.SQLException;
import java.util.Arrays;

/** Utilitas terminal untuk membuat satu akun admin pertama. */
public final class BootstrapAdmin {
    private BootstrapAdmin() {
    }

    /**
     * Meminta data admin melalui terminal lalu menjalankan bootstrap satu kali.
     *
     * @param args tidak digunakan
     * @throws SQLException jika database gagal diakses
     */
    public static void main(String[] args) throws SQLException {
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Jalankan bootstrap dari terminal interaktif, bukan dari IDE.");
        }

        char[] password = null;
        char[] confirmation = null;
        try {
            String name = console.readLine("Nama lengkap: ");
            String email = console.readLine("Email: ");
            String phone = console.readLine("Nomor HP: ");
            password = console.readPassword("Kata sandi (8-128 karakter): ");
            confirmation = console.readPassword("Ulangi kata sandi: ");
            if (password == null || confirmation == null) {
                throw new IllegalStateException("Input kata sandi tidak lengkap.");
            }

            new AuthService().bootstrapAdmin(name, email, phone, password, confirmation);
            console.printf("Admin pertama berhasil dibuat. Silakan masuk melalui Login Admin.%n");
        } catch (SQLException | IllegalArgumentException | IllegalStateException exception) {
            console.printf("Bootstrap gagal: %s%n", exception.getMessage());
            throw new IllegalStateException("Bootstrap admin gagal.", exception);
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            if (confirmation != null) {
                Arrays.fill(confirmation, '\0');
            }
        }
    }
}
