package ac.id.polinema.frontend;

import ac.id.polinema.backend.Pesanan;
import ac.id.polinema.backend.Produk;
import java.awt.Color;
import java.awt.Container;
import java.awt.Font;
import java.awt.Rectangle;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

/**
 * Form buat pesanan dengan keranjang produk.
 * Harga variasi menjadi referensi; tagihan final ditetapkan admin saat verifikasi pesanan.
 *
 * ALUR UTAMA:
 *   1. Pelanggan pilih produk + ukuran → klik "Tambah ke Keranjang"
 *   2. Pelanggan isi alamat + metode pengiriman
 *   3. Pilih item di keranjang → klik "Checkout" → pesanan tersimpan ke database
 */
public final class FormPemesanan extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(FormPemesanan.class.getName());
    private static final int LEBAR_FRAME = 780;
    private static final int TINGGI_FRAME = 720;

    // Posisi komponen: x, y, lebar, tinggi
    private static final Rectangle GARIS_1 = new Rectangle(20, 262, 730, 2);
    private static final Rectangle GARIS_2 = new Rectangle(20, 476, 730, 2);
    private static final Rectangle LBL_INFO = new Rectangle(20, 657, 730, 25);
    private static final Rectangle ERR_KERANJANG = new Rectangle(20, 609, 320, 10);
    private static final Rectangle BTN_KEMBALI = new Rectangle(355, 619, 150, 30);
    private static final Rectangle BTN_HAPUS = new Rectangle(520, 619, 120, 30);
    private static final Rectangle BTN_BUAT = new Rectangle(650, 619, 100, 30);

    private final long idUser;
    private final transient Pesanan.Crud crud = new Pesanan.Crud();
    private final IsianProduk isianProduk;
    private final IsianPengiriman isianPengiriman;
    private final IsianProduk.Keranjang keranjang;
    private final Runnable kembaliKeDashboard;
    private final JLabel errKeranjang = Bantu.labelError();

    // Konstruktor private → hanya bisa dibuat lewat metode factory buat() di bawah
    private FormPemesanan(long idUser, String namaUser, int idProduk, Runnable kembaliKeDashboard) {
        super("Form Pemesanan - SIPREI");
        this.idUser = idUser;
        this.kembaliKeDashboard = kembaliKeDashboard;
        setUndecorated(true);
        setSize(LEBAR_FRAME, TINGGI_FRAME);
        setLayout(null);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        // Bangun tiga bagian form: produk+ukuran, pengiriman, keranjang
        Container layar = getContentPane();
        isianProduk = new IsianProduk(layar);
        isianPengiriman = new IsianPengiriman(layar, namaUser, this::tambahKeKeranjang);
        keranjang = new IsianProduk.Keranjang(layar);
        Bantu.pasang(layar, new JSeparator(), GARIS_1);
        Bantu.pasang(layar, new JSeparator(), GARIS_2);
        Bantu.pasang(layar, errKeranjang, ERR_KERANJANG);
        Bantu.pasang(layar, new JLabel("Status awal: Menunggu verifikasi admin. "
                + "Total tagihan diinformasikan setelah admin memverifikasi pesanan."), LBL_INFO);
        Bantu.tombol(layar, "Kembali ke Dashboard", BTN_KEMBALI).addActionListener(event -> {
            dispose();
            this.kembaliKeDashboard.run();
        });
        Bantu.tombol(layar, "Hapus Pilihan", BTN_HAPUS).addActionListener(event -> keranjang.hapusPilihan(this));
        Bantu.tombol(layar, "Checkout", BTN_BUAT).addActionListener(event -> buatPesanan());
        RoseTheme.apply(layar);

        // Ambil semua produk dari database saat form dibuka
        try {
            isianProduk.isiProduk(new Produk().getAllForPemesanan(), idProduk);
        } catch (SQLException exception) {
            gagal(exception);
        }

    }

    /** Membuat form pemesanan dengan aksi kembali ke dashboard customer. */
    static FormPemesanan buat(long idLogin, String namaLogin, Runnable kembaliKeDashboard) {
        return new FormPemesanan(idLogin, namaLogin, 0, kembaliKeDashboard);
    }

    // Dipanggil saat tombol "Checkout" diklik
    private void buatPesanan() {
        try {
            // Validasi: keranjang tidak boleh kosong
            List<Pesanan.Item> itemTerpilih = keranjang.getItemTerpilih();
            if (itemTerpilih.isEmpty()) {
                errKeranjang.setText("Pilih minimal satu item di keranjang.");
                throw new IllegalArgumentException("Pilih minimal satu baris item di keranjang sebelum checkout.");
            }
            errKeranjang.setText(" ");
            List<Integer> barisTerpilih = keranjang.getBarisTerpilih();

            int konfirmasi = JOptionPane.showConfirmDialog(this,
                    keranjang.ringkasanTerpilih(), "Konfirmasi Checkout",
                    JOptionPane.YES_NO_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (konfirmasi != JOptionPane.YES_OPTION) return;

            Pesanan pesanan = isianPengiriman.baca(idUser);

            // Masukkan semua item yang dicentang ke dalam objek pesanan
            for (Pesanan.Item item : itemTerpilih) {
                pesanan.addItem(item);
            }

            // Simpan ke database dalam satu transaksi; dapat nomor invoice
            String invoice = crud.simpan(pesanan);
            JOptionPane.showMessageDialog(this, "Pesanan " + invoice + " berhasil dibuat.\n"
                    + "Status: menunggu verifikasi admin.\n"
                    + "Total tagihan akan muncul di Pesanan Saya setelah diverifikasi.");

            // Hapus item yang sudah di-checkout dari tampilan keranjang
            keranjang.hapusBaris(barisTerpilih);
        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage());
        } catch (SQLException exception) {
            gagal(exception);
        }
    }

    // Dipanggil saat tombol "Tambah ke Keranjang" diklik
    private void tambahKeKeranjang() {
        try {
            // Aktifkan semua validasi sekaligus supaya semua pesan error muncul bersamaan
            isianProduk.aktifkanValidasi();
            isianPengiriman.tandaiAlamatWajib();

            // Cek alamat dulu — wajib diisi sebelum boleh menambah item
            String alamat = isianPengiriman.getAlamat();
            if (alamat == null) {
                return;
            }
            // Baca & validasi isian produk → hasilkan objek Item
            Pesanan.Item item = isianProduk.baca();
            // Tambahkan item ke tabel keranjang di layar beserta info alamat
            keranjang.tambah(
                isianProduk.namaProdukTerpilih(),
                isianProduk.hargaProdukTerpilih(),
                isianProduk.hargaSetSarungTerpilih(),
                alamat,
                isianPengiriman.getCatatanAlamat(),
                isianPengiriman.getEkspedisi(),
                item
            );
        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage());
        }
    }

    private void gagal(SQLException exception) {
        LOGGER.log(Level.WARNING, "Gagal mengakses database", exception);
        JOptionPane.showMessageDialog(this, "Database tidak dapat diakses: " + exception.getMessage(),
                "Form Pemesanan", JOptionPane.ERROR_MESSAGE);
    }

    /** Bagian 1: produk, ukuran (standar atau custom), jumlah, tambahan sarung, dan catatan. */
    private static final class IsianProduk {
        // Batas karakter untuk catatan pesanan per item
        private static final int MAX_CATATAN_ITEM = 200; // catatan per produk: maks 200 karakter
        // private static final int MAX_JUMLAH  = 100;
        private static final int MAX_PANJANG = 300;
        private static final int MAX_LEBAR   = 300;
        private static final int MAX_TINGGI  = 50;
        private static final Rectangle JUDUL = new Rectangle(20, 15, 300, 25);
        private static final Rectangle LBL_PRODUK = new Rectangle(20, 50, 120, 25);
        private static final Rectangle CMB_PRODUK = new Rectangle(140, 50, 330, 25);
        private static final Rectangle LBL_HARGA = new Rectangle(20, 85, 120, 25);
        private static final Rectangle TXT_HARGA = new Rectangle(140, 85, 220, 25);
        private static final Rectangle LBL_UKURAN = new Rectangle(20, 120, 120, 25);
        private static final Rectangle CMB_UKURAN = new Rectangle(140, 120, 330, 25);
        private static final Rectangle LBL_PANJANG = new Rectangle(20, 155, 120, 25);
        private static final Rectangle TXT_PANJANG = new Rectangle(140, 155, 70, 25);
        private static final Rectangle LBL_LEBAR = new Rectangle(230, 155, 90, 25);
        private static final Rectangle TXT_LEBAR = new Rectangle(320, 155, 70, 25);
        private static final Rectangle LBL_TINGGI = new Rectangle(410, 155, 110, 25);
        private static final Rectangle TXT_TINGGI = new Rectangle(520, 155, 70, 25);
        private static final Rectangle LBL_JUMLAH = new Rectangle(20, 190, 120, 25);
        private static final Rectangle TXT_JUMLAH = new Rectangle(140, 190, 70, 25);
        private static final Rectangle LBL_SARBAN = new Rectangle(230, 190, 100, 25);
        private static final Rectangle TXT_SARBAN = new Rectangle(330, 190, 60, 25);
        private static final Rectangle LBL_SARGUL = new Rectangle(410, 190, 100, 25);
        private static final Rectangle TXT_SARGUL = new Rectangle(520, 190, 230, 25);
        private static final Rectangle LBL_CATATAN = new Rectangle(20, 225, 120, 25);
        private static final Rectangle TXT_CATATAN = new Rectangle(140, 225, 610, 25);
        private static final Rectangle LBL_FOTO_DISPLAY = new Rectangle(600, 15, 155, 15);
        private static final Rectangle FOTO_DISPLAY = new Rectangle(600, 33, 155, 130);
        private static final Rectangle ERR_PRODUK = new Rectangle(140, 75, 330, 10);
        private static final Rectangle ERR_UKURAN = new Rectangle(140, 145, 180, 10);
        private static final Rectangle ERR_PANJANG = new Rectangle(140, 180, 80, 10);
        private static final Rectangle ERR_LEBAR = new Rectangle(320, 180, 80, 10);
        private static final Rectangle ERR_TINGGI = new Rectangle(520, 180, 120, 10);
        private static final Rectangle ERR_JUMLAH = new Rectangle(140, 215, 90, 10);
        private static final Rectangle ERR_SARBAN = new Rectangle(330, 215, 80, 10);
        private static final Rectangle ERR_CATATAN = new Rectangle(140, 250, 610, 10);

        private final List<Produk> daftarProduk = new ArrayList<>();
        private final JComboBox<String> cmbProduk = new JComboBox<>();
        private final JTextField txtHarga = new JTextField();
        private final JComboBox<PilihanUkuran> cmbUkuran = new JComboBox<>();
        private final JTextField txtPanjang = new JTextField();
        private final JTextField txtLebar = new JTextField();
        private final JTextField txtTinggi = new JTextField();
        private final JTextField txtJumlah = new JTextField();
        private final JTextField txtSarban = new JTextField();
        private final JTextField txtSargul = new JTextField();
        private final JTextField txtCatatan = new JTextField();
        // Label foto: menampilkan thumbnail foto produk dari Supabase (kosong sebelum produk dipilih)
        private final JLabel lblFoto = new JLabel("", JLabel.CENTER);
        private transient javax.swing.SwingWorker<?, ?> workerFoto;
        private final JLabel errProduk = Bantu.labelError();
        private final JLabel errUkuran = Bantu.labelError();
        private final JLabel errPanjang = Bantu.labelError();
        private final JLabel errLebar = Bantu.labelError();
        private final JLabel errTinggi = Bantu.labelError();
        private final JLabel errJumlah = Bantu.labelError();
        private final JLabel errSarban = Bantu.labelError();
        private final JLabel errCatatan = Bantu.labelError();
        private boolean validasiAktif;

        IsianProduk(Container layar) {
            txtHarga.setEditable(false);
            Bantu.pasang(layar, Bantu.judul("1. Produk dan Ukuran"), JUDUL);
            Bantu.pasang(layar, new JLabel("Produk *"), LBL_PRODUK);
            Bantu.pasang(layar, cmbProduk, CMB_PRODUK);
            Bantu.pasang(layar, new JLabel("Harga variasi"), LBL_HARGA);
            Bantu.pasang(layar, txtHarga, TXT_HARGA);
            Bantu.pasang(layar, new JLabel("Ukuran *"), LBL_UKURAN);
            Bantu.pasang(layar, cmbUkuran, CMB_UKURAN);
            Bantu.pasang(layar, new JLabel("Panjang (cm) *"), LBL_PANJANG);
            Bantu.pasang(layar, txtPanjang, TXT_PANJANG);
            Bantu.pasang(layar, new JLabel("Lebar (cm) *"), LBL_LEBAR);
            Bantu.pasang(layar, txtLebar, TXT_LEBAR);
            Bantu.pasang(layar, new JLabel("Tinggi karet (cm)"), LBL_TINGGI);
            Bantu.pasang(layar, txtTinggi, TXT_TINGGI);
            Bantu.pasang(layar, new JLabel("Jumlah *"), LBL_JUMLAH);
            Bantu.pasang(layar, txtJumlah, TXT_JUMLAH);
            Bantu.pasang(layar, new JLabel("Set tambahan"), LBL_SARBAN);
            Bantu.pasang(layar, txtSarban, TXT_SARBAN);
            Bantu.pasang(layar, new JLabel("Ukuran sarung"), LBL_SARGUL);
            Bantu.pasang(layar, txtSargul, TXT_SARGUL);
            Bantu.pasang(layar, new JLabel("Catatan pesanan"), LBL_CATATAN);
            Bantu.pasang(layar, txtCatatan, TXT_CATATAN);
            // Area thumbnail foto produk di kanan atas section 1
            JLabel labelJudul = new JLabel("Foto Produk", JLabel.CENTER);
            labelJudul.setFont(labelJudul.getFont().deriveFont(java.awt.Font.PLAIN, 9f));
            Bantu.pasang(layar, labelJudul, LBL_FOTO_DISPLAY);
            lblFoto.setBorder(javax.swing.BorderFactory.createLineBorder(new java.awt.Color(200, 200, 200)));
            lblFoto.setVerticalAlignment(JLabel.CENTER);
            lblFoto.setFont(lblFoto.getFont().deriveFont(9f));
            Bantu.pasang(layar, lblFoto, FOTO_DISPLAY);
            Bantu.pasang(layar, errProduk, ERR_PRODUK);
            Bantu.pasang(layar, errUkuran, ERR_UKURAN);
            Bantu.pasang(layar, errPanjang, ERR_PANJANG);
            Bantu.pasang(layar, errLebar, ERR_LEBAR);
            Bantu.pasang(layar, errTinggi, ERR_TINGGI);
            Bantu.pasang(layar, errJumlah, ERR_JUMLAH);
            Bantu.pasang(layar, errSarban, ERR_SARBAN);
            Bantu.pasang(layar, errCatatan, ERR_CATATAN);
            txtSargul.setEditable(false);
            Bantu.angkaSajaMaks(txtPanjang, MAX_PANJANG);
            Bantu.angkaSajaMaks(txtLebar,   MAX_LEBAR);
            Bantu.angkaSajaMaks(txtTinggi,  MAX_TINGGI);
            // Bantu.angkaSajaMaks(txtJumlah, MAX_JUMLAH);
            Bantu.angkaSaja(txtSarban);

            // Standar: ukuran diambil dari variasi produk. Custom: ukuran diketik pelanggan.
            cmbProduk.addActionListener(event -> {
                isiPilihanUkuran(produkTerpilih());
                aturUkuran();
                perbaruiValidasi();
                tampilkanFoto(produkTerpilih()); // muat foto dari Supabase saat produk diganti
            });
            cmbUkuran.addActionListener(event -> {
                aturUkuran();
                perbaruiValidasi();
            });
            txtPanjang.getDocument().addDocumentListener(Bantu.documentListener(this::perbaruiValidasi));
            txtLebar.getDocument().addDocumentListener(Bantu.documentListener(this::perbaruiValidasi));
            txtTinggi.getDocument().addDocumentListener(Bantu.documentListener(this::perbaruiValidasi));
            txtJumlah.getDocument().addDocumentListener(Bantu.documentListener(this::perbaruiValidasi));
            txtSarban.getDocument().addDocumentListener(Bantu.documentListener(this::perbaruiValidasi));
            txtCatatan.getDocument().addDocumentListener(Bantu.documentListener(this::perbaruiValidasi));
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
            isiPilihanUkuran(produkTerpilih());
            aturUkuran();
        }

        /**
         * Membaca isian form → membuat objek Item siap masuk keranjang.
         * Melempar IllegalArgumentException jika ada isian yang tidak valid.
         */
        Pesanan.Item baca() {
            // Aktifkan tampilan pesan error di layar
            validasiAktif = true;
            perbaruiValidasi();
            if (txtCatatan.getText().length() > MAX_CATATAN_ITEM) {
                throw new IllegalArgumentException("Catatan pesanan maksimal "
                        + MAX_CATATAN_ITEM + " karakter.");
            }

            // Validasi: produk dan ukuran wajib dipilih
            Produk produk = produkTerpilih();
            if (produk == null) {
                throw new IllegalArgumentException("Pilih produk yang dipesan.");
            }
            PilihanUkuran pilihan = (PilihanUkuran) cmbUkuran.getSelectedItem();
            if (pilihan == null) {
                throw new IllegalArgumentException("Pilih ukuran.");
            }

            // Validasi: jumlah minimal 1, set tambahan boleh 0
            Pesanan.TipeUkuran tipe = pilihan.getTipe();
            if (!validAngka(txtJumlah, 1) || !validTambahan(txtSarban)) {
                // ,MAX_JUMLAH
                throw new IllegalArgumentException("Jumlah minimal 1");
                // MAX_JUMLAH
            }
            int jumlah = Bantu.angka(txtJumlah, "Jumlah", 1);

            // Buat objek Item dengan id produk, tipe ukuran, dan jumlah
            Pesanan.Item item = new Pesanan.Item(produk.getIdProduk(), tipe, jumlah);

            if (tipe == Pesanan.TipeUkuran.STANDAR) {
                // Ukuran STANDAR: diambil langsung dari data variasi produk di database
                Produk.Variasi variasi = pilihan.getVariasi();
                item.setUkuran(variasi.getPanjangKasur(), variasi.getLebarKasur(),
                        Bantu.sprei(produk, pilihan) ? Bantu.bulatAtauNull(produk.getTinggiKaret()) : null);
            } else {
                // Ukuran CUSTOM: diketik pelanggan; tinggi karet hanya untuk sprei
                if (!validAngka(txtPanjang, 1, MAX_PANJANG) || !validAngka(txtLebar, 1, MAX_LEBAR)
                        || (Bantu.sprei(produk, pilihan) && !validAngka(txtTinggi, 1, MAX_TINGGI))) {
                    throw new IllegalArgumentException("Ukuran custom harus diisi dengan angka minimal 1.");
                }
                item.setUkuran(Bantu.angka(txtPanjang, "Panjang", 1), Bantu.angka(txtLebar, "Lebar", 1),
                        tinggiCustom(produk));
            }

            // Simpan snapshot ukuran sarung bantal & guling dari produk ke item
            item.setUkuranSarung(produk.getPanjangSarungBantal(), produk.getLebarSarungBantal(),
                    produk.getPanjangSarungGuling(), produk.getLebarSarungGuling());
            item.setJumlahSetTambahan(Bantu.angkaOpsional(txtSarban, "Set tambahan"));
            item.setCatatan(Bantu.opsional(txtCatatan.getText()));
            return item;
        }

        void kosongkan() {
            cmbProduk.setSelectedIndex(-1);
            cmbUkuran.setSelectedIndex(-1);
            txtJumlah.setText("1");
            txtSarban.setText("0");
            txtSargul.setText("");
            txtCatatan.setText("");
            lblFoto.setIcon(null);
            lblFoto.setText("");
            aturUkuran();
        }

        // Muat foto produk dari Supabase di background thread supaya UI tidak freeze
        private void tampilkanFoto(Produk produk) {
            // Cancel worker sebelumnya supaya foto lama tidak muncul setelah produk diganti
            if (workerFoto != null) {
                workerFoto.cancel(true);
            }
            lblFoto.setIcon(null);
            lblFoto.setText("");
            if (produk == null || produk.getFoto() == null || produk.getFoto().isEmpty()) {
                return; // belum pilih produk atau tidak ada foto → biarkan kosong
            }
            String urlString = ac.id.polinema.backend.FotoStorage.urlPublik(produk.getFoto());
            if (urlString == null) {
                return;
            }
            lblFoto.setText("Memuat...");
            javax.swing.SwingWorker<javax.swing.ImageIcon, Void> worker =
                    new javax.swing.SwingWorker<javax.swing.ImageIcon, Void>() {
                @Override
                protected javax.swing.ImageIcon doInBackground() throws Exception {
                    java.net.URL url = new java.net.URL(urlString);
                    java.awt.image.BufferedImage gambar = javax.imageio.ImageIO.read(url);
                    if (gambar == null || isCancelled()) return null;
                    // Skala agar muat di area thumbnail
                    int tw = FOTO_DISPLAY.width - 4;
                    int th = FOTO_DISPLAY.height - 4;
                    double rasio = Math.min((double) tw / gambar.getWidth(),
                            (double) th / gambar.getHeight());
                    int w = (int) (gambar.getWidth() * rasio);
                    int h = (int) (gambar.getHeight() * rasio);
                    java.awt.image.BufferedImage kecil = new java.awt.image.BufferedImage(w, h,
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    kecil.createGraphics().drawImage(gambar.getScaledInstance(w, h,
                            java.awt.Image.SCALE_SMOOTH), 0, 0, null);
                    return new javax.swing.ImageIcon(kecil);
                }

                @Override
                protected void done() {
                    if (isCancelled()) return; // produk sudah diganti, abaikan hasil ini
                    try {
                        javax.swing.ImageIcon icon = get();
                        if (icon != null) {
                            lblFoto.setIcon(icon);
                            lblFoto.setText(null);
                        } else {
                            lblFoto.setText("");
                        }
                    } catch (Exception ex) {
                        lblFoto.setText("");
                    }
                }
            };
            workerFoto = worker;
            worker.execute();
        }

        /** Aktifkan tampilan validasi real-time tanpa melempar exception. */
        void aktifkanValidasi() {
            validasiAktif = true;
            perbaruiValidasi();
        }

        private Produk produkTerpilih() {
            int index = cmbProduk.getSelectedIndex();
            return index == -1 ? null : daftarProduk.get(index);
        }

        /**
         * Validasi real-time: dipanggil setiap kali isian berubah.
         * Pesan error muncul langsung di bawah field (JLabel merah kecil).
         *
         * RINGKASAN ATURAN VALIDASI:
         * ┌─────────────────┬─────────────────────────────────────────┐
         * │ Field           │ Aturan                                  │
         * ├─────────────────┼─────────────────────────────────────────┤
         * │ Produk          │ Wajib dipilih dari ComboBox             │
         * │ Ukuran          │ Wajib dipilih dari ComboBox             │
         * │ Jumlah          │ Angka bulat, minimal 1 (wajib)          │
         * │ Set tambahan    │ Angka bulat, minimal 0 (opsional)       │
         * │ Panjang (custom)│ Angka bulat, minimal 1 cm (wajib)      │
         * │ Lebar (custom)  │ Angka bulat, minimal 1 cm (wajib)      │
         * │ Tinggi (custom) │ Angka bulat, minimal 1 cm (wajib sprei)│
         * └─────────────────┴─────────────────────────────────────────┘
         * Kolom panjang/lebar/tinggi HANYA divalidasi jika pilihan = CUSTOM.
         */
        private void perbaruiValidasi() {
            PilihanUkuran pilihan = (PilihanUkuran) cmbUkuran.getSelectedItem();
            boolean custom = pilihan != null && pilihan.getTipe() == Pesanan.TipeUkuran.CUSTOM;

            // Validasi pilihan dropdown: wajib ada item yang dipilih
            errProduk.setText(validasiAktif && produkTerpilih() == null ? "Pilih produk." : " ");
            errUkuran.setText(validasiAktif && pilihan == null ? "Pilih ukuran." : " ");
            boolean catatanTerlaluPanjang = txtCatatan.getText().length() > MAX_CATATAN_ITEM;
            errCatatan.setText(catatanTerlaluPanjang
                    ? "Catatan pesanan maksimal " + MAX_CATATAN_ITEM + " karakter." : " ");

            // Validasi jumlah: angka bulat >= 1 (wajib)
            setValidasiAngka(errJumlah, txtJumlah, 1, "Jumlah minimal 1", true);
            // MAX_JUMLAH, MAX_JUMLAH
            // Validasi set tambahan sarung: angka >= 0 (opsional, boleh kosong)
            setValidasiAngka(errSarban, txtSarban, 0, "Isi angka 0 atau lebih.", false);

            if (custom) {
                // Ukuran CUSTOM → field panjang & lebar wajib diisi
                setValidasiAngka(errPanjang, txtPanjang, 1, MAX_PANJANG, "Panjang 1–" + MAX_PANJANG + " cm.", true);
                setValidasiAngka(errLebar,   txtLebar,   1, MAX_LEBAR,   "Lebar 1–"   + MAX_LEBAR   + " cm.", true);
                if (Bantu.sprei(produkTerpilih(), pilihan)) {
                    // Tinggi karet hanya wajib untuk produk yang mengandung SPREI
                    setValidasiAngka(errTinggi, txtTinggi, 1, MAX_TINGGI, "Tinggi 1–" + MAX_TINGGI + " cm.", true);
                } else {
                    errTinggi.setText(" "); // bed cover tidak perlu tinggi karet
                }
            } else {
                // Ukuran STANDAR → field custom tidak perlu divalidasi
                errPanjang.setText(" ");
                errLebar.setText(" ");
                errTinggi.setText(" ");
            }
        }

        private void setValidasiAngka(JLabel error, JTextField input, int minimal, String message, boolean wajib) {
            setValidasiAngka(error, input, minimal, Integer.MAX_VALUE, message, wajib);
        }

        private void setValidasiAngka(JLabel error, JTextField input, int minimal, int maksimal, String message, boolean wajib) {
            String value = input.getText().trim();
            if (value.isEmpty()) {
                error.setText(validasiAktif && wajib ? message : " ");
                return;
            }
            error.setText(validAngka(input, minimal, maksimal) ? " " : message);
        }

        private boolean validAngka(JTextField input, int minimal) {
            return validAngka(input, minimal, Integer.MAX_VALUE);
        }

        private boolean validAngka(JTextField input, int minimal, int maksimal) {
            try {
                int n = Integer.parseInt(input.getText().trim());
                return n >= minimal && n <= maksimal;
            } catch (NumberFormatException exception) {
                return false;
            }
        }

        // Set tambahan: valid jika kosong (dianggap 0) atau angka >= 0
        private boolean validTambahan(JTextField input) {
            return input.getText().trim().isEmpty() || validAngka(input, 0);
        }

        String namaProdukTerpilih() {
            Produk produk = produkTerpilih();
            return produk == null ? "" : produk.getNamaProduk();
        }

        // Harga variasi yang dipilih (SPREI/BED_COVER/PAKET) — untuk kolom "Harga variasi"
        BigDecimal hargaProdukTerpilih() {
            Produk produk = produkTerpilih();
            PilihanUkuran pilihan = (PilihanUkuran) cmbUkuran.getSelectedItem();
            if (pilihan != null && pilihan.getVariasi() != null) {
                return pilihan.getVariasi().getHarga();
            }
            return produk == null ? BigDecimal.ZERO : produk.getHargaDasar();
        }

        // Harga set sarung bantal & guling dari produk (kolom harga_set_sarung di database)
        BigDecimal hargaSetSarungTerpilih() {
            Produk produk = produkTerpilih();
            return produk == null ? null : produk.getHargaDasar();
        }

        private Integer tinggiCustom(Produk produk) {
            PilihanUkuran pilihan = (PilihanUkuran) cmbUkuran.getSelectedItem();
            if (!Bantu.sprei(produk, pilihan)) {
                return null;   // tinggi karet hanya untuk sprei
            }
            return Bantu.angka(txtTinggi, "Tinggi karet", 1);
        }

        /** Bagian 3: daftar item yang akan disimpan bersama dalam satu pesanan. */
        private static final class Keranjang {
            private static final Rectangle JUDUL = new Rectangle(20, 479, 300, 25);
            private static final Rectangle PILIH_SEMUA = new Rectangle(590, 479, 160, 25);
            private static final Rectangle TABEL = new Rectangle(20, 509, 730, 100);

            private final List<Pesanan.Item> items = new ArrayList<>();
            private final List<BigDecimal> hargaVariasiList = new ArrayList<>();
            private final DefaultTableModel model = new DefaultTableModel(
                    new Object[] {"Produk", "Harga variasi", "Ukuran", "Jumlah", "Set tambahan",
                        "Harga set sarung", "Total harga", "Catatan", "Alamat", "Catatan alamat",
                        "Ekspedisi"}, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };
            private final JTable tabel = new JTable(model);
            private final JLabel judul = Bantu.judul("3. Keranjang (0 item)");
            private final JCheckBox pilihSemua = new JCheckBox("Pilih semua");

            Keranjang(Container layar) {
                Bantu.pasang(layar, judul, JUDUL);
                Bantu.pasang(layar, pilihSemua, PILIH_SEMUA);
                JScrollPane scrollTabel = new JScrollPane(tabel);
                scrollTabel.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
                Bantu.pasang(layar, scrollTabel, TABEL);
                tabel.setFillsViewportHeight(true);
                tabel.setRowHeight(20);
                tabel.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
                tabel.setSelectionMode(javax.swing.ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
                pilihSemua.addActionListener(event -> {
                    if (pilihSemua.isSelected()) {
                        tabel.selectAll();
                    } else {
                        tabel.clearSelection();
                    }
                });
                tabel.getSelectionModel().addListSelectionListener(event -> {
                    if (!event.getValueIsAdjusting()) {
                        boolean semuaTerpilih = model.getRowCount() > 0
                                && tabel.getSelectedRowCount() == model.getRowCount();
                        pilihSemua.setSelected(semuaTerpilih);
                    }
                });
                // Produk | Harga variasi | Ukuran | Jumlah | Set tambahan | Harga set sarung | Total harga | Catatan | Alamat | Catatan alamat | Ekspedisi
                int[] lebarKolom = {120, 110, 160, 50, 90, 130, 160, 130, 200, 150, 120};
                for (int kolom = 0; kolom < lebarKolom.length; kolom++) {
                    tabel.getColumnModel().getColumn(kolom).setPreferredWidth(lebarKolom[kolom]);
                }
            }

            /**
             * Menambah satu baris ke tabel keranjang.
             * @param hargaVariasi  harga variasi produk (SPREI/BED_COVER/PAKET) dari database
             * @param hargaSetSarung harga_set_sarung dari tabel produk (sarung bantal + guling)
             */
            void tambah(String namaProduk, BigDecimal hargaVariasi, BigDecimal hargaSetSarung,
                    String alamat, String catatanAlamat, String ekspedisi, Pesanan.Item item) {
                items.add(item);
                hargaVariasiList.add(hargaVariasi);
                String ukuran = item.getPanjang() + " x " + item.getLebar();
                if (item.getTinggi() != null) {
                    ukuran += " x " + item.getTinggi();
                }
                ukuran += " cm (" + item.getTipe() + ")";
                boolean custom = item.getTipe() == Pesanan.TipeUkuran.CUSTOM;
                NumberFormat fmt = NumberFormat.getCurrencyInstance(Bantu.LOCALE_ID);

                // Harga variasi: custom → tunggu admin; standar → tampilkan angka
                String harga = custom ? "Ditentukan admin" : fmt.format(hargaVariasi);

                // Harga set sarung: tampilkan dari produk jika ada, jika null → tidak ada sarung
                String hargaSarung = hargaSetSarung != null ? fmt.format(hargaSetSarung) : "-";

                // Total harga selalu "Belum ditetapkan admin" karena admin yang menentukan final
                String totalHarga = "Belum ditetapkan admin";

                model.addRow(new Object[] {namaProduk, harga, ukuran, item.getJumlah(),
                    item.getJumlahSetTambahan(), hargaSarung, totalHarga, item.getCatatan(),
                    alamat, catatanAlamat != null ? catatanAlamat : "", ekspedisi});
                perbaruiJudul();
            }

            List<Pesanan.Item> getItemTerpilih() {
                List<Pesanan.Item> terpilih = new ArrayList<>();
                for (int baris : getBarisTerpilih()) {
                    terpilih.add(items.get(baris));
                }
                return terpilih;
            }

            List<Integer> getBarisTerpilih() {
                List<Integer> barisTerpilih = new ArrayList<>();
                for (int baris : tabel.getSelectedRows()) {
                    barisTerpilih.add(tabel.convertRowIndexToModel(baris));
                }
                return barisTerpilih;
            }

            void hapusPilihan(java.awt.Component induk) {
                List<Integer> barisTerpilih = getBarisTerpilih();
                if (barisTerpilih.isEmpty()) {
                    JOptionPane.showMessageDialog(induk, "Pilih item yang ingin dihapus dari keranjang.");
                    return;
                }
                hapusBaris(barisTerpilih);
            }

            void hapusBaris(List<Integer> baris) {
                baris.sort(java.util.Collections.reverseOrder());
                for (int index : baris) {
                    items.remove(index);
                    hargaVariasiList.remove(index);
                    model.removeRow(index);
                }
                perbaruiJudul();
            }

            String ringkasanTerpilih() {
                List<Integer> baris = getBarisTerpilih();
                NumberFormat fmt = NumberFormat.getCurrencyInstance(Bantu.LOCALE_ID);
                StringBuilder sb = new StringBuilder();
                BigDecimal total = BigDecimal.ZERO;
                boolean adaCustom = false;
                for (int i : baris) {
                    BigDecimal harga = hargaVariasiList.get(i);
                    boolean custom = harga == null || items.get(i).getTipe() == Pesanan.TipeUkuran.CUSTOM;
                    if (custom) {
                        adaCustom = true;
                    } else {
                        int jumlah = (int) model.getValueAt(i, 3);
                        total = total.add(harga.multiply(BigDecimal.valueOf(jumlah)));
                    }
                }
                if (total.compareTo(BigDecimal.ZERO) > 0) {
                    sb.append("Estimasi total: ").append(fmt.format(total)).append("\n");
                }
                if (adaCustom) {
                    sb.append("* Harga custom ditentukan admin setelah verifikasi.\n");
                }
                sb.append("\nLanjutkan checkout?");
                return sb.toString();
            }

            private void perbaruiJudul() {
                judul.setText("3. Keranjang (" + items.size() + " item)");
            }
        }

        // Mengatur tampilan field ukuran sesuai pilihan STANDAR atau CUSTOM
        private void aturUkuran() {
            Produk produk = produkTerpilih();
            PilihanUkuran pilihan = (PilihanUkuran) cmbUkuran.getSelectedItem();
            boolean custom = pilihan != null && pilihan.getTipe() == Pesanan.TipeUkuran.CUSTOM;

            // STANDAR: field read-only (diisi otomatis dari variasi produk)
            // CUSTOM:  field bisa diedit (pelanggan ketik sendiri)
            txtPanjang.setEditable(custom);
            txtLebar.setEditable(custom);
            // Tinggi karet hanya relevan untuk sprei (STANDAR/CUSTOM sama-sama dicek)
            txtTinggi.setEditable(custom && Bantu.sprei(produk, pilihan));

            txtHarga.setText(Bantu.infoHarga(produk, pilihan)); // tampilkan harga variasi
            txtSargul.setText(infoUkuranSarung(produk));        // info sarung bantal & guling

            if (!custom) {
                isiUkuranStandar(pilihan); // isi panjang/lebar/tinggi dari data variasi
            } else {
                // Custom: kosongkan supaya pelanggan mengisi dari nol
                txtPanjang.setText("");
                txtLebar.setText("");
                txtTinggi.setText("");
            }
        }

        private void isiPilihanUkuran(Produk produk) {
            cmbUkuran.removeAllItems();
            if (produk != null) {
                // Tambahkan pilihan ukuran standar dari variasi produk (dari database)
                for (Produk.Variasi variasi : produk.getVariasi()) {
                    cmbUkuran.addItem(new PilihanUkuran(variasi));
                }
                // Selalu tampilkan kedua opsi custom agar pelanggan bisa pesan ukuran bebas
                cmbUkuran.addItem(PilihanUkuran.customSprei());     // Custom Sprei (butuh tinggi karet)
                cmbUkuran.addItem(PilihanUkuran.customBedCover());  // Custom Bed Cover (tanpa tinggi karet)
                cmbUkuran.setSelectedIndex(0);
            }
        }

        private void isiUkuranStandar(PilihanUkuran pilihan) {
            if (pilihan == null || pilihan.getVariasi() == null) {
                txtPanjang.setText("");
                txtLebar.setText("");
                txtTinggi.setText(Bantu.teks(produkTerpilih() == null ? null
                        : produkTerpilih().getTinggiKaret()));
                return;
            }
            txtPanjang.setText(String.valueOf(pilihan.getVariasi().getPanjangKasur()));
            txtLebar.setText(String.valueOf(pilihan.getVariasi().getLebarKasur()));
            txtTinggi.setText(Bantu.sprei(produkTerpilih(), pilihan)
                    ? Bantu.teks(produkTerpilih().getTinggiKaret()) : "");
        }

        private String infoUkuranSarung(Produk produk) {
            if (produk == null) {
                return "";
            }
            List<String> ukuran = new ArrayList<>();
            if (produk.getPanjangSarungBantal() != null && produk.getLebarSarungBantal() != null) {
                ukuran.add("Bantal " + produk.getPanjangSarungBantal() + " x "
                        + produk.getLebarSarungBantal());
            }
            if (produk.getPanjangSarungGuling() != null && produk.getLebarSarungGuling() != null) {
                ukuran.add("Guling " + produk.getPanjangSarungGuling() + " x "
                        + produk.getLebarSarungGuling());
            }
            return String.join(", ", ukuran);
        }

        private static final class PilihanUkuran {
            private final Pesanan.TipeUkuran tipe;
            private final Produk.Variasi variasi;
            private final String labelCustom; // null jika bukan pilihan custom

            private PilihanUkuran(Pesanan.TipeUkuran tipe, Produk.Variasi variasi, String labelCustom) {
                this.tipe = tipe;
                this.variasi = variasi;
                this.labelCustom = labelCustom;
            }

            PilihanUkuran(Produk.Variasi variasi) {
                this(Pesanan.TipeUkuran.STANDAR, variasi, null);
            }

            // Custom Sprei: tinggi karet wajib diisi
            static PilihanUkuran customSprei() {
                return new PilihanUkuran(Pesanan.TipeUkuran.CUSTOM, null, "Custom Sprei");
            }

            // Custom Bed Cover: tanpa tinggi karet
            static PilihanUkuran customBedCover() {
                return new PilihanUkuran(Pesanan.TipeUkuran.CUSTOM, null, "Custom Bed Cover");
            }

            Pesanan.TipeUkuran getTipe() {
                return tipe;
            }

            Produk.Variasi getVariasi() {
                return variasi;
            }

            /** True jika ini pilihan Custom Bed Cover (tanpa tinggi karet). */
            boolean adalahCustomBedCover() {
                return "Custom Bed Cover".equals(labelCustom);
            }

            @Override
            public String toString() {
                if (labelCustom != null) {
                    return labelCustom; // "Custom Sprei" atau "Custom Bed Cover"
                }
                if (variasi == null) {
                    return "Custom";
                }
                String label = variasi.getJenis().replace('_', ' ') + " - "
                        + variasi.getPanjangKasur() + " x " + variasi.getLebarKasur() + " cm";
                if (variasi.getPanjangBedcover() != null) {
                    label += " (bed cover " + variasi.getPanjangBedcover() + " x "
                            + variasi.getLebarBedcover() + " cm)";
                }
                if (variasi.getIsiSarung() != null) {
                    label += " + " + variasi.getIsiSarung() + " sarung";
                } else if ("SARUNG_BANTAL_GULING".equals(variasi.getJenis())) {
                    label = "Set sarung bantal & guling";
                }
                return label;
            }
        }
    }

    /** Bagian 2: pemesan (user yang login), alamat, catatan alamat, dan metode pengiriman. */
    private static final class IsianPengiriman {
        private static final Rectangle JUDUL = new Rectangle(20, 272, 300, 25);
        private static final Rectangle LBL_PEMESAN = new Rectangle(20, 307, 120, 25);
        private static final Rectangle TXT_PEMESAN = new Rectangle(140, 307, 250, 25);
        private static final Rectangle LBL_ALAMAT = new Rectangle(20, 342, 120, 25);
        private static final Rectangle TXT_ALAMAT = new Rectangle(140, 342, 610, 55);
        private static final Rectangle LBL_CATATAN = new Rectangle(20, 412, 120, 25);
        private static final Rectangle TXT_CATATAN = new Rectangle(140, 412, 610, 25);
        private static final Rectangle LBL_METODE = new Rectangle(20, 447, 120, 25);
        private static final Rectangle CMB_METODE = new Rectangle(140, 447, 200, 25);
        private static final Rectangle ERR_ALAMAT = new Rectangle(140, 397, 610, 10);
        private static final Rectangle ERR_CATATAN = new Rectangle(140, 437, 610, 10);
        private static final Rectangle BTN_TAMBAH_KERANJANG = new Rectangle(570, 447, 170, 28);

        // Batas karakter untuk field teks bebas
        private static final int MAX_ALAMAT = 500;    // alamat pengiriman: maks 500 karakter
        private static final int MAX_CATATAN = 200;   // catatan alamat: maks 200 karakter
      
        private final JTextArea txtAlamat = new JTextArea();
        private final JTextField txtCatatanAlamat = new JTextField();
        private final JComboBox<Pesanan.Metode> cmbMetode = new JComboBox<>(Pesanan.Metode.values());
        private final JLabel errAlamat = Bantu.labelError();
        private final JLabel errCatatanAlamat = Bantu.labelError();
        private boolean validasiAlamatAktif;

        IsianPengiriman(Container layar, String namaUser, Runnable aksiTambahKeranjang) {
            JTextField txtPemesan = new JTextField(namaUser);
            txtPemesan.setEditable(false);   // pemesan otomatis user yang sedang login
            txtAlamat.setLineWrap(true);
            Bantu.pasang(layar, Bantu.judul("2. Data Pengiriman"), JUDUL);
            Bantu.pasang(layar, new JLabel("Pemesan"), LBL_PEMESAN);
            Bantu.pasang(layar, txtPemesan, TXT_PEMESAN);
            Bantu.pasang(layar, new JLabel("Alamat lengkap *"), LBL_ALAMAT);
            Bantu.pasang(layar, new JScrollPane(txtAlamat), TXT_ALAMAT);
            Bantu.pasang(layar, errAlamat, ERR_ALAMAT);
            Bantu.pasang(layar, new JLabel("Catatan alamat"), LBL_CATATAN);
            Bantu.pasang(layar, txtCatatanAlamat, TXT_CATATAN);
            Bantu.pasang(layar, errCatatanAlamat, ERR_CATATAN);
            Bantu.pasang(layar, new JLabel("Pengiriman *"), LBL_METODE);
            Bantu.pasang(layar, cmbMetode, CMB_METODE);
            Bantu.tombol(layar, "Tambah ke Keranjang", BTN_TAMBAH_KERANJANG)
                    .addActionListener(event -> aksiTambahKeranjang.run());
            txtAlamat.getDocument().addDocumentListener(Bantu.documentListener(() -> {
                validasiAlamatAktif = true;
                perbaruiValidasiAlamat();
            }));
            txtCatatanAlamat.getDocument().addDocumentListener(
                    Bantu.documentListener(this::perbaruiValidasiAlamat));
        }

        /**
         * Membaca data pengiriman menjadi objek Pesanan.
         *
         * VALIDASI FIELD TEKS BEBAS:
         *   alamat_pengiriman → wajib, maks 500 karakter
         *   catatan_alamat    → opsional, maks 200 karakter
         *   metode_pengiriman → wajib pilih dari ComboBox (default: item pertama)
         */
        Pesanan baca(long idPemesan) {
            String alamat = Bantu.opsional(txtAlamat.getText()); // null jika kosong/spasi
            validasiAlamatAktif = true;
            perbaruiValidasiAlamat();
            if (alamat == null) {
                throw new IllegalArgumentException("Alamat lengkap wajib diisi.");
            }
            if (txtAlamat.getText().length() > MAX_ALAMAT) {
                throw new IllegalArgumentException("Alamat maksimal " + MAX_ALAMAT + " karakter.");
            }
            if (txtCatatanAlamat.getText().length() > MAX_CATATAN) {
                throw new IllegalArgumentException("Catatan alamat maksimal " + MAX_CATATAN + " karakter.");
            }
            // Buat objek Pesanan dan isi data pengiriman
            Pesanan pesanan = new Pesanan();
            pesanan.setIdUser(idPemesan);
            pesanan.setAlamat(alamat);
            pesanan.setCatatanAlamat(Bantu.opsional(txtCatatanAlamat.getText()));
            pesanan.setMetode((Pesanan.Metode) cmbMetode.getSelectedItem());
            return pesanan;
        }

        /** Aktifkan validasi alamat dan tampilkan pesan error inline jika kosong. */
        void tandaiAlamatWajib() {
            validasiAlamatAktif = true;
            perbaruiValidasiAlamat();
        }

        /** Mengembalikan alamat yang sudah diisi, atau null jika masih kosong. */
        String getAlamat() {
            return Bantu.opsional(txtAlamat.getText());
        }

        /** Mengembalikan catatan alamat, atau null jika kosong. */
        String getCatatanAlamat() {
            return Bantu.opsional(txtCatatanAlamat.getText());
        }

        /** Mengembalikan label ekspedisi yang dipilih. */
        String getEkspedisi() {
            Pesanan.Metode metode = (Pesanan.Metode) cmbMetode.getSelectedItem();
            return metode == null ? "" : metode.toString();
        }

        private void perbaruiValidasiAlamat() {
            String isi = txtAlamat.getText();
            boolean kosong = Bantu.opsional(isi) == null;
            boolean terlalupanjang = isi.length() > MAX_ALAMAT;
            if (terlalupanjang) {
                errAlamat.setText("Alamat maksimal " + MAX_ALAMAT + " karakter.");
            } else if (kosong && validasiAlamatAktif) {
                errAlamat.setText("Alamat lengkap wajib diisi.");
            } else {
                errAlamat.setText(" ");
            }
            boolean catatanTerlaluPanjang = txtCatatanAlamat.getText().length() > MAX_CATATAN;
            errCatatanAlamat.setText(catatanTerlaluPanjang
                    ? "Catatan alamat maksimal " + MAX_CATATAN + " karakter." : " ");
        }
    }

    /** Fungsi bantu untuk layout dan membaca isian. */
    private static final class Bantu {
        private static final float UKURAN_JUDUL = 14f;
        private static final Locale LOCALE_ID = Locale.forLanguageTag("id-ID");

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

        static JLabel labelError() {
            JLabel label = new JLabel(" ");
            label.setFont(label.getFont().deriveFont(8f));
            label.setForeground(new Color(190, 35, 45));
            return label;
        }

        static DocumentListener documentListener(Runnable update) {
            return new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent event) {
                    update.run();
                }

                @Override
                public void removeUpdate(DocumentEvent event) {
                    update.run();
                }

                @Override
                public void changedUpdate(DocumentEvent event) {
                    update.run();
                }
            };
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

        /** Membatasi isi dokumen agar hanya menerima digit, termasuk saat paste. */
        static void angkaSaja(JTextField input) {
            ((AbstractDocument) input.getDocument()).setDocumentFilter(new DocumentFilter() {
                @Override
                public void insertString(FilterBypass bypass, int offset, String text, AttributeSet attributes)
                        throws BadLocationException {
                    replace(bypass, offset, 0, text, attributes);
                }

                @Override
                public void replace(FilterBypass bypass, int offset, int length, String text,
                        AttributeSet attributes) throws BadLocationException {
                    String tambah = text == null ? "" : text;
                    String isiSekarang = bypass.getDocument().getText(0, bypass.getDocument().getLength());
                    StringBuilder isiBaru = new StringBuilder(isiSekarang);
                    isiBaru.replace(offset, offset + length, tambah);
                    if (hanyaDigit(isiBaru)) {
                        super.replace(bypass, offset, length, tambah, attributes);
                    }
                }

                private boolean hanyaDigit(CharSequence text) {
                    for (int i = 0; i < text.length(); i++) {
                        if (text.charAt(i) < '0' || text.charAt(i) > '9') {
                            return false;
                        }
                    }
                    return true;
                }
            });
        }

        static void angkaSajaMaks(JTextField input, int maks) {
            ((AbstractDocument) input.getDocument()).setDocumentFilter(new DocumentFilter() {
                @Override
                public void insertString(FilterBypass bypass, int offset, String text, AttributeSet attributes)
                        throws BadLocationException {
                    replace(bypass, offset, 0, text, attributes);
                }
                @Override
                public void replace(FilterBypass bypass, int offset, int length, String text,
                        AttributeSet attributes) throws BadLocationException {
                    String tambah = text == null ? "" : text;
                    String isiSekarang = bypass.getDocument().getText(0, bypass.getDocument().getLength());
                    StringBuilder isiBaru = new StringBuilder(isiSekarang);
                    isiBaru.replace(offset, offset + length, tambah);
                    if (hanyaDigit(isiBaru) && nilaiTidakMelebihi(isiBaru.toString(), maks)) {
                        super.replace(bypass, offset, length, tambah, attributes);
                    }
                }
                private boolean hanyaDigit(CharSequence s) {
                    for (int i = 0; i < s.length(); i++) {
                        if (s.charAt(i) < '0' || s.charAt(i) > '9') return false;
                    }
                    return true;
                }
                private boolean nilaiTidakMelebihi(String s, int maks) {
                    if (s.isEmpty()) return true;
                    try { return Integer.parseInt(s) <= maks; }
                    catch (NumberFormatException e) { return false; }
                }
            });
        }

        /** Seperti angka(), tetapi isian kosong dianggap 0. */
        static int angkaOpsional(JTextField input, String kolom) {
            return input.getText().trim().isEmpty() ? 0 : angka(input, kolom, 0);
        }

        static String opsional(String nilai) {
            String bersih = nilai.trim();
            return bersih.isEmpty() ? null : bersih;
        }

        static Integer bulatAtauNull(BigDecimal nilai) {
            return nilai == null ? null : nilai.intValue();
        }

        static String teks(BigDecimal nilai) {
            return nilai == null ? "" : String.valueOf(nilai.intValue());
        }

        /**
         * True jika pilihan mencakup sprei, sehingga field tinggi karet harus ditampilkan.
         * - Variasi STANDAR: cek jenis_variasi (SPREI atau PAKET)
         * - Pilihan CUSTOM: cek label (Custom Sprei = butuh tinggi, Custom Bed Cover = tidak)
         */
        static boolean sprei(Produk produk, IsianProduk.PilihanUkuran pilihan) {
            if (pilihan != null && pilihan.getVariasi() != null) {
                // Standar: cek jenis variasi dari database
                String jenis = pilihan.getVariasi().getJenis();
                return "SPREI".equals(jenis) || "PAKET".equals(jenis);
            }
            if (pilihan != null && pilihan.getTipe() == Pesanan.TipeUkuran.CUSTOM) {
                // Custom: "Custom Sprei" butuh tinggi karet, "Custom Bed Cover" tidak
                if (pilihan.adalahCustomBedCover()) {
                    return false;
                }
                // Custom Sprei atau custom umum → butuh tinggi karet
                return true;
            }
            return produk != null && ("SPREI".equals(produk.getKategori())
                    || "SPREI_BED_COVER".equals(produk.getKategori()));
        }

        /** Teks harga: standar menampilkan harga dasar, custom menampilkan keterangan admin. */
        static String infoHarga(Produk produk, IsianProduk.PilihanUkuran pilihan) {
            if (produk == null) return "";
            if (pilihan == null || pilihan.getTipe() == Pesanan.TipeUkuran.CUSTOM) {
                return "Ditentukan oleh admin";
            }
            return NumberFormat.getCurrencyInstance(LOCALE_ID)
                    .format(pilihan.getVariasi().getHarga());
        }
    }
}