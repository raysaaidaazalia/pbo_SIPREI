package ac.id.polinema.frontend;

import ac.id.polinema.backend.AuthService;
import ac.id.polinema.backend.User;
import javax.swing.JFrame;

/** Dashboard pelanggan setelah login berhasil; menu utamanya Form Pemesanan. */
public final class DashboardCustomer extends DashboardFrame {
    private static final long serialVersionUID = 1L;
    private final transient AuthService auth;
    private final transient User user;
    private JFrame formPemesanan;

    /** Membuat dashboard untuk pelanggan yang baru masuk. */
    DashboardCustomer(AuthService auth, User user) {
        super("Dashboard Customer - Griya Sprei", "Dashboard Customer", user);
        this.auth = auth;
        this.user = user;
        tambahMenu("Form Pemesanan", "Pilih produk, isi ukuran dan alamat, lalu checkout.", this::bukaFormPemesanan);
        selesai();
    }

    private void bukaFormPemesanan() {
        formPemesanan = bukaAtauFokus(formPemesanan,
                () -> FormPemesanan.buat(user.getIdUser(), user.getNama(), this::kembaliDariPemesanan));
    }

    private void kembaliDariPemesanan() {
        formPemesanan = null;
        setState(JFrame.NORMAL);
        toFront();
        requestFocus();
    }

    @Override
    void bukaLogin() {
        new LoginCustomer(auth, user.getEmail()).setVisible(true);
    }
}
