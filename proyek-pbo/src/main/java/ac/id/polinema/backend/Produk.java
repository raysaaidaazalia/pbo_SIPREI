
package ac.id.polinema.backend;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Produk {

    private int idProduk;
    private String kategori;
    private String namaProduk;
    private String jenisKain;
    private String motif;
    private BigDecimal panjang;
    private BigDecimal lebar;
    private BigDecimal tinggiKaret;
    private Integer panjangSarungBantal;
    private Integer lebarSarungBantal;
    private Integer panjangSarungGuling;
    private Integer lebarSarungGuling;
    private BigDecimal hargaDasar;
    private int stok;
    private String foto;
    private String deskripsi;
    private final List<Variasi> variasi = new ArrayList<>();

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

    /** Mengambil panjang standar sarung bantal. */
    public Integer getPanjangSarungBantal() { return panjangSarungBantal; }

    /** Mengambil lebar standar sarung bantal. */
    public Integer getLebarSarungBantal() { return lebarSarungBantal; }

    /** Mengambil panjang standar sarung guling. */
    public Integer getPanjangSarungGuling() { return panjangSarungGuling; }

    /** Mengambil lebar standar sarung guling. */
    public Integer getLebarSarungGuling() { return lebarSarungGuling; }

    /** Mengambil daftar variasi ukuran produk. */
    public List<Variasi> getVariasi() {
        return java.util.Collections.unmodifiableList(variasi);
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

    // READ: Menampilkan semua produk
    public List<Produk> getAll() throws SQLException {
        return getAllForPemesanan();
    }

    /** Mengambil produk dan variasinya untuk form pemesanan pada skema database terbaru. */
    public List<Produk> getAllForPemesanan() throws SQLException {
        Map<Integer, Produk> produkById = new LinkedHashMap<>();
        String sqlProduk = "SELECT id_produk, kategori_produk, nama_produk, jenis_kain, motif, "
                + "tinggi_standar, panjang_sarung_bantal_standar, lebar_sarung_bantal_standar, "
                + "panjang_sarung_guling_standar, lebar_sarung_guling_standar, "
                + "harga_dasar, stok, gambar_produk, deskripsi "
                + "FROM public.produk ORDER BY id_produk";
        try (Connection connection = DBHelper.getConnection();
                PreparedStatement statement = connection.prepareStatement(sqlProduk);
                ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                Produk produk = new Produk();
                produk.idProduk = result.getInt("id_produk");
                produk.kategori = result.getString("kategori_produk");
                produk.namaProduk = result.getString("nama_produk");
                produk.jenisKain = result.getString("jenis_kain");
                produk.motif = result.getString("motif");
                produk.tinggiKaret = result.getBigDecimal("tinggi_standar");
                produk.panjangSarungBantal = nullableInteger(result, "panjang_sarung_bantal_standar");
                produk.lebarSarungBantal = nullableInteger(result, "lebar_sarung_bantal_standar");
                produk.panjangSarungGuling = nullableInteger(result, "panjang_sarung_guling_standar");
                produk.lebarSarungGuling = nullableInteger(result, "lebar_sarung_guling_standar");
                produk.hargaDasar = result.getBigDecimal("harga_dasar");
                produk.stok = result.getInt("stok");
                produk.foto = result.getString("gambar_produk");
                produk.deskripsi = result.getString("deskripsi");
                produkById.put(produk.idProduk, produk);
            }
        }

        String sqlVariasi = "SELECT id_produk, jenis_variasi, panjang_kasur, lebar_kasur, "
                + "panjang_bedcover, lebar_bedcover, isi_sarung, harga "
                + "FROM public.produk_variasi "
                + "ORDER BY id_produk, jenis_variasi, panjang_kasur, lebar_kasur";
        try (Connection connection = DBHelper.getConnection();
                PreparedStatement statement = connection.prepareStatement(sqlVariasi);
                ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                Produk produk = produkById.get(result.getInt("id_produk"));
                if (produk != null) {
                    produk.variasi.add(new Variasi(result));
                    if (produk.panjang == null) {
                        produk.panjang = BigDecimal.valueOf(produk.variasi.get(0).getPanjangKasur());
                        produk.lebar = BigDecimal.valueOf(produk.variasi.get(0).getLebarKasur());
                    }
                }
            }
        }
        return new ArrayList<>(produkById.values());
    }

    private static Integer nullableInteger(ResultSet result, String column) throws SQLException {
        int value = result.getInt(column);
        return result.wasNull() ? null : value;
    }

    /** Ukuran dan harga yang tersedia pada tabel produk_variasi. */
    public static final class Variasi {
        private final String jenis;
        private final int panjangKasur;
        private final int lebarKasur;
        private final Integer panjangBedcover;
        private final Integer lebarBedcover;
        private final Integer isiSarung;
        private final BigDecimal harga;

        private Variasi(ResultSet result) throws SQLException {
            jenis = result.getString("jenis_variasi");
            panjangKasur = result.getInt("panjang_kasur");
            lebarKasur = result.getInt("lebar_kasur");
            panjangBedcover = integerAtauNull(result, "panjang_bedcover");
            lebarBedcover = integerAtauNull(result, "lebar_bedcover");
            isiSarung = integerAtauNull(result, "isi_sarung");
            harga = result.getBigDecimal("harga");
        }

        private static Integer integerAtauNull(ResultSet result, String kolom) throws SQLException {
            int nilai = result.getInt(kolom);
            return result.wasNull() ? null : nilai;
        }

        /** Mengambil jenis variasi. */
        public String getJenis() {
            return jenis;
        }

        /** Mengambil panjang kasur pada variasi. */
        public int getPanjangKasur() {
            return panjangKasur;
        }

        /** Mengambil lebar kasur pada variasi. */
        public int getLebarKasur() {
            return lebarKasur;
        }

        /** Mengambil panjang bed cover jika variasi memilikinya. */
        public Integer getPanjangBedcover() {
            return panjangBedcover;
        }

        /** Mengambil lebar bed cover jika variasi memilikinya. */
        public Integer getLebarBedcover() {
            return lebarBedcover;
        }

        /** Mengambil jumlah sarung pada variasi jika tersedia. */
        public Integer getIsiSarung() {
            return isiSarung;
        }

        /** Mengambil harga variasi. */
        public BigDecimal getHarga() {
            return harga;
        }
    }

    // SEARCH: Mencari produk
    public List<Produk> search(String keyword) throws SQLException {
        String kataKunci = keyword.trim().toLowerCase(java.util.Locale.ROOT);
        List<Produk> hasil = new ArrayList<>();
        for (Produk produk : getAllForPemesanan()) {
            if (produk.namaProduk.toLowerCase(java.util.Locale.ROOT).contains(kataKunci)
                    || produk.kategori.toLowerCase(java.util.Locale.ROOT).contains(kataKunci)) {
                hasil.add(produk);
            }
        }
        return hasil;
    }

    // READ: Mengambil produk berdasarkan ID
    public Produk getById(int id) throws SQLException {
        for (Produk produk : getAllForPemesanan()) {
            if (produk.idProduk == id) {
                return produk;
            }
        }
        return null;
    }

    // CREATE dan UPDATE
    public boolean save() throws SQLException {

        if (idProduk == 0) {

            String sql = "INSERT INTO public.produk "
                    + "(kategori_produk, nama_produk, jenis_kain, motif, "
                    + "tinggi_standar, "
                    + "harga_dasar, stok, gambar_produk, deskripsi) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) "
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
                + "tinggi_standar=?, "
                + "harga_dasar=?, stok=?, gambar_produk=?, deskripsi=? "
                + "WHERE id_produk=?";

        try (Connection c = DBHelper.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            bindFields(ps, 1);
            ps.setInt(10, idProduk);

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

        setInteger(ps, start + 4, tinggiKaret);

        ps.setBigDecimal(start + 5, hargaDasar);
        ps.setInt(start + 6, stok);
        ps.setString(start + 7, emptyToNull(foto));
        ps.setString(start + 8, emptyToNull(deskripsi));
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

}
