package ac.id.polinema.frontend;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

public class crud_produk {

    static final String[] KATEGORI_ENUM = {"SPREI", "BED_COVER", "SARUNG_BANTAL", "SARUNG_GULING", "SARUNG_BANTAL_GULING"};
    static final String[] KATEGORI_LABEL = {"Sprei", "Bed Cover", "Sarung Bantal", "Sarung Guling", "Sarung Bantal & Guling"};
    static final String[] KAIN_ENUM = {"TENCEL", "KATUN_JEPANG", "KATUN_LOKAL", "MICROTENCEL", "MICROTEX"};
    static final String[] KAIN_LABEL = {"-- Pilih jenis kain --", "Tencel", "Katun Jepang", "Katun Lokal", "Microtencel", "Microtex"};

    public static void main(String[] args) {
    JFrame frame = new JFrame();

    frame.setSize(760, 690);
    frame.setTitle("Data Produk");
    frame.setLocationRelativeTo(null);
    frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

    frame.setLayout(null);

    JLabel lblId_produk = new JLabel("ID Produk");
    lblId_produk.setBounds(20, 20, 110, 25);
    frame.add(lblId_produk);

    JLabel lblKategori = new JLabel("Kategori *");
    lblKategori.setBounds(20, 55, 110, 25);
    frame.add(lblKategori);

    JLabel lblNama_produk = new JLabel("Nama Produk *");
    lblNama_produk.setBounds(20, 90, 110, 25);
    frame.add(lblNama_produk);

    JLabel lblJenis_kain = new JLabel("Jenis Kain *");
    lblJenis_kain.setBounds(20, 125, 110, 25);
    frame.add(lblJenis_kain);

    JLabel lblMotif = new JLabel("Motif");
    lblMotif.setBounds(300, 125, 60, 25);
    frame.add(lblMotif);

    JLabel lblPanjang = new JLabel("Panjang (cm) *");
    lblPanjang.setBounds(20, 160, 110, 25);
    frame.add(lblPanjang);

    JLabel lblLebar = new JLabel("Lebar (cm) *");
    lblLebar.setBounds(228, 160, 80, 25);
    frame.add(lblLebar);

    JLabel lblTinggi = new JLabel("Tinggi karet");
    lblTinggi.setBounds(395, 160, 80, 25);
    frame.add(lblTinggi);

    JLabel lblHarga = new JLabel("Harga Dasar *");
    lblHarga.setBounds(20, 195, 110, 25);
    frame.add(lblHarga);

    JLabel lblStok = new JLabel("Stok *");
    lblStok.setBounds(300, 195, 60, 25);
    frame.add(lblStok);

    JLabel lblFoto = new JLabel("Foto Produk *");
    lblFoto.setBounds(20, 230, 110, 25);
    frame.add(lblFoto);

    JLabel lblDeskripsi = new JLabel("Deskripsi");
    lblDeskripsi.setBounds(20, 265, 110, 25);
    frame.add(lblDeskripsi);

    JTextField txtId_produk = new JTextField("0");
    txtId_produk.setBounds(130, 20, 80, 25);
    txtId_produk.setEnabled(false);  
    frame.add(txtId_produk);

    JComboBox<String> cmbKategori = new JComboBox<>(KATEGORI_LABEL);
    cmbKategori.setBounds(130, 55, 220, 25);
    frame.add(cmbKategori);

    JTextField txtNama_produk = new JTextField();
    txtNama_produk.setBounds(130, 90, 410, 25);
    frame.add(txtNama_produk);

    JComboBox<String> cmbJenis_kain = new JComboBox<>(KAIN_LABEL);
    cmbJenis_kain.setBounds(130, 125, 160, 25);
    frame.add(cmbJenis_kain);

    JTextField txtMotif = new JTextField();
    txtMotif.setBounds(360, 125, 180, 25);
    frame.add(txtMotif);

    JTextField txtPanjang = new JTextField();
    txtPanjang.setBounds(130, 160, 90, 25);
    frame.add(txtPanjang);

    JTextField txtLebar = new JTextField();
    txtLebar.setBounds(312, 160, 73, 25);
    frame.add(txtLebar);

    JTextField txtTinggi = new JTextField();
    txtTinggi.setBounds(470, 160, 70, 25);
    frame.add(txtTinggi);

    JTextField txtHarga = new JTextField();
    txtHarga.setBounds(130, 195, 160, 25);
    frame.add(txtHarga);

    JTextField txtStok = new JTextField("0");
    txtStok.setBounds(360, 195, 80, 25);
    frame.add(txtStok);

    JTextField txtFoto = new JTextField();
    txtFoto.setBounds(130, 230, 290, 25);
    txtFoto.setEditable(false);   
    frame.add(txtFoto);

    JTextArea txtDeskripsi = new JTextArea();
    txtDeskripsi.setLineWrap(true);
    JScrollPane scrollDeskripsi = new JScrollPane(txtDeskripsi);
    scrollDeskripsi.setBounds(130, 265, 410, 55);
    frame.add(scrollDeskripsi);

    JButton btnPilih_foto = new JButton("Pilih Foto");
    JButton btnSimpan = new JButton("Simpan");
    JButton btnTambah_baru = new JButton("Tambah Baru");
    JButton btnHapus = new JButton("Hapus");
    JButton btnCari = new JButton("Cari");

    btnPilih_foto.setBounds(430, 230, 110, 25);
    btnSimpan.setBounds(20, 335, 100, 30);
    btnTambah_baru.setBounds(20, 380, 120, 30);
    btnHapus.setBounds(150, 380, 90, 30);
    btnCari.setBounds(640, 380, 80, 30);

    frame.add(btnPilih_foto);
    frame.add(btnSimpan);
    frame.add(btnTambah_baru);
    frame.add(btnHapus);
    frame.add(btnCari);

    JTextField txtCari = new JTextField();
    txtCari.setBounds(450, 380, 180, 30);
    frame.add(txtCari);

    String[] kolom = {"ID", "Kategori", "Nama Produk", "Jenis Kain", "Ukuran (cm)", "Harga", "Stok"};
    DefaultTableModel model = new DefaultTableModel(kolom, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;  
        }
    };
    JTable tblProduk = new JTable(model);
    JScrollPane scrollTabel = new JScrollPane(tblProduk);
    scrollTabel.setBounds(20, 425, 700, 210);
    frame.add(scrollTabel);

    frame.setVisible(true);
}
}
    