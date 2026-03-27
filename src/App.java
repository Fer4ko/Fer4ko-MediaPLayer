import javax.swing.*;
import java.util.*;

public class App {
    public static void main(String[] args) {
        Map<String, List<Song>> playlistsCarregadas = PlaylistManager.carregarPlaylists();

        System.out.println("Playlists encontradas:");
        for (String nome : playlistsCarregadas.keySet()) {
            System.out.println("- " + nome);
        }
        
        SwingUtilities.invokeLater(() -> {
            new MusicPlayerGUI().setVisible(true);
        });
    }
}
