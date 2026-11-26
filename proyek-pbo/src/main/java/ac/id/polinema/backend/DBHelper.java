package ac.id.polinema.backend;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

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
}
