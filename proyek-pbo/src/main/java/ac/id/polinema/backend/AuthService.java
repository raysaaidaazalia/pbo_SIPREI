package ac.id.polinema.backend;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Pendaftaran akun pelanggan serta login customer dan admin. */
public final class AuthService {
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 150;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final int PHONE_PARAMETER = 3;
    private static final int PASSWORD_PARAMETER = 4;
    private static final int ROLE_PARAMETER = 5;
    private static final int ITERATIONS = 600_000;
    private static final String HASH_FORMAT = "pbkdf2-sha256-600000";
    private static final int HASH_PARTS = 3;
    private static final String LOGIN_FAILED = "Email atau kata sandi salah.";
    private static final String ROLE_CUSTOMER = "CUSTOMER";
    private static final String ROLE_ADMIN = "ADMIN";
    private static final long ADMIN_BOOTSTRAP_LOCK = 718293L;
    private final SecureRandom random = new SecureRandom();

    /** Menyimpan akun pelanggan setelah data pendaftaran divalidasi. */
    public void register(String name, String email, String phone, char[] password, char[] confirmation)
            throws SQLException {
        save(name, email, phone, password, confirmation, ROLE_CUSTOMER);
    }

    /**
     * Menyimpan akun admin setelah kredensial admin yang sudah aktif diverifikasi.
     */
    public void registerAdmin(String name, String email, String phone, char[] password,
            char[] confirmation, String activeAdminEmail, char[] activeAdminPassword) throws SQLException {
        login(activeAdminEmail, activeAdminPassword, ROLE_ADMIN,
                "Kredensial admin aktif salah atau bukan akun admin.");
        save(name, email, phone, password, confirmation, ROLE_ADMIN);
    }

