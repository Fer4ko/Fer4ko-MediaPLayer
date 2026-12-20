import java.sql.Connection;

public class DatabaseConnection {
    public static void main(String[] args) {
        System.out.println("Testing database connection factory...");

        try {
            Connection connection = TrueConnection.getConnection();

            System.out.println("SUCCESS: TrueConnection opened a database connection!");

            connection.close();
        } catch (Exception error) {
            System.out.println("ERROR: Connection factory failed.");
            System.out.println("Reason: " + error.getMessage());
        }
    }
}