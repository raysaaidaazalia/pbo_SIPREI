package ac.id.polinema.backend;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Data satu pesanan (pemesan, alamat, pengiriman, dan item-item produk) beserta penyimpanannya.
 * Harga belum diisi saat pesanan dibuat; tagihan ditetapkan admin saat verifikasi.
 * Contoh: {@code new Pesanan.Crud().simpan(pesanan)}.
 *
 * STRUKTUR KELAS:
 *   Pesanan          → objek data: id_user, alamat, metode, daftar item
 *   Pesanan.Item     → satu baris produk: ukuran, jumlah, sarung
 *   Pesanan.Metode   → enum kurir: INSTANT_GOJEK, EKSPEDISI_JNE, EKSPEDISI_JNT
 *   Pesanan.TipeUkuran → enum STANDAR (dari variasi produk) atau CUSTOM (diketik pelanggan)
 *   Pesanan.Crud     → operasi database: simpan() dengan transaksi
 */
public final class Pesanan {
    private long idUser;
    private String alamat;
    private String catatanAlamat;
    private Metode metode;
    private final List<Item> items = new ArrayList<>();

    public long getIdUser() {
        return idUser;
    }

    public void setIdUser(long idUser) {
        this.idUser = idUser;
    }

    public String getAlamat() {
        return alamat;
    }

    public void setAlamat(String alamat) {
        this.alamat = alamat;
    }

    public String getCatatanAlamat() {
        return catatanAlamat;
    }

    public void setCatatanAlamat(String catatanAlamat) {
        this.catatanAlamat = catatanAlamat;
    }

    public Metode getMetode() {
        return metode;
    }

    public void setMetode(Metode metode) {
        this.metode = metode;
    }

    /** Mengembalikan item pertama untuk kompatibilitas dengan pemesanan satu produk. */
    public Item getItem() {
        return items.isEmpty() ? null : items.get(0);
    }

    /** Mengganti daftar item dengan satu item, atau mengosongkannya jika null. */
    public void setItem(Item item) {
        items.clear();
        if (item != null) {
            items.add(item);
        }
    }

    /** Mengembalikan item pesanan sebagai daftar yang tidak dapat diubah. */
    public List<Item> getItems() {
        return Collections.unmodifiableList(items);
    }

    /** Menambahkan satu item produk ke pesanan. */
    public void addItem(Item item) {
        if (item == null) {
            throw new IllegalArgumentException("Item pesanan tidak boleh kosong.");
        }
        items.add(item);
    }

    /** Metode pengiriman, sama dengan tipe enum metode_pengiriman_enum di database. */
    public enum Metode {
        /** Kurir instan Gojek. */
        INSTANT_GOJEK("Instant Gojek"),
        /** Ekspedisi JNE. */
        EKSPEDISI_JNE("Ekspedisi JNE"),
        /** Ekspedisi JNT. */
        EKSPEDISI_JNT("Ekspedisi J&T");

        private final String label;

        Metode(String label) {
            this.label = label;
        }

        /** Teks yang tampil di form. */
        @Override
        public String toString() {
            return label;
        }
    }

    /** Tipe ukuran, sama dengan tipe enum tipe_ukuran_enum di database. */
    public enum TipeUkuran {
        /** Memakai ukuran standar produk. */
        STANDAR("Standar"),
        /** Ukuran ditentukan pelanggan. */
        CUSTOM("Custom");

        private final String label;

        TipeUkuran(String label) {
            this.label = label;
        }

        /** Teks yang tampil di form. */
        @Override
        public String toString() {
            return label;
        }
    }

    /** Produk yang dipesan (satu baris tabel detail_pesanan). */
    public static final class Item {
        private final int idProduk;
        private final TipeUkuran tipe;
        private final int jumlah;
        private int panjang;
        private int lebar;
        private Integer tinggi;
        private int jumlahSetTambahan;
        private Integer panjangSarungBantal;
        private Integer lebarSarungBantal;
        private Integer panjangSarungGuling;
        private Integer lebarSarungGuling;
        private String catatan;

        /** Membuat item untuk produk, tipe ukuran, dan jumlah tertentu. */
        public Item(int idProduk, TipeUkuran tipe, int jumlah) {
            this.idProduk = idProduk;
            this.tipe = tipe;
            this.jumlah = jumlah;
        }

        /** Mengisi ukuran dalam cm; tinggi karet boleh null jika produk bukan sprei. */
        public void setUkuran(int panjangCm, int lebarCm, Integer tinggiCm) {
            panjang = panjangCm;
            lebar = lebarCm;
            tinggi = tinggiCm;
        }

