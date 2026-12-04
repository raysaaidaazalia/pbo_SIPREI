package ac.id.polinema.frontend;

import ac.id.polinema.backend.Produk;
import java.awt.Color;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

/** Form CRUD produk sederhana dengan Java Swing dan JDBC. */
public class CRUDproduk extends JFrame {
    private static final String[] KATEGORI_ENUM = {"SPREI", "BED_COVER", "SARUNG_BANTAL_GULING"};
    private static final String[] KATEGORI_LABEL = {"Sprei", "Bed Cover", "Sarung Bantal & Guling"};
    private static final String[] KAIN_ENUM = {"", "TENCEL", "KATUN_JEPANG", "KATUN_LOKAL", "MICROTENCEL", "MICROTEX"};
    private static final String[] KAIN_LABEL = {"-- Pilih jenis kain --", "Tencel", "Katun Jepang", "Katun Lokal", "Microtencel", "Microtex"};

    private final JTextField txtId = new JTextField("0");
    private final JComboBox<String> cmbKategori = new JComboBox<String>(KATEGORI_LABEL);
    private final JTextField txtNama = new JTextField();
    private final JComboBox<String> cmbKain = new JComboBox<String>(KAIN_LABEL);
    private final JTextField txtMotif = new JTextField();
    private final JTextField txtPanjang = new JTextField();
    private final JTextField txtLebar = new JTextField();
    private final JTextField txtTinggi = new JTextField();
    private final JTextField txtHarga = new JTextField();
    private final JTextField txtStok = new JTextField("0");
    private final JTextField txtFoto = new JTextField();
    private final JTextArea txtDeskripsi = new JTextArea();
    private final JTextField txtCari = new JTextField();
    private final DefaultTableModel model;
    private final JTable tblProduk;
    private final Runnable kembaliKeDashboard;
    private final JLabel namaError = errorLabel();
    private final JLabel kainError = errorLabel();
    private final JLabel panjangError = errorLabel();
    private final JLabel lebarError = errorLabel();
    private final JLabel tinggiError = errorLabel();
    private final JLabel hargaError = errorLabel();
    private final JLabel stokError = errorLabel();

