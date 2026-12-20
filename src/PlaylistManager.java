import java.io.*;
import java.sql.*;
import java.util.*;

public class PlaylistManager {

    private static final String PLAYLISTS_DIR = "src/playlists";

    static {
        File dir = new File(PLAYLISTS_DIR);
        if (!dir.exists()) {
            dir.mkdir();
        }
    }

    // Checks whether a playlist with the same name already exists in the cloud
    public static boolean playlistExists(String name) {
        String sql = "SELECT 1 FROM playlists WHERE LOWER(nome) = LOWER(?) LIMIT 1";

        try (Connection connection = TrueConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setString(1, name.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            System.out.println("Error checking playlist existence: " + e.getMessage());
            return false;
        }
    }

    // Saves the playlist directly to the cloud (Supabase) using prepared statements
    public static boolean savePlaylist(String name, List<Song> songs) {
        String sqlPlaylist = "INSERT INTO playlists (nome) VALUES (?)";
        String sqlSong = "INSERT INTO musicas (playlist_id, titulo, artista, duracao, caminho_arquivo) VALUES (?, ?, ?, ?, ?)";

        System.out.println("Uploading playlist '" + name + "' to the cloud...");

        try (Connection connection = TrueConnection.getConnection();
             PreparedStatement stmtPlaylist = connection.prepareStatement(sqlPlaylist, Statement.RETURN_GENERATED_KEYS)) {

            stmtPlaylist.setString(1, name.trim());
            stmtPlaylist.executeUpdate();

            // Retrieve the generated ID for the new playlist
            ResultSet rs = stmtPlaylist.getGeneratedKeys();
            int playlistId = -1;

            if (rs.next()) {
                playlistId = rs.getInt(1);
            }

            // Insert each song linked to the new playlist
            if (playlistId != -1) {
                try (PreparedStatement stmtSong = connection.prepareStatement(sqlSong)) {
                    for (Song song : songs) {
                        stmtSong.setInt(1, playlistId);
                        stmtSong.setString(2, song.getSongTitle());
                        stmtSong.setString(3, song.getSongArtist());
                        stmtSong.setString(4, song.getSongLength());
                        stmtSong.setString(5, song.getFilePath() != null ? song.getFilePath() : "");

                        stmtSong.executeUpdate();
                    }
                }
                System.out.println("Success: Playlist '" + name + "' saved in database, with: " + songs.size() + " songs!");
                return true;
            }

        } catch (SQLException e) {
            System.out.println("Error while saving.");
            System.out.println("Reason: " + e.getMessage());
        }
        return false;
    }

    // Deletes a playlist and its songs from the cloud database
    public static boolean deletePlaylist(String name) {
        if (name == null || name.trim().isEmpty()) return false;

        try (Connection connection = TrueConnection.getConnection()) {
            connection.setAutoCommit(false);

            Integer playlistId = resolvePlaylistId(connection, name.trim());
            if (playlistId == null) {
                connection.rollback();
                return false;
            }

            try (PreparedStatement deleteSongs = connection.prepareStatement("DELETE FROM musicas WHERE playlist_id = ?");
                 PreparedStatement deletePlaylist = connection.prepareStatement("DELETE FROM playlists WHERE id = ?")) {

                deleteSongs.setInt(1, playlistId);
                deleteSongs.executeUpdate();

                deletePlaylist.setInt(1, playlistId);
                int rows = deletePlaylist.executeUpdate();

                connection.commit();
                System.out.println("Deleted playlist '" + name + "' (id=" + playlistId + ")");
                return rows > 0;
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.out.println("Error while deleting playlist: " + e.getMessage());
            return false;
        }
    }

    private static Integer resolvePlaylistId(Connection connection, String displayName) throws SQLException {
        // Handle disambiguated duplicate names such as "MyPlaylist (#42)"
        int suffixStart = displayName.lastIndexOf(" (#");
        if (suffixStart != -1 && displayName.endsWith(")")) {
            String idText = displayName.substring(suffixStart + 3, displayName.length() - 1);
            try {
                return Integer.parseInt(idText);
            } catch (NumberFormatException ignored) {
                // Fall back to name lookup
            }
        }

        String sql = "SELECT id FROM playlists WHERE LOWER(nome) = LOWER(?) ORDER BY id LIMIT 1";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, displayName);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("id");
                }
            }
        }
        return null;
    }

    // Fast cloud sync: loads playlist names and file paths without parsing MP3 metadata yet
    public static Map<String, List<String>> loadPlaylistPaths() {
        Map<Integer, String> namesById = new LinkedHashMap<>();
        Map<Integer, List<String>> pathsById = new LinkedHashMap<>();

        String sql = "SELECT p.id AS playlist_id, p.nome AS playlist_name, m.caminho_arquivo " +
                "FROM playlists p " +
                "LEFT JOIN musicas m ON p.id = m.playlist_id " +
                "ORDER BY p.id";

        System.out.println("Syncing playlist metadata from database...");

        try (Connection connection = TrueConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                int playlistId = rs.getInt("playlist_id");
                String playlistName = rs.getString("playlist_name");
                String filePath = rs.getString("caminho_arquivo");

                namesById.putIfAbsent(playlistId, playlistName);
                pathsById.putIfAbsent(playlistId, new ArrayList<>());

                if (filePath != null && !filePath.isEmpty()) {
                    pathsById.get(playlistId).add(filePath);
                }
            }

        } catch (SQLException e) {
            System.out.println("Error while downloading the playlists.");
            System.out.println("Reason: " + e.getMessage());
        }

        Map<String, List<String>> playlists = new LinkedHashMap<>();
        for (Map.Entry<Integer, String> entry : namesById.entrySet()) {
            int id = entry.getKey();
            String name = entry.getValue();
            String key = playlists.containsKey(name) ? name + " (#" + id + ")" : name;
            playlists.put(key, pathsById.get(id));
        }
        System.out.println("DONE! Playlists synced: " + playlists.size());

        return playlists;
    }

    public static Map<String, List<Song>> loadPlaylists() {
        Map<Integer, String> namesById = new LinkedHashMap<>();
        Map<Integer, List<Song>> songsById = new LinkedHashMap<>();

        // Fetch playlists and their song file paths in a single JOIN query
        String sql = "SELECT p.id AS playlist_id, p.nome AS playlist_name, m.caminho_arquivo " +
                "FROM playlists p " +
                "LEFT JOIN musicas m ON p.id = m.playlist_id " +
                "ORDER BY p.id";

        System.out.println("Syncing playlists from database...");

        try (Connection connection = TrueConnection.getConnection();
             PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                int playlistId = rs.getInt("playlist_id");
                String playlistName = rs.getString("playlist_name");
                String filePath = rs.getString("caminho_arquivo");

                namesById.putIfAbsent(playlistId, playlistName);
                songsById.putIfAbsent(playlistId, new ArrayList<>());

                if (filePath != null && !filePath.isEmpty()) {
                    Song song = new Song(filePath);
                    songsById.get(playlistId).add(song);
                }
            }

        } catch (SQLException e) {
            System.out.println("Error while downloading the playlists.");
            System.out.println("Reason: " + e.getMessage());
        }

        // Prevent merging songs if duplicate playlist names already exist in the database
        Map<String, List<Song>> playlists = new LinkedHashMap<>();
        for (Map.Entry<Integer, String> entry : namesById.entrySet()) {
            int id = entry.getKey();
            String name = entry.getValue();
            String key = playlists.containsKey(name) ? name + " (#" + id + ")" : name;
            playlists.put(key, songsById.get(id));
        }
        System.out.println("DONE! Playlists loaded: " + playlists.size());

        return playlists;
    }
}