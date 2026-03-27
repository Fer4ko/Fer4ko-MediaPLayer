import java.io.*;
import java.util.*;

public class PlaylistManager {

    private static final String PLAYLISTS_DIR = "playlists";

    static {
        File dir = new File(PLAYLISTS_DIR);
        if (!dir.exists()) {
            dir.mkdir();
        }
    }

    public static void salvarPlaylist(String nome, List<Song> musicas) {
        File arquivo = new File(PLAYLISTS_DIR + "/" + nome + ".txt");
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(arquivo))) {
            for (Song musica : musicas) {
                writer.write(musica.getSongTitle() + ";" + musica.getSongArtist() + ";" + musica.getSongLength());
                writer.newLine();
            }
            System.out.println("Playlist '" + nome + "' salva com sucesso!");
        } catch (IOException e) {
            System.err.println("Erro ao salvar playlist: " + e.getMessage());
        }
    }

    public static Map<String, List<Song>> carregarPlaylists() {
        Map<String, List<Song>> playlists = new HashMap<>();

        File dir = new File(PLAYLISTS_DIR);
        File[] arquivos = dir.listFiles((d, name) -> name.endsWith(".txt"));
        if (arquivos != null) {
            for (File arquivo : arquivos) {
                String nome = arquivo.getName().replace(".txt", "");
                List<Song> musicas = new ArrayList<>();

                try (BufferedReader reader = new BufferedReader(new FileReader(arquivo))) {
                    String linha;
                    while ((linha = reader.readLine()) != null) {
                        String[] partes = linha.split(";");
                        if (partes.length == 3) {
                            musicas.add(new Song(partes[0], partes[1], partes[2]));
                        }
                    }
                    playlists.put(nome, musicas);
                } catch (IOException e) {
                    System.err.println("Erro ao carregar playlist '" + nome + "': " + e.getMessage());
                }
            }
        }
        return playlists;
    }
}
