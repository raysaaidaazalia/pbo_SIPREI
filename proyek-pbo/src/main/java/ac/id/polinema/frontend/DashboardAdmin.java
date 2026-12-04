package ac.id.polinema.frontend;

import ac.id.polinema.backend.AuthService;
import ac.id.polinema.backend.User;
import javax.swing.JFrame;

/** Dashboard admin setelah login berhasil; menu utamanya Edit Produk. */
public final class DashboardAdmin extends DashboardFrame {
    private static final long serialVersionUID = 1L;
    private final transient AuthService auth;
    private JFrame editProduk;

    /** Membuat dashboard untuk admin yang baru masuk. */
    DashboardAdmin(AuthService auth, User user) {
        super("Dashboard Admin - Griya Sprei", "Dashboard Admin", user);
        this.auth = auth;
        tambahMenu("Edit Produk", "Tambah, ubah, cari, dan hapus data produk.", this::bukaEditProduk);
        selesai();
    }

    private void bukaEditProduk() {
        editProduk = bukaAtauFokus(editProduk, () -> new CRUDproduk(this::kembaliDariProduk));
    }

    private void kembaliDariProduk() {
        editProduk = null;
        setState(JFrame.NORMAL);
        toFront();
        requestFocus();
    }

    @Override
    void bukaLogin() {
        new LoginAdmin(auth).setVisible(true);
    }
}
