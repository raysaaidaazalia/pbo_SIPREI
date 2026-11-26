package ac.id.polinema.backend;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Pendaftaran akun pelanggan. */
public final class AuthService {
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 150;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final int PHONE_PARAMETER = 3;
    private static final int PASSWORD_PARAMETER = 4;
    private static final int ITERATIONS = 600_000;
    private static final String HASH_FORMAT = "pbkdf2-sha256-600000";
    private final SecureRandom random = new SecureRandom();

    /** Menyimpan akun pelanggan setelah data pendaftaran divalidasi. */
    public void register(String name, String email, String phone, char[] password, char[] confirmation)
            throws SQLException {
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
                + "VALUES (?, ?, ?, ?, 'CUSTOMER')";
        try (Connection connection = DBHelper.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, normalizedName);
            statement.setString(2, normalizedEmail);
            statement.setString(PHONE_PARAMETER, normalizedPhone);
            Base64.Encoder encoder = Base64.getEncoder();
            statement.setString(PASSWORD_PARAMETER, HASH_FORMAT + "$" + encoder.encodeToString(salt)
                    + "$" + encoder.encodeToString(hash));
            statement.executeUpdate();
        } catch (SQLException exception) {
            if ("23505".equals(exception.getSQLState())) {
                throw new IllegalArgumentException("Email sudah terdaftar.");
            }
            throw exception;
        } finally {
            Arrays.fill(hash, (byte) 0);
        }
    }

    private static String normalizeEmail(String email) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_EMAIL_LENGTH || !normalized.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new IllegalArgumentException("Masukkan alamat email yang valid.");
        }
        return normalized;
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
