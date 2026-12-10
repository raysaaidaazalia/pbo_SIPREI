package ac.id.polinema.backend;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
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
    private BigDecimal tambahanSetSarungHarga;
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

    /** Mengambil harga tambahan satu set sarung. */
    public BigDecimal getTambahanSetSarungHarga() { return tambahanSetSarungHarga; }

    /** Mengambil daftar variasi ukuran produk. */
    public List<Variasi> getVariasi() {
        return java.util.Collections.unmodifiableList(variasi);
    }

    /** Menambah satu variasi (SPREI, BED_COVER, atau PAKET) yang akan disimpan. */
    public void tambahVariasi(Variasi v) { variasi.add(v); }

    public void setTambahanSetSarungHarga(BigDecimal harga) { this.tambahanSetSarungHarga = harga; }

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
        String sqlProduk = "SELECT p.id_produk, p.nama_produk, k.kategori_utama AS kategori_produk, "
                + "p.jenis_kain, p.motif, p.tinggi_standar, p.panjang_sarung_bantal_standar, "
                + "p.lebar_sarung_bantal_standar, p.panjang_sarung_guling_standar, "
                + "p.lebar_sarung_guling_standar, p.harga_set_sarung, p.tambahan_set_sarung_harga, "
                + "p.gambar_produk, p.deskripsi FROM public.v_produk p "
                + "LEFT JOIN public.v_produk_kategori_utama k ON k.id_produk = p.id_produk "
                + "ORDER BY p.id_produk";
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
                produk.hargaDasar = result.getBigDecimal("harga_set_sarung");
                produk.tambahanSetSarungHarga = result.getBigDecimal("tambahan_set_sarung_harga");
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

        for (Produk produk : produkById.values()) {
            if (produk.hargaDasar != null) {
                Integer panjang = produk.panjangSarungBantal != null
                        ? produk.panjangSarungBantal : produk.panjangSarungGuling;
                Integer lebar = produk.lebarSarungBantal != null
                        ? produk.lebarSarungBantal : produk.lebarSarungGuling;
                if (panjang != null && lebar != null) {
                    produk.variasi.add(new Variasi("SARUNG_BANTAL_GULING", panjang, lebar,
                            null, null, null, produk.hargaDasar));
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
            this(result.getString("jenis_variasi"), result.getInt("panjang_kasur"),
                    result.getInt("lebar_kasur"), integerAtauNull(result, "panjang_bedcover"),
                    integerAtauNull(result, "lebar_bedcover"), integerAtauNull(result, "isi_sarung"),
                    result.getBigDecimal("harga"));
        }

        public Variasi(String jenis, int panjangKasur, int lebarKasur, Integer panjangBedcover,
                Integer lebarBedcover, Integer isiSarung, BigDecimal harga) {
            this.jenis = jenis;
            this.panjangKasur = panjangKasur;
            this.lebarKasur = lebarKasur;
            this.panjangBedcover = panjangBedcover;
            this.lebarBedcover = lebarBedcover;
            this.isiSarung = isiSarung;
            this.harga = harga;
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
            String kategoriProduk = produk.kategori == null ? "" : produk.kategori;
            if (produk.namaProduk.toLowerCase(java.util.Locale.ROOT).contains(kataKunci)
                    || kategoriProduk.toLowerCase(java.util.Locale.ROOT).contains(kataKunci)) {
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

    // // VALIDASI: cek apakah nama produk sudah dipakai produk lain
    // // idKecuali = id produk yang sedang diedit (0 jika produk baru)
    // public boolean namaSudahAda(String nama, int idKecuali) throws SQLException {
    //     String sql = "SELECT 1 FROM public.produk "
    //             + "WHERE LOWER(TRIM(nama_produk)) = LOWER(TRIM(?)) AND id_produk <> ?";
    //     try (Connection c = DBHelper.getConnection();
    //             PreparedStatement ps = c.prepareStatement(sql)) {
    //         ps.setString(1, nama);
    //         ps.setInt(2, idKecuali);
    //         try (ResultSet rs = ps.executeQuery()) {
    //             return rs.next();
    //         }
    //     }
    // }

    // CREATE dan UPDATE: produk, variasi, dan ukuran sarung disimpan dalam satu transaksi
    public boolean save() throws SQLException {
        try (Connection c = DBHelper.getConnection()) {
            c.setAutoCommit(false);
            try {
                if (!simpanProduk(c)) {
                    c.rollback();
                    return false;
                }
                simpanVariasi(c);
                simpanSarung(c);
                c.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    // INSERT jika idProduk == 0, selain itu UPDATE. Keduanya mengembalikan id_produk.
    private boolean simpanProduk(Connection c) throws SQLException {
        boolean baru = idProduk == 0;
        String sql = baru
                ? "INSERT INTO public.produk (nama_produk, jenis_kain, motif, tinggi_standar, gambar_produk, "
                + "deskripsi, tambahan_set_sarung_harga, harga_set_sarung) "
                + "VALUES (?, CAST(? AS public.jenis_kain_enum), ?, ?, ?, ?, ?, ?) RETURNING id_produk"
                : "UPDATE public.produk SET nama_produk=?, jenis_kain=CAST(? AS public.jenis_kain_enum), "
                + "motif=?, tinggi_standar=?, gambar_produk=?, deskripsi=?, tambahan_set_sarung_harga=?, "
                + "harga_set_sarung=? WHERE id_produk=? RETURNING id_produk";
        Object[] nilai = {namaProduk, jenisKain, emptyToNull(motif),
            tinggiKaret == null ? null : tinggiKaret.intValueExact(), emptyToNull(foto), emptyToNull(deskripsi),
            tambahanSetSarungHarga == null ? BigDecimal.ZERO : tambahanSetSarungHarga, hargaDasar, idProduk};
        try (PreparedStatement ps = siapkan(c, sql, baru ? Arrays.copyOf(nilai, 8) : nilai);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                idProduk = rs.getInt(1);
                return true;
            }
        }
        return false;
    }

    // Hapus variasi lama, lalu isi ulang dari daftar variasi
    private void simpanVariasi(Connection c) throws SQLException {
        kosongkan(c, "produk_variasi");
        String sql = "INSERT INTO public.produk_variasi (id_produk, jenis_variasi, panjang_kasur, lebar_kasur, "
                + "panjang_bedcover, lebar_bedcover, isi_sarung, harga) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        for (Variasi v : variasi) {
            if ("SARUNG_BANTAL_GULING".equals(v.getJenis())) {
                continue; // sarung disimpan di tabel lain
            }
            try (PreparedStatement ps = siapkan(c, sql, idProduk, v.getJenis(), v.getPanjangKasur(),
                    v.getLebarKasur(), v.getPanjangBedcover(), v.getLebarBedcover(), v.getIsiSarung(),
                    v.getHarga())) {
                ps.executeUpdate();
            }
        }
    }

    // Sarung bantal & guling hanya disimpan jika produk menjual sarung (hargaDasar terisi)
    private void simpanSarung(Connection c) throws SQLException {
        kosongkan(c, "produk_ukuran_sarung");
        if (hargaDasar == null) {
            return;
        }
        String sql = "INSERT INTO public.produk_ukuran_sarung (id_produk, jenis_sarung, panjang, lebar) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = siapkan(c, sql, idProduk, "BANTAL",
                atau(panjangSarungBantal, 50), atau(lebarSarungBantal, 70))) {
            ps.executeUpdate();
        }
        try (PreparedStatement ps = siapkan(c, sql, idProduk, "GULING",
                atau(panjangSarungGuling, 75), atau(lebarSarungGuling, 100))) {
            ps.executeUpdate();
        }
    }

    private void kosongkan(Connection c, String tabel) throws SQLException {
        try (PreparedStatement ps = siapkan(c, "DELETE FROM public." + tabel + " WHERE id_produk = ?", idProduk)) {
            ps.executeUpdate();
        }
    }

    private static PreparedStatement siapkan(Connection c, String sql, Object... nilai) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        for (int i = 0; i < nilai.length; i++) {
            ps.setObject(i + 1, nilai[i]);
        }
        return ps;
    }

    private static int atau(Integer nilai, int bawaan) {
        return nilai == null ? bawaan : nilai;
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