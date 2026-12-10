package ac.id.polinema.frontend;

import ac.id.polinema.backend.FotoStorage;
import ac.id.polinema.backend.Produk;
import ac.id.polinema.backend.Produk.Variasi;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

/** Form kelola produk: daftar di kiri, form di tengah. Penyimpanan lewat kelas Produk. */
public class CRUDproduk extends JFrame {
    private static final long serialVersionUID = 1L;

    private static final String[] KAIN = {"Tencel", "Katun Jepang", "Katun Lokal", "Microtencel", "Microtex"};
    private static final String[] KASUR = {"90 x 200", "100 x 200", "120 x 200", "140 x 200",
        "160 x 200", "180 x 200", "200 x 200"};
    private static final String[] ISI = {"1 set", "1 set", "1 set", "1 set", "2 set", "2 set", "2 set"};
    private static final String[] BEDCOVER = {"150 x 240", "150 x 240", "150 x 240", "150 x 240",
        "200 x 240", "225 x 240", "225 x 240"};
    private static final Pattern UKURAN = Pattern.compile("(\\d+)\\s*x\\s*(\\d+)");

    // ---- isian form ----
    private final JCheckBox cbSprei = new JCheckBox("Sprei", true);
    private final JCheckBox cbBedcover = new JCheckBox("Bedcover", true);
    private final JCheckBox cbPaket = new JCheckBox("Sprei + Bedcover", true);
    private final JCheckBox cbSarung = new JCheckBox("Sarung Bantal & Guling");
    private final JTextField txtNama = new JTextField();
    private final JComboBox<String> cmbKain = new JComboBox<String>(KAIN);
    private final JTextField txtMotif = new JTextField();
    private final JTextField txtTinggi = hanyaAngka(new JTextField("25"));
    private final JTextField txtTambahan = hanyaAngka(new JTextField("0"));
    private final JTextField txtHargaSet = hanyaAngka(new JTextField("0"));
    private final JTextField txtFoto = new JTextField();
    private final JTextArea txtDeskripsi = new JTextArea(3, 20);

    // ---- tabel harga: kolom 0 = ukuran kasur, 1 = detail, 2 = harga (0 = tidak dijual) ----
    private final DefaultTableModel tabelSprei = buatModel("Isi Sarbangul", "Harga Sprei", ISI);
    private final DefaultTableModel tabelBedcover = buatModel("Ukuran Bedcover", "Harga Bedcover", BEDCOVER);
    private final DefaultTableModel tabelPaket = buatModel("Ukuran Bedcover", "Harga Paket", BEDCOVER);
    private final JPanel panelSprei = kotak("Sprei");
    private final JPanel panelBedcover = kotak("Bedcover");
    private final JPanel panelPaket = kotak("Sprei + Bedcover");
    private final JPanel panelSarung = kotak("Sarung Bantal & Guling");