        /** Mengisi jumlah set sarung tambahan. */
        public void setJumlahSetTambahan(int jumlah) {
            jumlahSetTambahan = jumlah;
        }

        /** Menyimpan snapshot ukuran sarung bantal dan guling dari produk. */
        public void setUkuranSarung(Integer panjangBantal, Integer lebarBantal,
                Integer panjangGuling, Integer lebarGuling) {
            panjangSarungBantal = panjangBantal;
            lebarSarungBantal = lebarBantal;
            panjangSarungGuling = panjangGuling;
            lebarSarungGuling = lebarGuling;
        }

        public void setCatatan(String catatan) {
            this.catatan = catatan;
        }


        public int getIdProduk() {
            return idProduk;
        }

        public TipeUkuran getTipe() {
            return tipe;
        }

        public int getJumlah() {
            return jumlah;
        }

        public int getPanjang() {
            return panjang;
        }

        public int getLebar() {
            return lebar;
        }

        public Integer getTinggi() {
            return tinggi;
        }

        public int getJumlahSetTambahan() {
            return jumlahSetTambahan;
        }

        public Integer getPanjangSarungBantal() {
            return panjangSarungBantal;
        }

        public Integer getLebarSarungBantal() {
            return lebarSarungBantal;
        }

        public Integer getPanjangSarungGuling() {
            return panjangSarungGuling;
        }

        public Integer getLebarSarungGuling() {
            return lebarSarungGuling;
        }

        public String getCatatan() {
            return catatan;
        }
    }

    /** Menyimpan pesanan baru ke tabel pesanan dan detail_pesanan. */
    public static final class Crud {
        // SQL INSERT header pesanan; RETURNING id_pesanan dipakai untuk foreign key detail
        private static final String INSERT_PESANAN = "INSERT INTO public.pesanan (id_user, alamat_pengiriman, "
                + "catatan_alamat, metode_pengiriman) VALUES (?, ?, ?, CAST(? AS metode_pengiriman_enum)) "
                + "RETURNING id_pesanan";
        // SQL INSERT satu item produk; RETURNING id_detail dipakai untuk menyimpan ukuran sarung
        private static final String INSERT_DETAIL = "INSERT INTO public.detail_pesanan (id_pesanan, id_produk, "
                + "tipe_ukuran, jumlah, panjang, lebar, tinggi, catatan_pesanan, jumlah_set_tambahan) "
                + "VALUES (?, ?, CAST(? AS tipe_ukuran_enum), ?, ?, ?, ?, ?, ?) RETURNING id_detail";
        // SQL INSERT ukuran sarung (bantal/guling) sebagai tabel terpisah
        private static final String INSERT_DETAIL_TAMBAHAN = "INSERT INTO public.detail_pesanan_tambahan "
                + "(id_detail, jenis_sarung, panjang, lebar) VALUES (?, ?, ?, ?)";
        // SQL UPDATE nomor invoice: format INV-YYYYMMDD-0001 menggunakan fungsi PostgreSQL
        private static final String UPDATE_INVOICE = "UPDATE public.pesanan SET no_invoice = 'INV-' "
                + "|| to_char(tanggal_pesan, 'YYYYMMDD') || '-' || lpad(id_pesanan::text, 4, '0') "
                + "WHERE id_pesanan = ? RETURNING no_invoice";

        /**
         * Menyimpan pesanan dan itemnya dalam satu transaksi; jika salah satu gagal, semuanya dibatalkan.
         * Status awal pesanan MENUNGGU_VERIFIKASI (nilai default kolom). Hasilnya nomor invoice.
         *
         * ALUR TRANSAKSI:
         *   1. setAutoCommit(false) → mulai transaksi manual
         *   2. simpanPesanan()      → INSERT ke tabel pesanan, dapat id_pesanan
         *   3. simpanItem() x N    → INSERT ke detail_pesanan (+ sarung jika ada)
         *   4. buatInvoice()       → UPDATE nomor invoice berdasarkan tanggal + id
         *   5. commit()            → semua tersimpan sekaligus
         *   6. rollback()          → jika ada error, semua dibatalkan
         */
        public String simpan(Pesanan pesanan) throws SQLException {
            // Validasi: pesanan tidak boleh kosong sebelum ke database
            if (pesanan.getItems().isEmpty()) {
                throw new IllegalArgumentException("Pesanan harus memiliki minimal satu item.");
            }
            try (Connection connection = DBHelper.getConnection()) {
                // Mulai transaksi manual agar semua INSERT berhasil atau semua dibatalkan
                connection.setAutoCommit(false);
                try {
                    // Langkah 1: simpan header pesanan, dapat id_pesanan dari database
                    int idPesanan = simpanPesanan(connection, pesanan);

                    // Langkah 2: simpan setiap item (produk, ukuran, sarung)
                    for (Item item : pesanan.getItems()) {
                        simpanItem(connection, idPesanan, item);
                    }

                    // Langkah 3: buat nomor invoice (format: INV-YYYYMMDD-XXXX)
                    String invoice = buatInvoice(connection, idPesanan);

                    // Semua berhasil → simpan permanen ke database
                    connection.commit();
                    return invoice;
                } catch (SQLException exception) {
                    // Ada kegagalan → batalkan semua INSERT dalam transaksi ini
                    connection.rollback();
                    throw exception;
                }
            }
        }

