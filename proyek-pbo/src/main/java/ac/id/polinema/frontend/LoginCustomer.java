package ac.id.polinema.frontend;

import ac.id.polinema.backend.AuthService;
import ac.id.polinema.backend.User;
import java.sql.SQLException;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/** Jendela login khusus pelanggan (role CUSTOMER). */
public final class LoginCustomer extends LoginForm {
    private static final long serialVersionUID = 1L;

    /** Membuat jendela login customer; kolom email diisi otomatis bila {@code email} tidak kosong. */
    LoginCustomer(AuthService auth, String email) {
        super(auth, "Login Customer - Griya Sprei", "Login Customer",
                "Homemade Pillow, Bolster, Sprei, Bedcover, Etc.");
        bangun(email);
    }

    /** Membuka form login customer pada event dispatch thread Swing. */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LoginCustomer(new AuthService(), "").setVisible(true));
    }

    @Override
    User masuk(String email, char[] password) throws SQLException {
        return auth().loginCustomer(email, password);
    }

    @Override
    void berhasil(User user) {
        new DashboardCustomer(auth(), user).setVisible(true);
        dispose();
    }

    @Override
    void tambahTautan(JPanel form) {
        tautan(form, "Belum punya akun? Daftar", this::bukaRegister);
        tautan(form, "Masuk sebagai Admin", this::bukaLoginAdmin);
    }

    private void bukaRegister() {
        new Register(auth()).setVisible(true);
        dispose();
    }

    private void bukaLoginAdmin() {
        new LoginAdmin(auth()).setVisible(true);
        dispose();
    }
}