    // ---- daftar produk ----
    private final DefaultTableModel modelDaftar = new DefaultTableModel(new String[] {"ID", "Nama Produk", "Kain"}, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tblDaftar = new JTable(modelDaftar);
    private final JTextField txtCari = new JTextField();
    private final JLabel lblJudul = new JLabel();
    private List<Produk> dataDaftar = new ArrayList<Produk>();
    private int idSekarang; // 0 = produk baru

    CRUDproduk(final Runnable kembaliKeDashboard) {
        setTitle("Kelola Produk - Griya Sprei");
        setUndecorated(true);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1200, 760);
        setLocationRelativeTo(null);
        add(buatDaftar(), BorderLayout.WEST);
        add(buatForm(), BorderLayout.CENTER);
        RoseTheme.apply(getContentPane());
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                kembaliKeDashboard.run();
            }
        });
        for (JCheckBox cb : new JCheckBox[] {cbSprei, cbBedcover, cbPaket, cbSarung}) {
            cb.addActionListener(e -> aturTampilan());
        }
        kosongkanForm();
        tampilkanData();
    }

    // ================= TAMPILAN =================

    private JPanel buatDaftar() {
        JButton btnCari = new JButton("Cari");
        JButton btnBaru = new JButton("Tambah Baru");
        JButton btnHapus = new JButton("Hapus");
        btnCari.addActionListener(e -> cari());
        btnBaru.addActionListener(e -> kosongkanForm());
        btnHapus.addActionListener(e -> hapus());
        tblDaftar.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                pilihBaris();
            }
        });

        JPanel cari = new JPanel(new BorderLayout(6, 0));
        cari.add(txtCari, BorderLayout.CENTER);
        cari.add(btnCari, BorderLayout.EAST);
        JPanel tombol = new JPanel(new GridLayout(1, 2, 6, 0));
        tombol.add(btnBaru);
        tombol.add(btnHapus);

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(new EmptyBorder(12, 12, 12, 0));
        panel.setPreferredSize(new Dimension(300, 0));
        panel.add(cari, BorderLayout.NORTH);
        panel.add(new JScrollPane(tblDaftar), BorderLayout.CENTER);
        panel.add(tombol, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buatForm() {
        // Bagian 1: kategori dan informasi produk
        JPanel kategori = kotak("1. Kategori & Informasi Produk");
        JPanel pilihan = new JPanel(new GridLayout(1, 4));
        pilihan.add(cbSprei);
        pilihan.add(cbBedcover);
        pilihan.add(cbPaket);
        pilihan.add(cbSarung);
        tambah(kategori, pilihan);
        tambah(kategori, baris("Nama Produk *", txtNama));
        tambah(kategori, baris("Jenis Kain *", cmbKain));
        tambah(kategori, baris("Motif", txtMotif));

        // Bagian 2: varian ukuran dan harga (tiap kotak muncul sesuai kategori yang dicentang)
        tambah(panelSprei, tabel(tabelSprei));
        tambah(panelSprei, baris("Tinggi sprei (cm) *", txtTinggi));
        tambah(panelSprei, baris("Tambahan set sarung (Rp)", txtTambahan));
        tambah(panelBedcover, tabel(tabelBedcover));
        tambah(panelPaket, tabel(tabelPaket));
        tambah(panelSarung, new JLabel("Sarung bantal 50 x 70 cm + sarung guling 75 x 100 cm (1 set)"));
        tambah(panelSarung, baris("Harga per set (Rp)", txtHargaSet));

        // Bagian 3: foto dan deskripsi
        JButton btnFoto = new JButton("Pilih Foto");
        btnFoto.addActionListener(e -> pilihFoto());
        JPanel foto = new JPanel(new BorderLayout(6, 0));
        foto.add(txtFoto, BorderLayout.CENTER);
        foto.add(btnFoto, BorderLayout.EAST);
        txtDeskripsi.setLineWrap(true);
        JPanel fotoDeskripsi = kotak("3. Foto & Deskripsi");
        tambah(fotoDeskripsi, baris("Foto produk *", foto));
        tambah(fotoDeskripsi, baris("Deskripsi", new JScrollPane(txtDeskripsi)));

        JPanel isi = new JPanel(new GridBagLayout());
        isi.setBorder(new EmptyBorder(0, 12, 12, 12));
        tambah(isi, kategori);
        tambah(isi, panelSprei);
        tambah(isi, panelBedcover);
        tambah(isi, panelPaket);
        tambah(isi, panelSarung);
        tambah(isi, fotoDeskripsi);
        JPanel atas = new JPanel(new BorderLayout());
        atas.add(isi, BorderLayout.NORTH);

        JButton btnSimpan = new JButton("Simpan Produk");
        JButton btnBatal = new JButton("Batal / Kembali");
        btnSimpan.addActionListener(e -> simpan());
        btnBatal.addActionListener(e -> dispose());
        JPanel tombol = new JPanel(new GridLayout(1, 2, 8, 0));
        tombol.setBorder(new EmptyBorder(8, 12, 12, 12));
        tombol.add(btnBatal);
        tombol.add(btnSimpan);

        lblJudul.setFont(lblJudul.getFont().deriveFont(java.awt.Font.BOLD, 20f));
        lblJudul.setBorder(new EmptyBorder(12, 12, 8, 12));
        JPanel form = new JPanel(new BorderLayout());
        form.add(lblJudul, BorderLayout.NORTH);
        form.add(new JScrollPane(atas), BorderLayout.CENTER);
        form.add(tombol, BorderLayout.SOUTH);
        return form;
    }

    private void aturTampilan() {
        panelSprei.setVisible(cbSprei.isSelected() || cbPaket.isSelected());
        panelBedcover.setVisible(cbBedcover.isSelected());
        panelPaket.setVisible(cbPaket.isSelected());
        panelSarung.setVisible(cbSarung.isSelected());
    }

    // ================= DATABASE =================

    private void tampilkanData() {
        try {
            isiDaftar(new Produk().getAll());
        } catch (SQLException ex) {
            tampilErrorDatabase(ex);
        }
    }

    private void cari() {
        try {
            isiDaftar(new Produk().search(txtCari.getText()));
        } catch (SQLException ex) {
            tampilErrorDatabase(ex);
        }
    }

    private void isiDaftar(List<Produk> data) {
        dataDaftar = data;
        modelDaftar.setRowCount(0);
        for (Produk p : data) {
            modelDaftar.addRow(new Object[] {p.getIdProduk(), p.getNamaProduk(), teks(p.getJenisKain()).replace('_', ' ')});
        }
    }

    private void pilihBaris() {
        int baris = tblDaftar.getSelectedRow();
        if (baris >= 0) {
            isiForm(dataDaftar.get(baris));
        }
    }

    private void simpan() {
        try {
            Produk p = ambilDariForm();

            // if (p.namaSudahAda(p.getNamaProduk(), p.getIdProduk())) {
            //     throw new IllegalArgumentException("Nama produk tidak boleh sama. "
            //             + "Sudah ada produk dengan nama \"" + p.getNamaProduk() + "\".");
            // }
            if (!p.getFoto().startsWith("supabase://")) {
                p.setFoto(FotoStorage.upload(new File(p.getFoto())));
                txtFoto.setText(p.getFoto());
            }
            if (p.save()) {
                idSekarang = p.getIdProduk();
                lblJudul.setText("Edit Produk");
                tampilkanData();
                JOptionPane.showMessageDialog(this, "Produk berhasil disimpan.");
            }
        } catch (IllegalArgumentException | IllegalStateException | IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Perhatian", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            tampilErrorDatabase(ex);
        }
    }

    private void hapus() {
        if (idSekarang == 0) {
            JOptionPane.showMessageDialog(this, "Pilih produk dari daftar yang akan dihapus.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Yakin menghapus produk ini?", "Konfirmasi",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            Produk p = new Produk();
            p.setIdProduk(idSekarang);
            p.delete();
            kosongkanForm();
            tampilkanData();
        } catch (SQLException ex) {
            tampilErrorDatabase(ex);
        }
    }

    private void tampilErrorDatabase(SQLException ex) {
        String pesan = "23503".equals(ex.getSQLState())
                ? "Produk ini sudah dipakai di pesanan, jadi tidak bisa dihapus."
                : "Operasi database gagal.\nDetail: " + ex.getMessage();
        JOptionPane.showMessageDialog(this, pesan, "Kesalahan Database", JOptionPane.ERROR_MESSAGE);
    }

    // ================= FORM <-> PRODUK =================

    /** Membaca isi form menjadi objek Produk. Melempar IllegalArgumentException bila ada yang kurang. */
    private Produk ambilDariForm() {
        if (!(cbSprei.isSelected() || cbBedcover.isSelected() || cbPaket.isSelected() || cbSarung.isSelected())) {
            throw new IllegalArgumentException("Pilih minimal satu kategori.");
        }
        if (txtNama.getText().trim().isEmpty()) {
            throw new IllegalArgumentException("Nama produk wajib diisi.");
        }
        if (cmbKain.getSelectedIndex() < 0) {
            throw new IllegalArgumentException("Pilih jenis kain.");
        }
        if (txtFoto.getText().trim().isEmpty()) {
            throw new IllegalArgumentException("Foto produk wajib dipilih.");
        }

        Produk p = new Produk();
        p.setIdProduk(idSekarang);
        p.setNamaProduk(txtNama.getText().trim());
        p.setJenisKain(((String) cmbKain.getSelectedItem()).toUpperCase(Locale.ROOT).replace(' ', '_'));
        p.setMotif(txtMotif.getText().trim());
        p.setFoto(txtFoto.getText().trim());
        p.setDeskripsi(txtDeskripsi.getText().trim());

        if (cbSprei.isSelected() || cbPaket.isSelected()) {
            if (angka(txtTinggi.getText()) <= 0) {
                throw new IllegalArgumentException("Tinggi sprei wajib diisi.");
            }
            p.setTinggiKaret(BigDecimal.valueOf(angka(txtTinggi.getText())));
            p.setTambahanSetSarungHarga(BigDecimal.valueOf(angka(txtTambahan.getText())));
        }
        if (cbSprei.isSelected()) {
            tambahVariasi(p, tabelSprei, "SPREI");
        }
        if (cbBedcover.isSelected()) {
            tambahVariasi(p, tabelBedcover, "BED_COVER");
        }
        if (cbPaket.isSelected()) {
            tambahVariasi(p, tabelPaket, "PAKET");
        }
        if (cbSarung.isSelected()) {
            if (angka(txtHargaSet.getText()) <= 0) {
                throw new IllegalArgumentException("Harga sarung per set wajib diisi.");
            }
            p.setHargaDasar(BigDecimal.valueOf(angka(txtHargaSet.getText())));
        }
        return p;
    }

    /** Setiap baris tabel yang harganya lebih dari 0 menjadi satu Variasi. */
    private static void tambahVariasi(Produk p, DefaultTableModel tabel, String jenis) {
        int jumlah = 0;
        for (int i = 0; i < tabel.getRowCount(); i++) {
            long harga = angka(String.valueOf(tabel.getValueAt(i, 2)));
            if (harga <= 0) {
                continue;
            }
            int[] kasur = ukuran(String.valueOf(tabel.getValueAt(i, 0)));
            int[] bedcover = ukuran(String.valueOf(tabel.getValueAt(i, 1))); // null untuk sprei ("1 set")
            Integer isiSarung = "SPREI".equals(jenis) ? (Integer) (int) angka(String.valueOf(tabel.getValueAt(i, 1))) : null;
            p.tambahVariasi(new Variasi(jenis, kasur[0], kasur[1], bedcover == null ? null : bedcover[0],
                    bedcover == null ? null : bedcover[1], isiSarung, BigDecimal.valueOf(harga)));
            jumlah++;
        }
        if (jumlah == 0) {
            throw new IllegalArgumentException("Isi minimal satu harga di tabel: " + tabel.getColumnName(2));
        }
    }

    /** Menampilkan produk dari database ke form. */
    private void isiForm(Produk p) {
        idSekarang = p.getIdProduk();
        lblJudul.setText("Edit Produk");
        txtNama.setText(p.getNamaProduk());
        cmbKain.setSelectedIndex(-1);
        for (String kain : KAIN) {
            if (kain.toUpperCase(Locale.ROOT).replace(' ', '_').equals(p.getJenisKain())) {
                cmbKain.setSelectedItem(kain);
            }
        }
        txtMotif.setText(teks(p.getMotif()));
        txtTinggi.setText(p.getTinggiKaret() == null ? "25" : p.getTinggiKaret().toPlainString());
        txtTambahan.setText(p.getTambahanSetSarungHarga() == null ? "0" : p.getTambahanSetSarungHarga().toPlainString());
        txtHargaSet.setText(p.getHargaDasar() == null ? "0" : p.getHargaDasar().toPlainString());
        txtFoto.setText(teks(p.getFoto()));
        txtDeskripsi.setText(teks(p.getDeskripsi()));

        resetTabel();
        cbSprei.setSelected(false);
        cbBedcover.setSelected(false);
        cbPaket.setSelected(false);
        cbSarung.setSelected(p.getHargaDasar() != null);
        for (Variasi v : p.getVariasi()) {
            String bedcover = v.getPanjangBedcover() == null ? "-" : v.getPanjangBedcover() + " x " + v.getLebarBedcover();
            if ("SPREI".equals(v.getJenis())) {
                cbSprei.setSelected(true);
                isiBaris(tabelSprei, v, (v.getIsiSarung() == null ? 1 : v.getIsiSarung()) + " set");
            } else if ("BED_COVER".equals(v.getJenis())) {
                cbBedcover.setSelected(true);
                isiBaris(tabelBedcover, v, bedcover);
            } else if ("PAKET".equals(v.getJenis())) {
                cbPaket.setSelected(true);
                isiBaris(tabelPaket, v, bedcover);
            }
        }
        aturTampilan();
    }

    /** Mengisi harga pada baris dengan ukuran kasur yang sama; ukuran baru ditambahkan di bawah. */
    private static void isiBaris(DefaultTableModel tabel, Variasi v, String detail) {
        String kasur = v.getPanjangKasur() + " x " + v.getLebarKasur();
        String harga = v.getHarga().toPlainString();
        for (int i = 0; i < tabel.getRowCount(); i++) {
            if (kasur.equals(tabel.getValueAt(i, 0))) {
                tabel.setValueAt(detail, i, 1);
                tabel.setValueAt(harga, i, 2);
                return;
            }
        }
        tabel.addRow(new Object[] {kasur, detail, harga});
    }

    private void kosongkanForm() {
        idSekarang = 0;
        lblJudul.setText("Tambah Produk Baru");
        txtNama.setText("");
        cmbKain.setSelectedIndex(-1);
        txtMotif.setText("");
        txtTinggi.setText("25");
        txtTambahan.setText("0");
        txtHargaSet.setText("0");
        txtFoto.setText("");
        txtDeskripsi.setText("");
        cbSprei.setSelected(true);
        cbBedcover.setSelected(true);
        cbPaket.setSelected(true);
        cbSarung.setSelected(false);
        resetTabel();
        tblDaftar.clearSelection();
        aturTampilan();
    }

    private void resetTabel() {
        isiTabel(tabelSprei, ISI);
        isiTabel(tabelBedcover, BEDCOVER);
        isiTabel(tabelPaket, BEDCOVER);
    }

    private void pilihFoto() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Gambar (JPG, PNG)", "jpg", "jpeg", "png"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            txtFoto.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    // ================= ALAT BANTU KECIL =================

    private static String teks(String nilai) {
        return nilai == null ? "" : nilai;
    }

    /** Membuat kolom teks hanya menerima angka 0-9 (maksimal 12 digit, sesuai numeric(12,0)). */
    private static JTextField hanyaAngka(JTextField field) {
        ((AbstractDocument) field.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                    throws BadLocationException {
                String baru = text == null ? "" : text;
                if (baru.matches("[0-9]*") && fb.getDocument().getLength() - length + baru.length() <= 12) {
                    super.replace(fb, offset, length, text, attrs);
                }
            }

            @Override
            public void insertString(FilterBypass fb, int offset, String text, AttributeSet attrs)
                    throws BadLocationException {
                replace(fb, offset, 0, text, attrs);
            }
        });
        return field;
    }

    /** Mengambil angkanya saja: "Rp 130.000" menjadi 130000. */
    private static long angka(String teks) {
        String digit = teks.replaceAll("[^0-9]", "");
        return digit.isEmpty() || digit.length() > 12 ? 0 : Long.parseLong(digit);
    }

    /** "90 x 200" menjadi {90, 200}; null bila bukan ukuran. */
    private static int[] ukuran(String teks) {
        Matcher m = UKURAN.matcher(teks);
        return m.find() ? new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
    }

    private static DefaultTableModel buatModel(String judulDetail, String judulHarga, String[] detail) {
        DefaultTableModel model = new DefaultTableModel(new String[] {"Ukuran Kasur (cm)", judulDetail, judulHarga}, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 2; // hanya harga yang boleh diubah
            }
        };
        isiTabel(model, detail);
        return model;
    }

    private static void isiTabel(DefaultTableModel model, String[] detail) {
        model.setRowCount(0);
        for (int i = 0; i < KASUR.length; i++) {
            model.addRow(new Object[] {KASUR[i], detail[i], "0"});
        }
    }

    /** Tabel lengkap dengan header, supaya bisa ditaruh langsung di panel. */
    private static JPanel tabel(DefaultTableModel model) {
        JTable tabel = new JTable(model);
        tabel.setRowHeight(24);
        tabel.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE); // sel yang diketik langsung tersimpan
        tabel.getColumnModel().getColumn(2).setCellEditor(new DefaultCellEditor(hanyaAngka(new JTextField())));
        JPanel panel = new JPanel(new BorderLayout());
        panel.add(tabel.getTableHeader(), BorderLayout.NORTH);
        panel.add(tabel, BorderLayout.CENTER);
        return panel;
    }

    private static JPanel kotak(String judul) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createTitledBorder(judul));
        return panel;
    }

    /** Menambah komponen ke panel secara berurutan ke bawah, selebar panel. */
    private static void tambah(JPanel panel, JComponent isi) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = panel.getComponentCount();
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(4, 6, 4, 6);
        panel.add(isi, g);
    }

    /** Satu baris: label di kiri, isian di kanan. */
    private static JPanel baris(String label, JComponent isi) {
        JLabel teks = new JLabel(label);
        teks.setPreferredSize(new Dimension(190, 24));
        JPanel panel = new JPanel(new BorderLayout(8, 0));
        panel.add(teks, BorderLayout.WEST);
        panel.add(isi, BorderLayout.CENTER);
        return panel;
    }
}