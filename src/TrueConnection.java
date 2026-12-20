import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class TrueConnection {
    private static final String CONFIG_FILE = "db.properties";

    public static Connection getConnection() throws SQLException {
        Properties props = loadProperties();

        String url = getConfig("DB_URL", "db.url", props);
        String user = getConfig("DB_USER", "db.user", props);
        String password = getConfig("DB_PASSWORD", "db.password", props);

        if (isBlank(url) || isBlank(user) || isBlank(password)) {
            throw new SQLException(
                "Database credentials are not configured. " +
                "Create 'db.properties' (use 'db.properties.example' as a template) " +
                "or set DB_URL, DB_USER, and DB_PASSWORD environment variables."
            );
        }

        return DriverManager.getConnection(url, user, password);
    }

    private static Properties loadProperties() {
        Properties props = new Properties();
        try (FileInputStream fis = new FileInputStream(CONFIG_FILE)) {
            props.load(fis);
        } catch (IOException ignored) {
            // If the file does not exist, environment variables can still be used
        }
        return props;
    }

    private static String getConfig(String envKey, String propKey, Properties props) {
        String envValue = System.getenv(envKey);
        if (!isBlank(envValue)) {
            return envValue.trim();
        }
        String propValue = props.getProperty(propKey);
        return propValue != null ? propValue.trim() : null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
