
package ac.id.polinema.backend;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class Produk {

    private int idProduk;
    private String kategori;
    private String namaProduk;
    private String jenisKain;
    private String motif;
    private BigDecimal panjang;
    private BigDecimal lebar;
    private BigDecimal tinggiKaret;
    private BigDecimal hargaDasar;
    private int stok;
    private String foto;
    private String deskripsi;

    public int getIdProduk() { return idProduk; }
    public void setIdProduk(int idProduk) { this.idProduk = idProduk; }

    public String getKategori() { return kategori; }
    public void setKategori(String kategori) { this.kategori = kategori; }

    public String getNamaProduk() { return namaProduk; }
    public void setNamaProduk(String namaProduk) { this.namaProduk = namaProduk; }

    public String getJenisKain() { return jenisKain; }
    public void setJenisKain(String jenisKain) { this.jenisKain = jenisKain; }

    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }

    public BigDecimal getPanjang() { return panjang; }
    public void setPanjang(BigDecimal panjang) { this.panjang = panjang; }

    public BigDecimal getLebar() { return lebar; }
    public void setLebar(BigDecimal lebar) { this.lebar = lebar; }

    public BigDecimal getTinggiKaret() { return tinggiKaret; }
    public void setTinggiKaret(BigDecimal tinggiKaret) {
        this.tinggiKaret = tinggiKaret;
    }

    public BigDecimal getHargaDasar() { return hargaDasar; }
    public void setHargaDasar(BigDecimal hargaDasar) {
        this.hargaDasar = hargaDasar;
    }

    public int getStok() { return stok; }
    public void setStok(int stok) { this.stok = stok; }

    public String getFoto() { return foto; }
    public void setFoto(String foto) { this.foto = foto; }

    public String getDeskripsi() { return deskripsi; }
    public void setDeskripsi(String deskripsi) {
        this.deskripsi = deskripsi;
    }

    // Nama kolom disesuaikan dengan tabel PostgreSQL
    private static final String SELECT_COLUMNS =
            "id_produk, kategori_produk, nama_produk, jenis_kain, motif, "
          + "panjang_standar, lebar_standar, tinggi_standar, "
          + "harga_dasar, stok, gambar_produk, deskripsi";

    // READ: Menampilkan semua produk
    public List<Produk> getAll() throws SQLException {

        List<Produk> data = new ArrayList<Produk>();

        String sql = "SELECT " + SELECT_COLUMNS
                + " FROM public.produk ORDER BY id_produk";

        try (Connection c = DBHelper.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                data.add(mapRow(rs));
            }
        }

        return data;
    }

    // SEARCH: Mencari produk
    public List<Produk> search(String keyword) throws SQLException {

        List<Produk> data = new ArrayList<Produk>();

        String sql = "SELECT " + SELECT_COLUMNS
                + " FROM public.produk "
                + "WHERE nama_produk ILIKE ? "
                + "OR kategori_produk::text ILIKE ? "
                + "ORDER BY id_produk";

        try (Connection c = DBHelper.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            String key = "%" + keyword.trim() + "%";

            ps.setString(1, key);
            ps.setString(2, key);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    data.add(mapRow(rs));
                }
            }
        }

        return data;
    }

    // READ: Mengambil produk berdasarkan ID
    public Produk getById(int id) throws SQLException {

        String sql = "SELECT " + SELECT_COLUMNS
                + " FROM public.produk WHERE id_produk = ?";

        try (Connection c = DBHelper.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    // CREATE dan UPDATE
    public boolean save() throws SQLException {

        if (idProduk == 0) {

            String sql = "INSERT INTO public.produk "
                    + "(kategori_produk, nama_produk, jenis_kain, motif, "
                    + "panjang_standar, lebar_standar, tinggi_standar, "
                    + "harga_dasar, stok, gambar_produk, deskripsi) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                    + "RETURNING id_produk";

            try (Connection c = DBHelper.getConnection();
                 PreparedStatement ps = c.prepareStatement(sql)) {

                bindFields(ps, 1);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        idProduk = rs.getInt("id_produk");
                        return true;
                    }
                }
            }

            return false;
        }

        String sql = "UPDATE public.produk SET "
                + "kategori_produk=?, nama_produk=?, jenis_kain=?, motif=?, "
                + "panjang_standar=?, lebar_standar=?, tinggi_standar=?, "
                + "harga_dasar=?, stok=?, gambar_produk=?, deskripsi=? "
                + "WHERE id_produk=?";

        try (Connection c = DBHelper.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            bindFields(ps, 1);
            ps.setInt(12, idProduk);

            return ps.executeUpdate() > 0;
        }
    }

    // Mengisi parameter query
    private void bindFields(PreparedStatement ps, int start)
            throws SQLException {

        // Kolom kategori_produk dan jenis_kain bertipe ENUM
        ps.setObject(start, kategori, Types.OTHER);
        ps.setString(start + 1, namaProduk);
        ps.setObject(start + 2, jenisKain, Types.OTHER);
        ps.setString(start + 3, emptyToNull(motif));

        setInteger(ps, start + 4, panjang);
        setInteger(ps, start + 5, lebar);
        setInteger(ps, start + 6, tinggiKaret);

        ps.setBigDecimal(start + 7, hargaDasar);
        ps.setInt(start + 8, stok);
        ps.setString(start + 9, emptyToNull(foto));
        ps.setString(start + 10, emptyToNull(deskripsi));
    }

    // Mengisi kolom integer PostgreSQL
    private void setInteger(
            PreparedStatement ps, int index, BigDecimal value)
            throws SQLException {

        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value.intValueExact());
        }
    }

    // DELETE
    public boolean delete() throws SQLException {

        String sql = "DELETE FROM public.produk WHERE id_produk = ?";

        try (Connection c = DBHelper.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setInt(1, idProduk);

            return ps.executeUpdate() > 0;
        }
    }

    private static String emptyToNull(String value) {
        return value == null || value.trim().isEmpty()
                ? null : value.trim();
    }

    // Mengubah hasil database menjadi objek Produk
    private static Produk mapRow(ResultSet rs) throws SQLException {

        Produk p = new Produk();

        p.idProduk = rs.getInt("id_produk");
        p.kategori = rs.getString("kategori_produk");
        p.namaProduk = rs.getString("nama_produk");
        p.jenisKain = rs.getString("jenis_kain");
        p.motif = rs.getString("motif");

        p.panjang = rs.getBigDecimal("panjang_standar");
        p.lebar = rs.getBigDecimal("lebar_standar");
        p.tinggiKaret = rs.getBigDecimal("tinggi_standar");

        p.hargaDasar = rs.getBigDecimal("harga_dasar");
        p.stok = rs.getInt("stok");
        p.foto = rs.getString("gambar_produk");
        p.deskripsi = rs.getString("deskripsi");

        return p;
    }
}
