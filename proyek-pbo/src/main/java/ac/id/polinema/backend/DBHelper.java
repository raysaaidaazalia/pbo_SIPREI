package ac.id.polinema.backend;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/** Membuka koneksi PostgreSQL untuk aplikasi. */
final class DBHelper {
    private static final String URL =
            "jdbc:postgresql://aws-1-ap-northeast-1.pooler.supabase.com:5432/pbo_proyek"
                    + "?sslmode=require&connectTimeout=5&socketTimeout=10";
    private static final String USER = "postgres.jvoxcqadydisajdfzujf";

    private static final String PASSWORD = "pboproyek123";

    private DBHelper() {
    }

    /** Membuka koneksi JDBC baru. */
    static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    static void executeQuery(String sql, Object... parameters) {
        try (Connection connection = getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            isiParameter(statement, parameters);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal menjalankan operasi database.", exception);
        }
    }

    static int insertQueryGetId(String sql, Object... parameters) {
        String insertSql = sql + " RETURNING id_user";
        try (Connection connection = getConnection();
                PreparedStatement statement = connection.prepareStatement(insertSql)) {
            isiParameter(statement, parameters);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return result.getInt("id_user");
                }
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal menyimpan data user.", exception);
        }
        return 0;
    }

    private static void isiParameter(PreparedStatement statement, Object... parameters)
            throws SQLException {
        for (int i = 0; i < parameters.length; i++) {
            Object parameter = parameters[i];
            if (parameter == null) {
                statement.setNull(i + 1, Types.NULL);
            } else if (parameter instanceof Integer) {
                statement.setInt(i + 1, (Integer) parameter);
            } else if (parameter instanceof Long) {
                statement.setLong(i + 1, (Long) parameter);
            } else if (parameter instanceof Double) {
                statement.setDouble(i + 1, (Double) parameter);
            } else if (parameter instanceof java.math.BigDecimal) {
                statement.setBigDecimal(i + 1, (java.math.BigDecimal) parameter);
            } else {
                statement.setObject(i + 1, parameter);
            }
        }
    }
}