    /**
     * Membuat admin pertama saja. Kunci transaksi mencegah dua proses bootstrap
     * membuat akun pertama secara bersamaan.
     */
    public void bootstrapAdmin(String name, String email, String phone, char[] password, char[] confirmation)
            throws SQLException {
        try (Connection connection = DBHelper.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement lock = connection.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
                lock.setLong(1, ADMIN_BOOTSTRAP_LOCK);
                lock.executeQuery().close();
            }
            if (hasAdmin(connection)) {
                throw new IllegalStateException("Akun admin sudah ada; bootstrap hanya boleh dijalankan sekali.");
            }
            save(connection, name, email, phone, password, confirmation, ROLE_ADMIN);
            connection.commit();
        } catch (SQLException exception) {
            if ("23505".equals(exception.getSQLState())) {
                throw new IllegalArgumentException("Email sudah terdaftar.", exception);
            }
            throw exception;
        }
    }

    private static boolean hasAdmin(Connection connection) throws SQLException {
        String sql = "SELECT EXISTS (SELECT 1 FROM public.\"user\" WHERE role = CAST(? AS role_user))";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, ROLE_ADMIN);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getBoolean(1);
            }
        }
    }

    private void save(String name, String email, String phone, char[] password, char[] confirmation,
            String role) throws SQLException {
        try (Connection connection = DBHelper.getConnection()) {
            save(connection, name, email, phone, password, confirmation, role);
        } catch (SQLException exception) {
            if ("23505".equals(exception.getSQLState())) {
                throw new IllegalArgumentException("Email sudah terdaftar.", exception);
            }
            throw exception;
        }
    }

    private void save(Connection connection, String name, String email, String phone, char[] password,
            char[] confirmation, String role) throws SQLException {
        String normalizedName = name.trim();
        String normalizedPhone = phone.trim();
        String normalizedEmail = normalizeEmail(email);
        if (normalizedName.isEmpty() || normalizedName.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Isi nama lengkap, maksimal 100 karakter.");
        }
        if (!normalizedPhone.matches("\\+?[0-9]{8,16}")) {
            throw new IllegalArgumentException("Masukkan nomor HP yang valid.");
        }
        if (password.length < MIN_PASSWORD_LENGTH || password.length > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Gunakan kata sandi 8 sampai 128 karakter.");
        }
        if (!Arrays.equals(password, confirmation)) {
            throw new IllegalArgumentException("Konfirmasi kata sandi tidak cocok.");
        }

        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        byte[] hash = hash(password, salt);
        String sql = "INSERT INTO public.\"user\" (nama, email, no_hp, password, role) "
                + "VALUES (?, ?, ?, ?, CAST(? AS role_user))";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, normalizedName);
            statement.setString(2, normalizedEmail);
            statement.setString(PHONE_PARAMETER, normalizedPhone);
            Base64.Encoder encoder = Base64.getEncoder();
            statement.setString(PASSWORD_PARAMETER, HASH_FORMAT + "$" + encoder.encodeToString(salt)
                    + "$" + encoder.encodeToString(hash));
            statement.setString(ROLE_PARAMETER, role);
            statement.executeUpdate();
        } finally {
            Arrays.fill(hash, (byte) 0);
        }
    }

    /** Login untuk pelanggan; akun dengan role selain CUSTOMER ditolak. */
    public User loginCustomer(String email, char[] password) throws SQLException {
        return login(email, password, ROLE_CUSTOMER,
                "Akun ini bukan akun customer. Gunakan halaman Login Admin.");
    }

    /** Login untuk admin; akun dengan role selain ADMIN ditolak. */
    public User loginAdmin(String email, char[] password) throws SQLException {
        return login(email, password, ROLE_ADMIN,
                "Akun ini bukan akun admin. Gunakan halaman Login Customer.");
    }

    /** Login umum untuk antarmuka yang mengarahkan akun berdasarkan rolenya. */
    public User login(String email, char[] password) throws SQLException {
        return login(email, password, null, null);
    }

    /**
     * Memeriksa email, kata sandi, dan role, lalu mengembalikan data akun yang
     * berhasil masuk. Role baru dicek setelah kata sandi benar, sehingga pesan
     * salah role tidak membocorkan email milik orang lain.
     */
    private User login(String email, char[] password, String requiredRole, String wrongRoleMessage)
            throws SQLException {
        String normalizedEmail = normalizeEmail(email);
        if (password.length == 0) {
            throw new IllegalArgumentException("Kata sandi harus diisi.");
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Kata sandi minimal 8 karakter.");
        }
        if (password.length > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(LOGIN_FAILED);
        }
        String sql = "SELECT id_user, nama, email, no_hp, password, role::text AS role "
                + "FROM public.\"user\" WHERE email = ?";
        try (Connection connection = DBHelper.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, normalizedEmail);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    // Tetap hitung hash agar waktu respons tidak membocorkan email yang terdaftar.
                    Arrays.fill(hash(password, new byte[SALT_BYTES]), (byte) 0);
                    throw new IllegalArgumentException(LOGIN_FAILED);
                }
                if (!matches(password, result.getString("password"))) {
                    throw new IllegalArgumentException(LOGIN_FAILED);
                }
                if (requiredRole != null && !requiredRole.equalsIgnoreCase(result.getString("role"))) {
                    throw new IllegalArgumentException(wrongRoleMessage);
                }
                User user = new User();
                user.setIdUser(result.getInt("id_user"));
                user.setNama(result.getString("nama"));
                user.setEmail(result.getString("email"));
                user.setNoHp(result.getString("no_hp"));
                user.setRole(result.getString("role"));
                return user;
            }
        }
    }

    private static String normalizeEmail(String email) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_EMAIL_LENGTH || !normalized.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new IllegalArgumentException("Masukkan alamat email yang valid.");
        }
        return normalized;
    }

    private static boolean matches(char[] password, String stored) {
        String[] parts = stored == null ? new String[0] : stored.split("\\$");
        if (parts.length != HASH_PARTS || !HASH_FORMAT.equals(parts[0])) {
            return false;
        }
        byte[] salt;
        byte[] expected;
        try {
            Base64.Decoder decoder = Base64.getDecoder();
            salt = decoder.decode(parts[1]);
            expected = decoder.decode(parts[2]);
        } catch (IllegalArgumentException exception) {
            return false;
        }
        if (salt.length == 0) {
            return false;
        }
        byte[] actual = hash(password, salt);
        try {
            return MessageDigest.isEqual(expected, actual);
        } finally {
            Arrays.fill(actual, (byte) 0);
        }
    }

    private static byte[] hash(char[] password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, HASH_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Algoritma kata sandi tidak tersedia.", exception);
        } finally {
            spec.clearPassword();
        }
    }
}
