import java.io.*;
import java.util.Properties;

public class SessionManager {

    // The hidden file where the last state will be stored locally
    private static final String SESSION_FILE = "src/session.properties";

    public static void saveSession(String playlistName, int songIndex, int currentFrame, int timeInMilli) {
        Properties properties = new Properties();
        properties.setProperty("playlistName", playlistName != null ? playlistName : "");
        properties.setProperty("songIndex", String.valueOf(songIndex));
        properties.setProperty("currentFrame", String.valueOf(currentFrame));
        properties.setProperty("timeInMilli", String.valueOf(timeInMilli));

        try (FileOutputStream outputStream = new FileOutputStream(SESSION_FILE)) {
            // Stores the state to the file right before the application dies
            properties.store(outputStream, "FerMP3 Last Session State");
            System.out.println("Session saved successfully!");
        } catch (IOException e) {
            System.out.println("Error saving session: " + e.getMessage());
        }
    }

    public static Properties loadSession() {
        Properties properties = new Properties();
        File file = new File(SESSION_FILE);

        if (file.exists()) {
            try (FileInputStream inputStream = new FileInputStream(file)) {
                properties.load(inputStream);
            } catch (IOException e) {
                System.out.println("Error loading session: " + e.getMessage());
            }
        }
        return properties;
    }
}