    CRUDproduk(Runnable kembaliKeDashboard) {
        setTitle("Edit Produk");
        this.kembaliKeDashboard = Objects.requireNonNull(kembaliKeDashboard);
        setUndecorated(true);
        setSize(760, 690);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(null);

        filterInput(txtPanjang, CRUDproduk::isDecimal);
        filterInput(txtLebar, CRUDproduk::isDecimal);
        filterInput(txtTinggi, CRUDproduk::isDecimal);
        filterInput(txtHarga, CRUDproduk::isDecimal);
        filterInput(txtStok, value -> value.matches("[0-9]*"));
        txtNama.getDocument().addDocumentListener(documentListener(this::perbaruiValidasiNama));
        txtPanjang.getDocument().addDocumentListener(documentListener(
                () -> perbaruiValidasiAngka(txtPanjang, panjangError, "Panjang wajib diisi.")));
        txtLebar.getDocument().addDocumentListener(documentListener(
                () -> perbaruiValidasiAngka(txtLebar, lebarError, "Lebar wajib diisi.")));
        txtTinggi.getDocument().addDocumentListener(documentListener(this::perbaruiValidasiTinggi));
        txtHarga.getDocument().addDocumentListener(documentListener(
                () -> perbaruiValidasiAngka(txtHarga, hargaError, "Harga wajib diisi.")));
        txtStok.getDocument().addDocumentListener(documentListener(this::perbaruiValidasiStok));

        addLabel("ID Produk", 20, 20, 110); addField(txtId, 130, 20, 80); txtId.setEnabled(false);
        addLabel("Kategori *", 20, 55, 110); addField(cmbKategori, 130, 55, 220);
        addLabel("Nama Produk *", 20, 90, 110); addField(txtNama, 130, 90, 410);
        addValidation(namaError, 130, 115, 410);
        addLabel("Jenis Kain *", 20, 125, 110); addField(cmbKain, 130, 125, 160);
        addValidation(kainError, 130, 150, 160);
        addLabel("Motif", 300, 125, 60); addField(txtMotif, 360, 125, 180);
        addLabel("Panjang (cm) *", 20, 160, 110); addField(txtPanjang, 130, 160, 90);
        addValidation(panjangError, 130, 185, 90);
        addLabel("Lebar (cm) *", 228, 160, 80); addField(txtLebar, 312, 160, 73);
        addValidation(lebarError, 312, 185, 73);
        addLabel("Tinggi karet", 395, 160, 80); addField(txtTinggi, 470, 160, 70);
        addValidation(tinggiError, 470, 185, 250);
        addLabel("Harga Dasar *", 20, 195, 110); addField(txtHarga, 130, 195, 160);
        addValidation(hargaError, 130, 220, 160);
        addLabel("Stok *", 300, 195, 60); addField(txtStok, 360, 195, 80);
        addValidation(stokError, 360, 220, 180);
        addLabel("Foto Produk", 20, 230, 110); addField(txtFoto, 130, 230, 290); txtFoto.setEditable(false);
        JButton btnPilihFoto = new JButton("Pilih Foto"); btnPilihFoto.setBounds(430, 230, 110, 25); add(btnPilihFoto);
        addLabel("Deskripsi", 20, 265, 110);
        txtDeskripsi.setLineWrap(true); txtDeskripsi.setWrapStyleWord(true);
        JScrollPane scrollDeskripsi = new JScrollPane(txtDeskripsi); scrollDeskripsi.setBounds(130, 265, 410, 55); add(scrollDeskripsi);

        JButton btnSimpan = new JButton("Simpan Perubahan"); btnSimpan.setBounds(20, 335, 155, 30); add(btnSimpan);
        JButton btnBatal = new JButton("Batal / Kembali"); btnBatal.setBounds(545, 335, 175, 30); add(btnBatal);
        JButton btnBaru = new JButton("Tambah Baru"); btnBaru.setBounds(20, 380, 120, 30); add(btnBaru);
        JButton btnHapus = new JButton("Hapus"); btnHapus.setBounds(150, 380, 90, 30); add(btnHapus);
        txtCari.setBounds(450, 380, 180, 30); add(txtCari);
        JButton btnCari = new JButton("Cari"); btnCari.setBounds(640, 380, 80, 30); add(btnCari);

        String[] kolom = {"ID", "Kategori", "Nama Produk", "Jenis Kain", "Ukuran (cm)", "Harga", "Stok"};
        model = new DefaultTableModel(kolom, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        tblProduk = new JTable(model);
        JScrollPane scrollTabel = new JScrollPane(tblProduk); scrollTabel.setBounds(20, 425, 700, 210); add(scrollTabel);

        btnPilihFoto.addActionListener(e -> pilihFoto());
        btnSimpan.addActionListener(e -> simpan());
        btnBatal.addActionListener(e -> {
            dispose();
            kembaliKeDashboard.run();
        });
        btnBaru.addActionListener(e -> kosongkanForm());
        btnHapus.addActionListener(e -> hapus());
        btnCari.addActionListener(e -> cari());
        tblProduk.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { pilihBaris(); }
        });
        cmbKategori.addActionListener(e -> aturTinggiKaret());
        cmbKain.addActionListener(e -> perbaruiValidasiKain());
        tampilkanData();
        RoseTheme.apply(getContentPane());
    }

    private void addLabel(String text, int x, int y, int width) {
        JLabel label = new JLabel(text); label.setBounds(x, y, width, 25); add(label);
    }

    private void addField(java.awt.Component component, int x, int y, int width) {
        component.setBounds(x, y, width, 25); add(component);
    }

    private void addValidation(JLabel label, int x, int y, int width) {
        label.setFont(label.getFont().deriveFont(8f));
        label.setBounds(x, y, width, 10);
        add(label);
    }

    private static JLabel errorLabel() {
        JLabel label = new JLabel(" ");
        label.setForeground(new Color(190, 35, 45));
        return label;
    }

    private static DocumentListener documentListener(Runnable update) {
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

    private void perbaruiValidasiNama() {
        namaError.setText(txtNama.getText().trim().isEmpty() ? "Nama produk wajib diisi." : " ");
    }

    private void perbaruiValidasiKain() {
        kainError.setText(cmbKain.getSelectedIndex() == 0 ? "Pilih jenis kain." : " ");
    }

    private void perbaruiValidasiForm() {
        perbaruiValidasiAngka(txtPanjang, panjangError, "Panjang wajib diisi.");
        perbaruiValidasiAngka(txtLebar, lebarError, "Lebar wajib diisi.");
        perbaruiValidasiAngka(txtHarga, hargaError, "Harga wajib diisi.");
        perbaruiValidasiStok();
        perbaruiValidasiTinggi();
    }

    private void perbaruiValidasiTinggi() {
        if (cmbKategori.getSelectedIndex() == 0) {
            perbaruiValidasiAngka(txtTinggi, tinggiError, "Tinggi karet wajib diisi.");
        } else {
            tinggiError.setText(" ");
        }
    }

    private void perbaruiValidasiAngka(JTextField field, JLabel error, String message) {
        String value = field.getText().trim();
        error.setText(value.isEmpty() || !isValidDecimal(value) ? message : " ");
    }

    private void perbaruiValidasiStok() {
        String value = txtStok.getText().trim();
        boolean valid = value.matches("[0-9]+");
        if (valid) {
            try {
                Integer.parseInt(value);
            } catch (NumberFormatException exception) {
                valid = false;
            }
        }
        stokError.setText(valid ? " " : "Stok wajib angka bulat.");
    }

    private boolean validasiForm() {
        perbaruiValidasiNama();
        perbaruiValidasiKain();
        perbaruiValidasiForm();
        boolean ukuranValid = isValidDecimal(txtPanjang.getText().trim())
                && isValidDecimal(txtLebar.getText().trim());
        boolean tinggiValid = cmbKategori.getSelectedIndex() != 0
                || isValidDecimal(txtTinggi.getText().trim());
        return !txtNama.getText().trim().isEmpty() && cmbKain.getSelectedIndex() != 0
                && ukuranValid && tinggiValid && isValidDecimal(txtHarga.getText().trim())
                && stokError.getText().trim().isEmpty();
    }

    private static void filterInput(JTextField field, Predicate<String> isValid) {
        AbstractDocument document = (AbstractDocument) field.getDocument();
        document.setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass bypass, int offset, String text, AttributeSet attributes)
                    throws BadLocationException {
                if (text != null) {
                    replace(bypass, offset, 0, text, attributes);
                }
            }

            @Override
            public void replace(FilterBypass bypass, int offset, int length, String text,
                    AttributeSet attributes) throws BadLocationException {
                String current = bypass.getDocument().getText(0, bypass.getDocument().getLength());
                String replacement = text == null ? "" : text;
                if (isValid.test(current.substring(0, offset) + replacement
                        + current.substring(offset + length))) {
                    bypass.replace(offset, length, text, attributes);
                }
            }
        });
    }

    private static boolean isDecimal(String value) {
        return value.matches("[0-9]*([.,][0-9]*)?");
    }

    private static boolean isValidDecimal(String value) {
        if (!value.matches("[0-9]+([.,][0-9]*)?|[.,][0-9]+")) {
            return false;
        }
        try {
            return new BigDecimal(value.replace(',', '.')).signum() >= 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private void aturTinggiKaret() {
        boolean sprei = cmbKategori.getSelectedIndex() == 0;
        txtTinggi.setEnabled(sprei);
        if (!sprei) txtTinggi.setText("");
        perbaruiValidasiTinggi();
    }

    private String nilaiKategori() { return KATEGORI_ENUM[cmbKategori.getSelectedIndex()]; }
    private String nilaiKain() { return KAIN_ENUM[cmbKain.getSelectedIndex()]; }

    private void pilihFoto() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Gambar (JPG, PNG)", "jpg", "jpeg", "png"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile(); txtFoto.setText(file.getAbsolutePath());
        }
    }

    private BigDecimal angkaDesimal(String teks, String label, boolean wajib) {
        String value = teks.trim().replace(',', '.');
        if (value.isEmpty() && !wajib) return null;
        if (value.isEmpty()) throw new IllegalArgumentException(label + " wajib diisi.");
        try { return new BigDecimal(value); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException(label + " harus berupa angka."); }
    }

    private Produk ambilDariForm() {
        if (txtNama.getText().trim().isEmpty()) throw new IllegalArgumentException("Nama produk wajib diisi.");
        if (cmbKain.getSelectedIndex() == 0) throw new IllegalArgumentException("Pilih jenis kain terlebih dahulu.");
        Produk p = new Produk();
        p.setIdProduk(Integer.parseInt(txtId.getText()));
        p.setKategori(nilaiKategori()); p.setNamaProduk(txtNama.getText().trim());
        p.setJenisKain(nilaiKain()); p.setMotif(txtMotif.getText().trim());
        p.setPanjang(angkaDesimal(txtPanjang.getText(), "Panjang", true));
        p.setLebar(angkaDesimal(txtLebar.getText(), "Lebar", true));
        p.setTinggiKaret(cmbKategori.getSelectedIndex() == 0 ? angkaDesimal(txtTinggi.getText(), "Tinggi karet", true) : null);
        p.setHargaDasar(angkaDesimal(txtHarga.getText(), "Harga dasar", true));
        try { p.setStok(Integer.parseInt(txtStok.getText().trim())); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException("Stok harus berupa bilangan bulat."); }
        if (p.getStok() < 0 || p.getHargaDasar().signum() < 0) throw new IllegalArgumentException("Harga dan stok tidak boleh negatif.");
        p.setFoto(txtFoto.getText().trim()); p.setDeskripsi(txtDeskripsi.getText().trim());
        return p;
    }

    private void simpan() {
        if (!validasiForm()) {
            return;
        }
        try {
            Produk produk = ambilDariForm();
            boolean berhasil = produk.save();
            if (berhasil) {
                txtId.setText(String.valueOf(produk.getIdProduk()));
                tampilkanData();
                JOptionPane.showMessageDialog(this, "Produk berhasil disimpan.");
            } else JOptionPane.showMessageDialog(this, "Data tidak ditemukan atau gagal disimpan.", "Informasi", JOptionPane.WARNING_MESSAGE);
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validasi", JOptionPane.WARNING_MESSAGE);
        } catch (SQLException ex) {
            tampilErrorDatabase(ex);
        }
    }

    private void hapus() {
        if ("0".equals(txtId.getText())) {
            JOptionPane.showMessageDialog(this, "Pilih produk dari tabel yang akan dihapus."); return;
        }
        int jawab = JOptionPane.showConfirmDialog(this, "Yakin menghapus produk ini?", "Konfirmasi", JOptionPane.YES_NO_OPTION);
        if (jawab != JOptionPane.YES_OPTION) return;
        try {
            Produk p = new Produk(); p.setIdProduk(Integer.parseInt(txtId.getText()));
            if (p.delete()) { kosongkanForm(); tampilkanData(); JOptionPane.showMessageDialog(this, "Produk berhasil dihapus."); }
            else JOptionPane.showMessageDialog(this, "Produk tidak ditemukan.");
        } catch (SQLException ex) { tampilErrorDatabase(ex); }
    }

    private void tampilkanData() {
        try { isiTabel(new Produk().getAll()); }
        catch (SQLException ex) { tampilErrorDatabase(ex); }
    }

    private void cari() {
        try { isiTabel(new Produk().search(txtCari.getText())); }
        catch (SQLException ex) { tampilErrorDatabase(ex); }
    }

    private void isiTabel(List<Produk> data) {
        model.setRowCount(0);
        NumberFormat rupiah = NumberFormat.getCurrencyInstance(new Locale("id", "ID"));
        for (Produk p : data) {
            String ukuran = p.getPanjang() + " x " + p.getLebar();
            if (p.getTinggiKaret() != null) ukuran += " x " + p.getTinggiKaret();
            model.addRow(new Object[] {p.getIdProduk(), labelKategori(p.getKategori()), p.getNamaProduk(),
                labelKain(p.getJenisKain()), ukuran, rupiah.format(p.getHargaDasar()), p.getStok()});
        }
    }

    private String labelKategori(String value) {
        for (int i = 0; i < KATEGORI_ENUM.length; i++) if (KATEGORI_ENUM[i].equals(value)) return KATEGORI_LABEL[i];
        return value;
    }
    private String labelKain(String value) {
        for (int i = 1; i < KAIN_ENUM.length; i++) if (KAIN_ENUM[i].equals(value)) return KAIN_LABEL[i];
        return value == null ? "" : value;
    }

    private void pilihBaris() {
        int row = tblProduk.getSelectedRow(); if (row < 0) return;
        int id = Integer.parseInt(model.getValueAt(row, 0).toString());
        try {
            Produk p = new Produk().getById(id);
            if (p == null) { JOptionPane.showMessageDialog(this, "Produk tidak ditemukan."); return; }
            txtId.setText(String.valueOf(p.getIdProduk()));
            setComboKategori(p.getKategori()); setComboKain(p.getJenisKain());
            txtNama.setText(p.getNamaProduk()); txtMotif.setText(p.getMotif() == null ? "" : p.getMotif());
            txtPanjang.setText(p.getPanjang().toPlainString()); txtLebar.setText(p.getLebar().toPlainString());
            txtTinggi.setText(p.getTinggiKaret() == null ? "" : p.getTinggiKaret().toPlainString());
            txtHarga.setText(p.getHargaDasar().toPlainString()); txtStok.setText(String.valueOf(p.getStok()));
            txtFoto.setText(p.getFoto() == null ? "" : p.getFoto()); txtDeskripsi.setText(p.getDeskripsi() == null ? "" : p.getDeskripsi());
        } catch (SQLException ex) { tampilErrorDatabase(ex); }
    }

    private void setComboKategori(String value) {
        for (int i = 0; i < KATEGORI_ENUM.length; i++) if (KATEGORI_ENUM[i].equals(value)) { cmbKategori.setSelectedIndex(i); return; }
    }
    private void setComboKain(String value) {
        for (int i = 1; i < KAIN_ENUM.length; i++) if (KAIN_ENUM[i].equals(value)) { cmbKain.setSelectedIndex(i); return; }
        cmbKain.setSelectedIndex(0);
    }

    private void kosongkanForm() {
        txtId.setText("0"); cmbKategori.setSelectedIndex(0); cmbKain.setSelectedIndex(0);
        txtNama.setText(""); txtMotif.setText(""); txtPanjang.setText(""); txtLebar.setText("");
        txtTinggi.setText(""); txtHarga.setText(""); txtStok.setText("0"); txtFoto.setText("");
        txtDeskripsi.setText(""); tblProduk.clearSelection(); aturTinggiKaret();
    }

    private void tampilErrorDatabase(SQLException ex) {
        JOptionPane.showMessageDialog(this,
            "Operasi database gagal. Periksa koneksi dan struktur tabel produk.\nDetail: " + ex.getMessage(),
            "Kesalahan Database", JOptionPane.ERROR_MESSAGE);
    }

}
