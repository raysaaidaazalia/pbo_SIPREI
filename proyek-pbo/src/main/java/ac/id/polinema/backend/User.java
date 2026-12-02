package ac.id.polinema.backend;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;

public class User {
    private int idUser;
    private String nama;
    private String email;
    private String password;
    private String noHp;
    private String role; // "CUSTOMER" atau "ADMIN" (enum role_user di database)
    private LocalDateTime createdAt; // diisi otomatis oleh database
    private String alamatPengiriman;

    // "user" adalah kata khusus di PostgreSQL, jadi nama tabel diberi tanda kutip
    private static final String SELECT_DASAR = "SELECT id_user, nama, email, password, no_hp, role::text AS role, "
            + "       created_at, alamat_pengiriman "
            + "FROM \"user\" ";

    public User() {
    }

    public User(String nama, String email, String password, String noHp,
            String role, String alamatPengiriman) {
        this.nama = nama;
        this.email = email;
        this.password = password;
        this.noHp = noHp;
        this.role = role;
        this.alamatPengiriman = alamatPengiriman;
    }

    public int getIdUser() {
        return idUser;
    }

    public void setIdUser(int idUser) {
        this.idUser = idUser;
    }

    public String getNama() {
        return nama;
    }

    public void setNama(String nama) {
        this.nama = nama;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getNoHp() {
        return noHp;
    }

    public void setNoHp(String noHp) {
        this.noHp = noHp;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getAlamatPengiriman() {
        return alamatPengiriman;
    }

    public void setAlamatPengiriman(String alamatPengiriman) {
        this.alamatPengiriman = alamatPengiriman;
    }

    // Mengubah satu baris hasil query menjadi objek User
    private static User dariBaris(ResultSet rs) throws SQLException {
        User u = new User();
        u.setIdUser(rs.getInt("id_user"));
        u.setNama(rs.getString("nama"));
        u.setEmail(rs.getString("email"));
        u.setPassword(rs.getString("password"));
        u.setNoHp(rs.getString("no_hp"));
        u.setRole(rs.getString("role"));
        u.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        u.setAlamatPengiriman(rs.getString("alamat_pengiriman"));
        return u;
    }

    public User getById(int id) {
        User user = new User();
        String sql = SELECT_DASAR + "WHERE id_user = ?";
        try (Connection c = DBHelper.getConnection();
                PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    user = dariBaris(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return user;
    }

    // Mengambil user berdasarkan email. Jika tidak ditemukan, id objek bernilai 0.
    public User getByEmail(String email) {
        User user = new User();
        String sql = SELECT_DASAR + "WHERE LOWER(email) = LOWER(?)";
        try (Connection c = DBHelper.getConnection();
                PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    user = dariBaris(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return user;
    }

    public ArrayList<User> getAll() {
        ArrayList<User> list = new ArrayList<>();
        String sql = SELECT_DASAR + "ORDER BY id_user";
        try (Connection c = DBHelper.getConnection();
                PreparedStatement ps = c.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(dariBaris(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    public ArrayList<User> search(String keyword) {
        ArrayList<User> list = new ArrayList<>();
        String sql = SELECT_DASAR
                + "WHERE nama ILIKE ? OR email ILIKE ? OR no_hp ILIKE ? "
                + "ORDER BY id_user";
        try (Connection c = DBHelper.getConnection();
                PreparedStatement ps = c.prepareStatement(sql)) {
            String pola = "%" + keyword + "%";
            ps.setString(1, pola);
            ps.setString(2, pola);
            ps.setString(3, pola);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(dariBaris(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    // Insert jika belum ada di database (id = 0), update jika sudah ada.
    // CAST(? AS role_user) dibutuhkan karena kolom role bertipe enum PostgreSQL.
    public void save() {
        if (getById(idUser).getIdUser() == 0) {
            String sql = "INSERT INTO \"user\" "
                    + "(nama, email, password, no_hp, role, alamat_pengiriman) "
                    + "VALUES (?, ?, ?, ?, CAST(? AS role_user), ?)";
            this.idUser = DBHelper.insertQueryGetId(sql,
                    nama, email, password, noHp, role, alamatPengiriman);
        } else {
            String sql = "UPDATE \"user\" SET nama = ?, email = ?, password = ?, "
                    + "no_hp = ?, role = CAST(? AS role_user), alamat_pengiriman = ? "
                    + "WHERE id_user = ?";
            DBHelper.executeQuery(sql,
                    nama, email, password, noHp, role, alamatPengiriman, idUser);
        }
    }

    public void delete() {
        String sql = "DELETE FROM \"user\" WHERE id_user = ?";
        DBHelper.executeQuery(sql, idUser);
    }

    // Dipakai form login. Jika email/kata sandi salah, id objek yang dikembalikan
    // bernilai 0.
    // CATATAN: saat ini kata sandi dibandingkan apa adanya. Jika kolom password di
    // database berisi hash (misalnya bcrypt), bagian pengecekan ini perlu diganti.
    public User login(String email, String password) {
        User user = getByEmail(email);
        if (user.getIdUser() != 0 && user.getPassword().equals(password)) {
            return user;
        }
        return new User();
    }

    @Override
    public String toString() {
        return nama;
    }
}
