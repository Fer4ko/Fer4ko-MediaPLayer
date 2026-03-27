import com.mpatric.mp3agic.Mp3File;
import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;

import java.io.File;
import java.util.Comparator;

public class Song implements Comparable<Song> {
    private String songTitle;
    private String songArtist;
    private String songLength;
    private String filePath;
    private Mp3File mp3File;
    private double frameRatePerMilliseconds;

    public Song(String filePath) {
        this.filePath = filePath;
        try {
            mp3File = new Mp3File(filePath);
            frameRatePerMilliseconds = (double) mp3File.getFrameCount() / mp3File.getLengthInMilliseconds();
            songLength = convertToSongLengthFormat();

            AudioFile audioFile = AudioFileIO.read(new File(filePath));
            Tag tag = audioFile.getTag();

            if (tag != null) {
                songTitle = tag.getFirst(FieldKey.TITLE);
                songArtist = tag.getFirst(FieldKey.ARTIST);
            } else {
                songTitle = "N/A";
                songArtist = "N/A";
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Construtor alternativo sem arquivo
    public Song(String titulo, String artista, String duracao) {
        this.songTitle = titulo;
        this.songArtist = artista;
        this.songLength = duracao;
        this.filePath = "";
        this.mp3File = null;
        this.frameRatePerMilliseconds = 0;
    }

    private String convertToSongLengthFormat() {
        long minutes = mp3File.getLengthInSeconds() / 60;
        long seconds = mp3File.getLengthInSeconds() % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    // Getters
    public String getSongTitle() {
        return songTitle;
    }

    public String getSongArtist() {
        return songArtist;
    }

    public String getSongLength() {
        return songLength;
    }

    public String getFilePath() {
        return filePath;
    }

    public Mp3File getMp3File() {
        return mp3File;
    }

    public double getFrameRatePerMilliseconds() {
        return frameRatePerMilliseconds;
    }

    public int getDuracaoEmSegundos() {
        try {
            String[] partes = songLength.split(":");
            int minutos = Integer.parseInt(partes[0]);
            int segundos = Integer.parseInt(partes[1]);
            return minutos * 60 + segundos;
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public int compareTo(Song outra) {
        return this.songTitle.compareToIgnoreCase(outra.getSongTitle());
    }

    public static Comparator<Song> porArtista() {
        return new Comparator<>() {
            public int compare(Song s1, Song s2) {
                return s1.getSongArtist().compareToIgnoreCase(s2.getSongArtist());
            }
        };
    }

    public static Comparator<Song> porDuracao() {
        return new Comparator<>() {
            public int compare(Song s1, Song s2) {
                return Integer.compare(s1.getDuracaoEmSegundos(), s2.getDuracaoEmSegundos());
            }
        };
    }
}

