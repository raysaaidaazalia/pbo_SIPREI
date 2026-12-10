package ac.id.polinema.frontend;

import ac.id.polinema.backend.AuthService;
import ac.id.polinema.backend.User;
import java.sql.SQLException;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * Jendela login khusus admin (role ADMIN). Pendaftaran admin baru tidak memakai
 * kode registrasi, tetapi harus diverifikasi dengan email dan kata sandi
 * seorang admin yang sudah aktif.
 */
public final class LoginAdmin extends LoginForm {
    private static final long serialVersionUID = 1L;

    /** Membuat jendela login admin dengan kolom email kosong. */
    LoginAdmin(AuthService auth) {
        this(auth, "");
    }

    /** Membuat jendela login admin; kolom email diisi otomatis bila {@code email} tidak kosong. */
    LoginAdmin(AuthService auth, String email) {
        super(auth, "Login Admin - Griya Sprei", "Login Admin",
                "Khusus pengelola toko Griya Sprei.");
        bangun(email);
    }

    /** Membuka form login admin pada event dispatch thread Swing. */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LoginAdmin(new AuthService()).setVisible(true));
    }

    @Override
    User masuk(String email, char[] password) throws SQLException {
        return auth().loginAdmin(email, password);
    }

    @Override
    void berhasil(User user) {
        new DashboardAdmin(auth(), user).setVisible(true);
        dispose();
    }

    @Override
    void tambahTautan(JPanel form) {
        tautan(form, "Belum punya akun admin? Daftar", this::bukaRegister);
        tautan(form, "Kembali ke Login Customer", this::bukaLoginCustomer);
    }

    private void bukaRegister() {
        new Register(auth(), true).setVisible(true);
        dispose();
    }

    private void bukaLoginCustomer() {
        new LoginCustomer(auth(), "").setVisible(true);
        dispose();
    }
}
