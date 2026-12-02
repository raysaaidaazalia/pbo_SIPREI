package ac.id.polinema.frontend;

import ac.id.polinema.backend.Pesanan;
import ac.id.polinema.backend.Produk;
import java.awt.Container;
import java.awt.Font;
import java.awt.Rectangle;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * Form buat pesanan: satu pesanan berisi satu produk (tanpa keranjang).
 * Harga tidak ditampilkan; tagihan ditetapkan admin saat verifikasi pesanan.
 */
public final class FormPemesanan extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(FormPemesanan.class.getName());
    private static final int LEBAR_FRAME = 780;
    private static final int TINGGI_FRAME = 600;

    // Posisi komponen: x, y, lebar, tinggi
    private static final Rectangle GARIS_1 = new Rectangle(20, 230, 730, 2);
    private static final Rectangle GARIS_2 = new Rectangle(20, 450, 730, 2);
    private static final Rectangle LBL_INFO = new Rectangle(20, 462, 730, 25);
    private static final Rectangle BTN_BATAL = new Rectangle(480, 505, 120, 34);
    private static final Rectangle BTN_BUAT = new Rectangle(610, 505, 140, 34);

    private final long idUser;
    private final transient Pesanan.Crud crud = new Pesanan.Crud();
    private final IsianProduk isianProduk;
    private final IsianPengiriman isianPengiriman;

    private FormPemesanan(long idUser, String namaUser, int idProduk) {
        super("Form Pemesanan - SIPREI");
        this.idUser = idUser;
        setSize(LEBAR_FRAME, TINGGI_FRAME);
        setLayout(null);   // posisi komponen diatur manual dengan setBounds
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        Container layar = getContentPane();
        isianProduk = new IsianProduk(layar);
        isianPengiriman = new IsianPengiriman(layar, namaUser);
        Bantu.pasang(layar, new JSeparator(), GARIS_1);
        Bantu.pasang(layar, new JSeparator(), GARIS_2);
        Bantu.pasang(layar, new JLabel("Status awal: Menunggu verifikasi admin. "
                + "Total tagihan diinformasikan setelah admin memverifikasi pesanan."), LBL_INFO);
        Bantu.tombol(layar, "Batal", BTN_BATAL).addActionListener(event -> dispose());
        Bantu.tombol(layar, "Buat Pesanan", BTN_BUAT).addActionListener(event -> buatPesanan());
        RoseTheme.apply(layar);

        try {
            isianProduk.isiProduk(new Produk().getAll(), idProduk);
        } catch (SQLException exception) {
            gagal(exception);
        }
    }

    /** Membuka form pemesanan untuk user yang login; produk dipilih sendiri di form. */
    public static void buka(long idLogin, String namaLogin) {
        buka(idLogin, namaLogin, 0);
    }

    /** Membuka form pemesanan dengan produk yang sudah dipilih, misalnya dari halaman katalog. */
    public static void buka(long idLogin, String namaLogin, int idProdukDipilih) {
        SwingUtilities.invokeLater(() -> new FormPemesanan(idLogin, namaLogin, idProdukDipilih).setVisible(true));
    }

    /** Uji coba tanpa form login: argumen opsional [id_user] [nama]; tanpa argumen memakai user id 1. */
    public static void main(String[] args) {
        long id = args.length > 0 ? Long.parseLong(args[0]) : 1L;
        buka(id, args.length > 1 ? args[1] : "User " + id);
    }

    private void buatPesanan() {
        try {
            Pesanan pesanan = isianPengiriman.baca(idUser);
            pesanan.setItem(isianProduk.baca());
            String invoice = crud.simpan(pesanan);
            JOptionPane.showMessageDialog(this, "Pesanan " + invoice + " berhasil dibuat.\n"
                    + "Status: menunggu verifikasi admin.\n"
                    + "Total tagihan akan muncul di Pesanan Saya setelah diverifikasi.");
            isianProduk.kosongkan();
            isianPengiriman.kosongkan();
        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage());
        } catch (SQLException exception) {
            gagal(exception);
        }
    }

    private void gagal(SQLException exception) {
        LOGGER.log(Level.WARNING, "Gagal mengakses database", exception);
        JOptionPane.showMessageDialog(this, "Database tidak dapat diakses: " + exception.getMessage(),
                "Form Pemesanan", JOptionPane.ERROR_MESSAGE);
    }

    /** Bagian 1: produk, ukuran (standar atau custom), jumlah, tambahan sarung, dan catatan. */
    private static final class IsianProduk {
        private static final Rectangle JUDUL = new Rectangle(20, 15, 300, 25);
        private static final Rectangle LBL_PRODUK = new Rectangle(20, 50, 120, 25);
        private static final Rectangle CMB_PRODUK = new Rectangle(140, 50, 330, 25);
        private static final Rectangle LBL_UKURAN = new Rectangle(20, 85, 120, 25);
        private static final Rectangle CMB_UKURAN = new Rectangle(140, 85, 150, 25);
        private static final Rectangle LBL_INFO = new Rectangle(300, 85, 450, 25);
        private static final Rectangle LBL_PANJANG = new Rectangle(20, 120, 120, 25);
        private static final Rectangle TXT_PANJANG = new Rectangle(140, 120, 70, 25);
        private static final Rectangle LBL_LEBAR = new Rectangle(230, 120, 90, 25);
        private static final Rectangle TXT_LEBAR = new Rectangle(320, 120, 70, 25);
        private static final Rectangle LBL_TINGGI = new Rectangle(410, 120, 110, 25);
        private static final Rectangle TXT_TINGGI = new Rectangle(520, 120, 70, 25);
        private static final Rectangle LBL_JUMLAH = new Rectangle(20, 155, 120, 25);
        private static final Rectangle TXT_JUMLAH = new Rectangle(140, 155, 70, 25);
        private static final Rectangle LBL_SARBAN = new Rectangle(230, 155, 100, 25);
        private static final Rectangle TXT_SARBAN = new Rectangle(330, 155, 60, 25);
        private static final Rectangle LBL_SARGUL = new Rectangle(410, 155, 100, 25);
        private static final Rectangle TXT_SARGUL = new Rectangle(520, 155, 70, 25);
        private static final Rectangle LBL_CATATAN = new Rectangle(20, 190, 120, 25);
        private static final Rectangle TXT_CATATAN = new Rectangle(140, 190, 610, 25);

        private final List<Produk> daftarProduk = new ArrayList<>();
        private final JComboBox<String> cmbProduk = new JComboBox<>();
        private final JComboBox<Pesanan.TipeUkuran> cmbUkuran = new JComboBox<>(Pesanan.TipeUkuran.values());
        private final JLabel lblInfo = new JLabel();
        private final JTextField txtPanjang = new JTextField();
        private final JTextField txtLebar = new JTextField();
        private final JTextField txtTinggi = new JTextField();
        private final JTextField txtJumlah = new JTextField();
        private final JTextField txtSarban = new JTextField();
        private final JTextField txtSargul = new JTextField();
        private final JTextField txtCatatan = new JTextField();

        IsianProduk(Container layar) {
            Bantu.pasang(layar, Bantu.judul("1. Produk dan Ukuran"), JUDUL);
            Bantu.pasang(layar, new JLabel("Produk *"), LBL_PRODUK);
            Bantu.pasang(layar, cmbProduk, CMB_PRODUK);
            Bantu.pasang(layar, new JLabel("Ukuran *"), LBL_UKURAN);
            Bantu.pasang(layar, cmbUkuran, CMB_UKURAN);
            Bantu.pasang(layar, lblInfo, LBL_INFO);
            Bantu.pasang(layar, new JLabel("Panjang (cm) *"), LBL_PANJANG);
            Bantu.pasang(layar, txtPanjang, TXT_PANJANG);
            Bantu.pasang(layar, new JLabel("Lebar (cm) *"), LBL_LEBAR);
            Bantu.pasang(layar, txtLebar, TXT_LEBAR);
            Bantu.pasang(layar, new JLabel("Tinggi karet (cm)"), LBL_TINGGI);
            Bantu.pasang(layar, txtTinggi, TXT_TINGGI);
            Bantu.pasang(layar, new JLabel("Jumlah *"), LBL_JUMLAH);
            Bantu.pasang(layar, txtJumlah, TXT_JUMLAH);
            Bantu.pasang(layar, new JLabel("+ Sarung bantal"), LBL_SARBAN);
            Bantu.pasang(layar, txtSarban, TXT_SARBAN);
            Bantu.pasang(layar, new JLabel("+ Sarung guling"), LBL_SARGUL);
            Bantu.pasang(layar, txtSargul, TXT_SARGUL);
            Bantu.pasang(layar, new JLabel("Catatan pesanan"), LBL_CATATAN);
            Bantu.pasang(layar, txtCatatan, TXT_CATATAN);

            // Standar: ukuran diambil dari produk. Custom: ukuran diketik pelanggan.
            cmbProduk.addActionListener(event -> aturUkuran());
            cmbUkuran.addActionListener(event -> aturUkuran());
            kosongkan();
        }

        /** Mengisi pilihan produk; idDipilih lebih dari 0 berarti produk itu langsung dipilih. */
        void isiProduk(List<Produk> daftar, int idDipilih) {
            daftarProduk.clear();
            daftarProduk.addAll(daftar);
            cmbProduk.removeAllItems();
            for (Produk produk : daftar) {
                cmbProduk.addItem(produk.getNamaProduk());
            }
            cmbProduk.setSelectedIndex(-1);
            for (int i = 0; i < daftar.size(); i++) {
                if (daftar.get(i).getIdProduk() == idDipilih) {
                    cmbProduk.setSelectedIndex(i);
                }
            }
        }

        /** Membaca isian menjadi item pesanan; melempar IllegalArgumentException jika tidak valid. */
        Pesanan.Item baca() {
            Produk produk = produkTerpilih();
            if (produk == null) {
                throw new IllegalArgumentException("Pilih produk yang dipesan.");
            }
            Pesanan.TipeUkuran tipe = (Pesanan.TipeUkuran) cmbUkuran.getSelectedItem();
            int jumlah = Bantu.angka(txtJumlah, "Jumlah", 1);
            Pesanan.Item item = new Pesanan.Item(produk.getIdProduk(), tipe, jumlah);
            if (tipe == Pesanan.TipeUkuran.STANDAR) {
                Bantu.cekStok(produk, jumlah);
                item.setUkuran(Bantu.bulat(produk.getPanjang()), Bantu.bulat(produk.getLebar()),
                        Bantu.bulatAtauNull(produk.getTinggiKaret()));
            } else {
                item.setUkuran(Bantu.angka(txtPanjang, "Panjang", 1), Bantu.angka(txtLebar, "Lebar", 1),
                        tinggiCustom(produk));
            }
            item.setTambahan(Bantu.angkaOpsional(txtSarban, "Sarung bantal"),
                    Bantu.angkaOpsional(txtSargul, "Sarung guling"));
            item.setCatatan(Bantu.opsional(txtCatatan.getText()));
            return item;
        }

        void kosongkan() {
            cmbProduk.setSelectedIndex(-1);
            cmbUkuran.setSelectedItem(Pesanan.TipeUkuran.STANDAR);
            txtJumlah.setText("1");
            txtSarban.setText("0");
            txtSargul.setText("0");
            txtCatatan.setText("");
            aturUkuran();
        }

        private Produk produkTerpilih() {
            int index = cmbProduk.getSelectedIndex();
            return index == -1 ? null : daftarProduk.get(index);
        }

        private Integer tinggiCustom(Produk produk) {
            if (!Bantu.sprei(produk)) {
                return null;   // tinggi karet hanya untuk sprei
            }
            return Bantu.angka(txtTinggi, "Tinggi karet", 1);
        }

        private void aturUkuran() {
            Produk produk = produkTerpilih();
            boolean custom = cmbUkuran.getSelectedItem() == Pesanan.TipeUkuran.CUSTOM;
            txtPanjang.setEditable(custom);
            txtLebar.setEditable(custom);
            txtTinggi.setEditable(custom && Bantu.sprei(produk));
            lblInfo.setText(Bantu.infoProduk(produk));
            if (!custom) {
                isiUkuranStandar(produk);
            }
        }

        private void isiUkuranStandar(Produk produk) {
            if (produk == null) {
                txtPanjang.setText("");
                txtLebar.setText("");
                txtTinggi.setText("");
                return;
            }
            txtPanjang.setText(Bantu.teks(produk.getPanjang()));
            txtLebar.setText(Bantu.teks(produk.getLebar()));
            txtTinggi.setText(Bantu.teks(produk.getTinggiKaret()));
        }
    }

    /** Bagian 2: pemesan (user yang login), alamat, catatan alamat, dan metode pengiriman. */
    private static final class IsianPengiriman {
        private static final Rectangle JUDUL = new Rectangle(20, 240, 300, 25);
        private static final Rectangle LBL_PEMESAN = new Rectangle(20, 275, 120, 25);
        private static final Rectangle TXT_PEMESAN = new Rectangle(140, 275, 250, 25);
        private static final Rectangle LBL_ALAMAT = new Rectangle(20, 310, 120, 25);
        private static final Rectangle TXT_ALAMAT = new Rectangle(140, 310, 610, 55);
        private static final Rectangle LBL_CATATAN = new Rectangle(20, 375, 120, 25);
        private static final Rectangle TXT_CATATAN = new Rectangle(140, 375, 610, 25);
        private static final Rectangle LBL_METODE = new Rectangle(20, 410, 120, 25);
        private static final Rectangle CMB_METODE = new Rectangle(140, 410, 200, 25);

        private final JTextArea txtAlamat = new JTextArea();
        private final JTextField txtCatatanAlamat = new JTextField();
        private final JComboBox<Pesanan.Metode> cmbMetode = new JComboBox<>(Pesanan.Metode.values());

        IsianPengiriman(Container layar, String namaUser) {
            JTextField txtPemesan = new JTextField(namaUser);
            txtPemesan.setEditable(false);   // pemesan otomatis user yang sedang login
            txtAlamat.setLineWrap(true);
            Bantu.pasang(layar, Bantu.judul("2. Data Pengiriman"), JUDUL);
            Bantu.pasang(layar, new JLabel("Pemesan"), LBL_PEMESAN);
            Bantu.pasang(layar, txtPemesan, TXT_PEMESAN);
            Bantu.pasang(layar, new JLabel("Alamat lengkap *"), LBL_ALAMAT);
            Bantu.pasang(layar, new JScrollPane(txtAlamat), TXT_ALAMAT);
            Bantu.pasang(layar, new JLabel("Catatan alamat"), LBL_CATATAN);
            Bantu.pasang(layar, txtCatatanAlamat, TXT_CATATAN);
            Bantu.pasang(layar, new JLabel("Pengiriman *"), LBL_METODE);
            Bantu.pasang(layar, cmbMetode, CMB_METODE);
        }

        /** Membaca data pengiriman menjadi pesanan; melempar IllegalArgumentException jika alamat kosong. */
        Pesanan baca(long idPemesan) {
            String alamat = Bantu.opsional(txtAlamat.getText());
            if (alamat == null) {
                throw new IllegalArgumentException("Alamat lengkap wajib diisi.");
            }
            Pesanan pesanan = new Pesanan();
            pesanan.setIdUser(idPemesan);
            pesanan.setAlamat(alamat);
            pesanan.setCatatanAlamat(Bantu.opsional(txtCatatanAlamat.getText()));
            pesanan.setMetode((Pesanan.Metode) cmbMetode.getSelectedItem());
            return pesanan;
        }

        void kosongkan() {
            txtAlamat.setText("");
            txtCatatanAlamat.setText("");
            cmbMetode.setSelectedIndex(0);
        }
    }

    /** Fungsi bantu untuk layout dan membaca isian. */
    private static final class Bantu {
        private static final float UKURAN_JUDUL = 14f;

        private Bantu() {
        }

        static void pasang(Container layar, JComponent komponen, Rectangle posisi) {
            komponen.setBounds(posisi);
            layar.add(komponen);
        }

        static JButton tombol(Container layar, String teks, Rectangle posisi) {
            JButton button = new JButton(teks);
            pasang(layar, button, posisi);
            return button;
        }

        static JLabel judul(String teks) {
            JLabel label = new JLabel(teks);
            label.setFont(label.getFont().deriveFont(Font.BOLD, UKURAN_JUDUL));
            return label;
        }

        /** Membaca angka bulat minimal tertentu; melempar IllegalArgumentException jika tidak valid. */
        static int angka(JTextField input, String kolom, int minimal) {
            int nilai;
            try {
                nilai = Integer.parseInt(input.getText().trim());
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException(kolom + " harus berupa angka.", exception);
            }
            if (nilai < minimal) {
                throw new IllegalArgumentException(kolom + " minimal " + minimal + ".");
            }
            return nilai;
        }

        /** Seperti angka(), tetapi isian kosong dianggap 0. */
        static int angkaOpsional(JTextField input, String kolom) {
            return input.getText().trim().isEmpty() ? 0 : angka(input, kolom, 0);
        }

        static String opsional(String nilai) {
            String bersih = nilai.trim();
            return bersih.isEmpty() ? null : bersih;
        }

        static int bulat(BigDecimal nilai) {
            return nilai.intValue();
        }

        static Integer bulatAtauNull(BigDecimal nilai) {
            return nilai == null ? null : nilai.intValue();
        }

        static String teks(BigDecimal nilai) {
            return nilai == null ? "" : String.valueOf(nilai.intValue());
        }

        /** Ukuran standar memakai stok produk jadi; melempar IllegalArgumentException jika stok kurang. */
        static void cekStok(Produk produk, int jumlah) {
            if (jumlah > produk.getStok()) {
                throw new IllegalArgumentException("Stok ukuran standar tinggal " + produk.getStok()
                        + ". Kurangi jumlah atau pilih ukuran custom.");
            }
        }

        /** True jika produk termasuk kategori sprei (yang memakai tinggi karet). */
        static boolean sprei(Produk produk) {
            return produk != null && "SPREI".equals(produk.getKategori());
        }

        /** Keterangan produk tanpa harga: ukuran standar dan stok. */
        static String infoProduk(Produk produk) {
            if (produk == null) {
                return "Pilih produk terlebih dahulu.";
            }
            String ukuran = teks(produk.getPanjang()) + " x " + teks(produk.getLebar());
            if (produk.getTinggiKaret() != null) {
                ukuran += " x " + teks(produk.getTinggiKaret());
            }
            return "Ukuran standar " + ukuran + " cm, stok " + produk.getStok() + ". Custom tetap bisa dipesan.";
        }
    }
}