        // INSERT header pesanan → kembalikan id_pesanan yang digenerate database
        private static int simpanPesanan(Connection connection, Pesanan pesanan) throws SQLException {
            List<Object> params = new ArrayList<>();
            params.add(pesanan.getIdUser());
            params.add(pesanan.getAlamat());
            params.add(pesanan.getCatatanAlamat());
            // metode dikirim sebagai String, di-cast ke enum di SQL: CAST(? AS metode_pengiriman_enum)
            params.add(pesanan.getMetode().name());
            try (PreparedStatement statement = connection.prepareStatement(INSERT_PESANAN)) {
                isiParameter(statement, params);
                try (ResultSet result = statement.executeQuery()) {
                    result.next();
                    return result.getInt(1); // id_pesanan dari RETURNING
                }
            }
        }

        // INSERT satu baris detail_pesanan, lalu simpan ukuran sarung jika ada
        private static void simpanItem(Connection connection, int idPesanan, Item item) throws SQLException {
            List<Object> params = new ArrayList<>();
            params.add(idPesanan);
            params.add(item.getIdProduk());
            // tipe_ukuran dikirim sebagai String, di-cast ke enum: CAST(? AS tipe_ukuran_enum)
            params.add(item.getTipe().name());
            params.add(item.getJumlah());
            params.add(item.getPanjang());
            params.add(item.getLebar());
            params.add(item.getTinggi());        // boleh null jika bukan sprei
            params.add(item.getCatatan());
            params.add(item.getJumlahSetTambahan());
            try (PreparedStatement statement = connection.prepareStatement(INSERT_DETAIL)) {
                isiParameter(statement, params);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        throw new SQLException("Detail pesanan tidak berhasil disimpan.");
                    }
                    int idDetail = result.getInt("id_detail");
                    // Simpan ukuran sarung bantal dan guling (opsional, hanya jika produk punya sarung)
                    simpanUkuranTambahan(connection, idDetail, "BANTAL",
                            item.getPanjangSarungBantal(), item.getLebarSarungBantal());
                    simpanUkuranTambahan(connection, idDetail, "GULING",
                            item.getPanjangSarungGuling(), item.getLebarSarungGuling());
                }
            }
        }

        // INSERT ke detail_pesanan_tambahan; dilewati jika panjang/lebar null (produk tanpa sarung)
        private static void simpanUkuranTambahan(Connection connection, int idDetail,
                String jenisSarung, Integer panjang, Integer lebar) throws SQLException {
            if (panjang == null || lebar == null) {
                return;
            }
            try (PreparedStatement statement = connection.prepareStatement(INSERT_DETAIL_TAMBAHAN)) {
                statement.setInt(1, idDetail);
                statement.setString(2, jenisSarung);
                statement.setInt(3, panjang);
                statement.setInt(4, lebar);
                statement.executeUpdate();
            }
        }

        // UPDATE no_invoice: format INV-YYYYMMDD-0001; dikerjakan SETELAH semua item tersimpan
        private static String buatInvoice(Connection connection, int idPesanan) throws SQLException {
            try (PreparedStatement statement = connection.prepareStatement(UPDATE_INVOICE)) {
                statement.setInt(1, idPesanan);
                try (ResultSet result = statement.executeQuery()) {
                    result.next();
                    return result.getString(1); // contoh: INV-20241210-0003
                }
            }
        }

        private static void isiParameter(PreparedStatement statement, List<Object> params) throws SQLException {
            for (int i = 0; i < params.size(); i++) {
                statement.setObject(i + 1, params.get(i));
            }
        }
    }
}