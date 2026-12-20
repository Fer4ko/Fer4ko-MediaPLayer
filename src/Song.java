import com.mpatric.mp3agic.Mp3File;
import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;
import org.jaudiotagger.tag.images.Artwork;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.Comparator;

public class Song implements Comparable<Song> {
    private String songTitle;
    private String songArtist;
    private String songLength;
    private String filePath;
    private Mp3File mp3File;
    private double frameRatePerMilliseconds;
    private BufferedImage albumCover;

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

                Artwork artwork = tag.getFirstArtwork();
                if (artwork != null && artwork.getBinaryData() != null) {
                    albumCover = ImageIO.read(new ByteArrayInputStream(artwork.getBinaryData()));
                }
            } else {
                songTitle = "N/A";
                songArtist = "N/A";
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Alternative constructor without an MP3 file
    public Song(String title, String artist, String duration) {
        this.songTitle = title;
        this.songArtist = artist;
        this.songLength = duration;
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

    public BufferedImage getAlbumCover() {
        return albumCover;
    }

    public int getDurationInSeconds() {
        try {
            String[] parts = songLength.split(":");
            int minutes = Integer.parseInt(parts[0]);
            int seconds = Integer.parseInt(parts[1]);
            return minutes * 60 + seconds;
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public int compareTo(Song other) {
        return this.songTitle.compareToIgnoreCase(other.getSongTitle());
    }

    public static Comparator<Song> byArtist() {
        return new Comparator<>() {
            public int compare(Song s1, Song s2) {
                return s1.getSongArtist().compareToIgnoreCase(s2.getSongArtist());
            }
        };
    }

    public static Comparator<Song> byDuration() {
        return new Comparator<>() {
            public int compare(Song s1, Song s2) {
                return Integer.compare(s1.getDurationInSeconds(), s2.getDurationInSeconds());
            }
        };
    }
}

