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
 */
public final class FormPemesanan extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(FormPemesanan.class.getName());
    private static final int LEBAR_FRAME = 780;
    private static final int TINGGI_FRAME = 700;

    // Posisi komponen: x, y, lebar, tinggi
    private static final Rectangle GARIS_1 = new Rectangle(20, 250, 730, 2);
    private static final Rectangle GARIS_2 = new Rectangle(20, 459, 730, 2);
    private static final Rectangle LBL_INFO = new Rectangle(20, 638, 730, 25);
    private static final Rectangle ERR_KERANJANG = new Rectangle(20, 590, 320, 10);
    private static final Rectangle BTN_KEMBALI = new Rectangle(355, 600, 150, 30);
    private static final Rectangle BTN_HAPUS = new Rectangle(520, 600, 120, 30);
    private static final Rectangle BTN_BUAT = new Rectangle(650, 600, 100, 30);

    private final long idUser;
    private final transient Pesanan.Crud crud = new Pesanan.Crud();
    private final IsianProduk isianProduk;
    private final IsianPengiriman isianPengiriman;
    private final IsianProduk.Keranjang keranjang;
    private final Runnable kembaliKeDashboard;
    private final JLabel errKeranjang = Bantu.labelError();

    private FormPemesanan(long idUser, String namaUser, int idProduk, Runnable kembaliKeDashboard) {
        super("Form Pemesanan - SIPREI");
        this.idUser = idUser;
        this.kembaliKeDashboard = kembaliKeDashboard;
        setUndecorated(true);
        setSize(LEBAR_FRAME, TINGGI_FRAME);
        setLayout(null);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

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

    private void buatPesanan() {
        try {
            List<Pesanan.Item> itemTerpilih = keranjang.getItemTerpilih();
            if (itemTerpilih.isEmpty()) {
                errKeranjang.setText("Pilih minimal satu item di keranjang.");
                throw new IllegalArgumentException("Pilih minimal satu baris item di keranjang sebelum checkout.");
            }
            errKeranjang.setText(" ");
            List<Integer> barisTerpilih = keranjang.getBarisTerpilih();
            Pesanan pesanan = isianPengiriman.baca(idUser);
            for (Pesanan.Item item : itemTerpilih) {
                pesanan.addItem(item);
            }
            String invoice = crud.simpan(pesanan);
            JOptionPane.showMessageDialog(this, "Pesanan " + invoice + " berhasil dibuat.\n"
                    + "Status: menunggu verifikasi admin.\n"
                    + "Total tagihan akan muncul di Pesanan Saya setelah diverifikasi.");
            keranjang.hapusBaris(barisTerpilih);
        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage());
        } catch (SQLException exception) {
            gagal(exception);
        }
    }

    private void tambahKeKeranjang() {
        try {
            Pesanan.Item item = isianProduk.baca();
            keranjang.tambah(isianProduk.namaProdukTerpilih(), isianProduk.hargaProdukTerpilih(), item);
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
        private static final Rectangle ERR_PRODUK = new Rectangle(140, 75, 330, 10);
        private static final Rectangle ERR_UKURAN = new Rectangle(140, 145, 180, 10);
        private static final Rectangle ERR_PANJANG = new Rectangle(140, 180, 80, 10);
        private static final Rectangle ERR_LEBAR = new Rectangle(320, 180, 80, 10);
        private static final Rectangle ERR_TINGGI = new Rectangle(520, 180, 120, 10);
        private static final Rectangle ERR_JUMLAH = new Rectangle(140, 215, 90, 10);
        private static final Rectangle ERR_SARBAN = new Rectangle(330, 215, 80, 10);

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
        private final JLabel errProduk = Bantu.labelError();
        private final JLabel errUkuran = Bantu.labelError();
        private final JLabel errPanjang = Bantu.labelError();
        private final JLabel errLebar = Bantu.labelError();
        private final JLabel errTinggi = Bantu.labelError();
        private final JLabel errJumlah = Bantu.labelError();
        private final JLabel errSarban = Bantu.labelError();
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
            Bantu.pasang(layar, errProduk, ERR_PRODUK);
            Bantu.pasang(layar, errUkuran, ERR_UKURAN);
            Bantu.pasang(layar, errPanjang, ERR_PANJANG);
            Bantu.pasang(layar, errLebar, ERR_LEBAR);
            Bantu.pasang(layar, errTinggi, ERR_TINGGI);
            Bantu.pasang(layar, errJumlah, ERR_JUMLAH);
            Bantu.pasang(layar, errSarban, ERR_SARBAN);
            txtSargul.setEditable(false);
            Bantu.angkaSaja(txtPanjang);
            Bantu.angkaSaja(txtLebar);
            Bantu.angkaSaja(txtTinggi);
            Bantu.angkaSaja(txtJumlah);
            Bantu.angkaSaja(txtSarban);

            // Standar: ukuran diambil dari variasi produk. Custom: ukuran diketik pelanggan.
            cmbProduk.addActionListener(event -> {
                isiPilihanUkuran(produkTerpilih());
                aturUkuran();
                perbaruiValidasi();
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

        /** Membaca isian menjadi item pesanan; melempar IllegalArgumentException jika tidak valid. */
        Pesanan.Item baca() {
            validasiAktif = true;
            perbaruiValidasi();
            Produk produk = produkTerpilih();
            if (produk == null) {
                throw new IllegalArgumentException("Pilih produk yang dipesan.");
            }
            PilihanUkuran pilihan = (PilihanUkuran) cmbUkuran.getSelectedItem();
            if (pilihan == null) {
                throw new IllegalArgumentException("Pilih ukuran.");
            }
            Pesanan.TipeUkuran tipe = pilihan.getTipe();
            if (!validAngka(txtJumlah, 1) || !validTambahan(txtSarban)) {
                throw new IllegalArgumentException("Periksa kembali jumlah dan set tambahan.");
            }
            int jumlah = Bantu.angka(txtJumlah, "Jumlah", 1);
            Pesanan.Item item = new Pesanan.Item(produk.getIdProduk(), tipe, jumlah);
            if (tipe == Pesanan.TipeUkuran.STANDAR) {
                Produk.Variasi variasi = pilihan.getVariasi();
                item.setUkuran(variasi.getPanjangKasur(), variasi.getLebarKasur(),
                        Bantu.sprei(produk, pilihan) ? Bantu.bulatAtauNull(produk.getTinggiKaret()) : null);
            } else {
                if (!validAngka(txtPanjang, 1) || !validAngka(txtLebar, 1)
                        || (Bantu.sprei(produk, pilihan) && !validAngka(txtTinggi, 1))) {
                    throw new IllegalArgumentException("Ukuran custom harus diisi dengan angka minimal 1.");
                }
                item.setUkuran(Bantu.angka(txtPanjang, "Panjang", 1), Bantu.angka(txtLebar, "Lebar", 1),
                        tinggiCustom(produk));
            }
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
            aturUkuran();
        }

        private Produk produkTerpilih() {
            int index = cmbProduk.getSelectedIndex();
            return index == -1 ? null : daftarProduk.get(index);
        }

        private void perbaruiValidasi() {
            PilihanUkuran pilihan = (PilihanUkuran) cmbUkuran.getSelectedItem();
            boolean custom = pilihan != null && pilihan.getTipe() == Pesanan.TipeUkuran.CUSTOM;
            errProduk.setText(validasiAktif && produkTerpilih() == null ? "Pilih produk." : " ");
            errUkuran.setText(validasiAktif && pilihan == null ? "Pilih ukuran." : " ");
            setValidasiAngka(errJumlah, txtJumlah, 1, "Jumlah minimal 1.", true);
            setValidasiAngka(errSarban, txtSarban, 0, "Isi angka 0 atau lebih.", false);
            if (custom) {
                setValidasiAngka(errPanjang, txtPanjang, 1, "Panjang minimal 1.", true);
                setValidasiAngka(errLebar, txtLebar, 1, "Lebar minimal 1.", true);
                if (Bantu.sprei(produkTerpilih(), pilihan)) {
                    setValidasiAngka(errTinggi, txtTinggi, 1, "Tinggi minimal 1.", true);
                } else {
                    errTinggi.setText(" ");
                }
            } else {
                errPanjang.setText(" ");
                errLebar.setText(" ");
                errTinggi.setText(" ");
            }
        }

        private void setValidasiAngka(JLabel error, JTextField input, int minimal, String message, boolean wajib) {
            String value = input.getText().trim();
            if (value.isEmpty()) {
                error.setText(validasiAktif && wajib ? message : " ");
                return;
            }
            error.setText(validAngka(input, minimal) ? " " : message);
        }

        private boolean validAngka(JTextField input, int minimal) {
            try {
                return Integer.parseInt(input.getText().trim()) >= minimal;
            } catch (NumberFormatException exception) {
                return false;
            }
        }

        private boolean validTambahan(JTextField input) {
            return input.getText().trim().isEmpty() || validAngka(input, 0);
        }

        String namaProdukTerpilih() {
            Produk produk = produkTerpilih();
            return produk == null ? "" : produk.getNamaProduk();
        }

        BigDecimal hargaProdukTerpilih() {
            Produk produk = produkTerpilih();
            PilihanUkuran pilihan = (PilihanUkuran) cmbUkuran.getSelectedItem();
            if (pilihan != null && pilihan.getVariasi() != null) {
                return pilihan.getVariasi().getHarga();
            }
            return produk == null ? BigDecimal.ZERO : produk.getHargaDasar();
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
            private static final Rectangle JUDUL = new Rectangle(20, 460, 300, 25);
            private static final Rectangle PILIH_SEMUA = new Rectangle(590, 460, 160, 25);
            private static final Rectangle TABEL = new Rectangle(20, 490, 730, 100);

            private final List<Pesanan.Item> items = new ArrayList<>();
            private final DefaultTableModel model = new DefaultTableModel(
                    new Object[] {"Produk", "Harga variasi", "Ukuran", "Jumlah", "Set tambahan",
                        "Ukuran sarung", "Catatan"}, 0) {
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
                int[] lebarKolom = {120, 110, 160, 50, 90, 150, 150};
                for (int kolom = 0; kolom < lebarKolom.length; kolom++) {
                    tabel.getColumnModel().getColumn(kolom).setPreferredWidth(lebarKolom[kolom]);
                }
            }

            void tambah(String namaProduk, BigDecimal hargaDasar, Pesanan.Item item) {
                items.add(item);
                String ukuran = item.getPanjang() + " x " + item.getLebar();
                if (item.getTinggi() != null) {
                    ukuran += " x " + item.getTinggi();
                }
                ukuran += " cm (" + item.getTipe() + ")";
                boolean custom = item.getTipe() == Pesanan.TipeUkuran.CUSTOM;
                String harga = custom ? "Ditentukan admin"
                        : NumberFormat.getCurrencyInstance(Bantu.LOCALE_ID).format(hargaDasar);
                model.addRow(new Object[] {namaProduk, harga, ukuran, item.getJumlah(),
                    item.getJumlahSetTambahan(), infoUkuranSarung(item), item.getCatatan()});
                perbaruiJudul();
            }

            private String infoUkuranSarung(Pesanan.Item item) {
                List<String> ukuran = new ArrayList<>();
                if (item.getPanjangSarungBantal() != null && item.getLebarSarungBantal() != null) {
                    ukuran.add("Bantal " + item.getPanjangSarungBantal() + " x "
                            + item.getLebarSarungBantal());
                }
                if (item.getPanjangSarungGuling() != null && item.getLebarSarungGuling() != null) {
                    ukuran.add("Guling " + item.getPanjangSarungGuling() + " x "
                            + item.getLebarSarungGuling());
                }
                return String.join(", ", ukuran);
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
                    model.removeRow(index);
                }
                perbaruiJudul();
            }

            private void perbaruiJudul() {
                judul.setText("3. Keranjang (" + items.size() + " item)");
            }
        }

        private void aturUkuran() {
            Produk produk = produkTerpilih();
            PilihanUkuran pilihan = (PilihanUkuran) cmbUkuran.getSelectedItem();
            boolean custom = pilihan != null && pilihan.getTipe() == Pesanan.TipeUkuran.CUSTOM;
            txtPanjang.setEditable(custom);
            txtLebar.setEditable(custom);
            txtTinggi.setEditable(custom && Bantu.sprei(produk, pilihan));
            txtHarga.setText(Bantu.infoHarga(produk, pilihan));
            txtSargul.setText(infoUkuranSarung(produk));
            if (!custom) {
                isiUkuranStandar(pilihan);
            } else {
                txtPanjang.setText("");
                txtLebar.setText("");
                txtTinggi.setText("");
            }
        }

        private void isiPilihanUkuran(Produk produk) {
            cmbUkuran.removeAllItems();
            if (produk != null) {
                for (Produk.Variasi variasi : produk.getVariasi()) {
                    cmbUkuran.addItem(new PilihanUkuran(variasi));
                }
                cmbUkuran.addItem(PilihanUkuran.custom());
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

            private PilihanUkuran(Pesanan.TipeUkuran tipe, Produk.Variasi variasi) {
                this.tipe = tipe;
                this.variasi = variasi;
            }

            PilihanUkuran(Produk.Variasi variasi) {
                this(Pesanan.TipeUkuran.STANDAR, variasi);
            }

            static PilihanUkuran custom() {
                return new PilihanUkuran(Pesanan.TipeUkuran.CUSTOM, null);
            }

            Pesanan.TipeUkuran getTipe() {
                return tipe;
            }

            Produk.Variasi getVariasi() {
                return variasi;
            }

            @Override
            public String toString() {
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
        private static final Rectangle JUDUL = new Rectangle(20, 260, 300, 25);
        private static final Rectangle LBL_PEMESAN = new Rectangle(20, 295, 120, 25);
        private static final Rectangle TXT_PEMESAN = new Rectangle(140, 295, 250, 25);
        private static final Rectangle LBL_ALAMAT = new Rectangle(20, 330, 120, 25);
        private static final Rectangle TXT_ALAMAT = new Rectangle(140, 330, 610, 55);
        private static final Rectangle LBL_CATATAN = new Rectangle(20, 395, 120, 25);
        private static final Rectangle TXT_CATATAN = new Rectangle(140, 395, 610, 25);
        private static final Rectangle LBL_METODE = new Rectangle(20, 430, 120, 25);
        private static final Rectangle CMB_METODE = new Rectangle(140, 430, 200, 25);
        private static final Rectangle ERR_ALAMAT = new Rectangle(140, 385, 610, 10);
        private static final Rectangle BTN_TAMBAH_KERANJANG = new Rectangle(570, 430, 170, 28);

        private final JTextArea txtAlamat = new JTextArea();
        private final JTextField txtCatatanAlamat = new JTextField();
        private final JComboBox<Pesanan.Metode> cmbMetode = new JComboBox<>(Pesanan.Metode.values());
        private final JLabel errAlamat = Bantu.labelError();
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
            Bantu.pasang(layar, new JLabel("Pengiriman *"), LBL_METODE);
            Bantu.pasang(layar, cmbMetode, CMB_METODE);
            Bantu.tombol(layar, "Tambah ke Keranjang", BTN_TAMBAH_KERANJANG)
                    .addActionListener(event -> aksiTambahKeranjang.run());
            txtAlamat.getDocument().addDocumentListener(Bantu.documentListener(this::perbaruiValidasiAlamat));
        }

        /** Membaca data pengiriman menjadi pesanan; melempar IllegalArgumentException jika alamat kosong. */
        Pesanan baca(long idPemesan) {
            String alamat = Bantu.opsional(txtAlamat.getText());
            validasiAlamatAktif = true;
            perbaruiValidasiAlamat();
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

        private void perbaruiValidasiAlamat() {
            boolean kosong = Bantu.opsional(txtAlamat.getText()) == null;
            errAlamat.setText(kosong && validasiAlamatAktif ? "Alamat lengkap wajib diisi." : " ");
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

        /** True jika variasi yang dipilih mencakup sprei, sehingga tinggi karet diperlukan. */
        static boolean sprei(Produk produk, IsianProduk.PilihanUkuran pilihan) {
            if (pilihan != null && pilihan.getVariasi() != null) {
                String jenis = pilihan.getVariasi().getJenis();
                return "SPREI".equals(jenis) || "PAKET".equals(jenis);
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
