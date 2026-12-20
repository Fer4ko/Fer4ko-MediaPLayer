import javazoom.jl.player.advanced.AdvancedPlayer;
import javazoom.jl.player.advanced.PlaybackEvent;
import javazoom.jl.player.advanced.PlaybackListener;
import java.io.*;
import java.util.ArrayList;
import java.util.Collections;
import javax.swing.SwingUtilities;

public class MusicPlayer extends PlaybackListener {
    private static final Object playSignal = new Object();

    private MusicPlayerGUI musicPlayerGUI;
    private Song currentSong;
    public Song getCurrentSong(){
        return currentSong;
    }

    private ArrayList<Song> playlist;
    private int currentPlaylistIndex;
    private AdvancedPlayer advancedPlayer;
    private volatile boolean isPaused;
    private volatile boolean songFinished;
    private volatile boolean pressedNext, pressedPrev;
    private volatile long playbackSessionId = 0;

    public enum RepeatMode {
        OFF,
        PLAYLIST,
        ONE
    }

    private volatile RepeatMode repeatMode = RepeatMode.OFF;

    public RepeatMode cycleRepeatMode() {
        switch (repeatMode) {
            case OFF:
                repeatMode = RepeatMode.PLAYLIST;
                break;
            case PLAYLIST:
                repeatMode = RepeatMode.ONE;
                break;
            default:
                repeatMode = RepeatMode.OFF;
                break;
        }
        System.out.println("Repeat Mode: " + repeatMode);
        return repeatMode;
    }

    private boolean isShuffleActive = false;
    private ArrayList<Integer> shuffleOrder = new ArrayList<>();
    private int shufflePosition = 0;

    public void toggleShuffle() {
        isShuffleActive = !isShuffleActive;
        if (isShuffleActive) {
            buildShuffleOrder();
        } else {
            shuffleOrder.clear();
            shufflePosition = 0;
        }
        System.out.println("Shuffle Mode: " + (isShuffleActive ? "ON" : "OFF"));
    }

    private void buildShuffleOrder() {
        shuffleOrder.clear();
        shufflePosition = 0;

        if (playlist == null || playlist.isEmpty()) return;

        ArrayList<Integer> remaining = new ArrayList<>();
        for (int i = 0; i < playlist.size(); i++) {
            if (i != currentPlaylistIndex) {
                remaining.add(i);
            }
        }
        Collections.shuffle(remaining);

        if (currentPlaylistIndex >= 0 && currentPlaylistIndex < playlist.size()) {
            shuffleOrder.add(currentPlaylistIndex);
        }
        shuffleOrder.addAll(remaining);
    }

    private void ensureShuffleOrder() {
        if (playlist == null || playlist.isEmpty()) {
            shuffleOrder.clear();
            shufflePosition = 0;
            return;
        }
        if (shuffleOrder.size() != playlist.size()) {
            buildShuffleOrder();
        }
    }

    private boolean hasNextSong() {
        if (playlist == null || playlist.isEmpty()) return false;
        if (isShuffleActive) {
            ensureShuffleOrder();
            return shufflePosition + 1 < shuffleOrder.size();
        }
        return currentPlaylistIndex + 1 < playlist.size();
    }

    private volatile int currentFrame;
    public void setCurrentFrame(int frame){
        currentFrame = frame;
    }

    private volatile int currentTimeInMilli;
    public void setCurrentTimeInMilli(int timeInMilli){
        currentTimeInMilli = timeInMilli;
    }

    public MusicPlayer(MusicPlayerGUI musicPlayerGUI){
        this.musicPlayerGUI = musicPlayerGUI;
    }

    public int getCurrentFrame() { return currentFrame; }
    public int getCurrentTimeInMilli() { return currentTimeInMilli; }
    public int getCurrentPlaylistIndex() { return currentPlaylistIndex; }

    // Allows the GUI to inject the saved playlist into the engine
    public void setPlaylist(ArrayList<Song> playlist) {
        this.playlist = playlist;
        if (isShuffleActive) {
            buildShuffleOrder();
        } else {
            shuffleOrder.clear();
            shufflePosition = 0;
        }
    }

    // Freezes the stage exactly where the user left off (Spotify style)
    public void restoreSession(Song song, int frame, int timeInMilli, int playlistIndex) {
        if (frame <= 0 && timeInMilli > 0 && song != null) {
            frame = (int) (timeInMilli * song.getFrameRatePerMilliseconds());
        }

        currentSong = song;
        currentFrame = frame;
        currentTimeInMilli = timeInMilli;
        currentPlaylistIndex = playlistIndex;

        // Forces the engine to think it was paused manually
        isPaused = true;

        // Updates the UI components visually
        musicPlayerGUI.updateSongTitleAndArtist(song);
        musicPlayerGUI.updatePlaybackSlider(song);
        musicPlayerGUI.setPlaybackSliderValue(frame);
        musicPlayerGUI.enablePlayButtonDisablePauseButton();
    }

    public void loadSong(Song song){
        currentSong = song;
        playlist = null;
        shuffleOrder.clear();
        shufflePosition = 0;

        if(!songFinished)
            stopSong();

        if(currentSong != null){
            currentFrame = 0;

            currentTimeInMilli = 0;

            musicPlayerGUI.setPlaybackSliderValue(0);

            playCurrentSong();
        }
    }

    public void loadPlaylist(File playlistFile){
        playlist = new ArrayList<>();

        try{
            FileReader fileReader = new FileReader(playlistFile);
            BufferedReader bufferedReader = new BufferedReader(fileReader);

            String songPath;
            while((songPath = bufferedReader.readLine()) != null){
                Song song = new Song(songPath);

                playlist.add(song);
            }
        }catch(Exception e){
            e.printStackTrace();
        }

        if(playlist.size() > 0){
            musicPlayerGUI.setPlaybackSliderValue(0);
            currentTimeInMilli = 0;

            currentPlaylistIndex = 0;
            currentSong = playlist.get(0);

            currentFrame = 0;

            if (isShuffleActive) {
                buildShuffleOrder();
            } else {
                shuffleOrder.clear();
                shufflePosition = 0;
            }

            musicPlayerGUI.enablePauseButtonDisablePlayButton();
            musicPlayerGUI.updateSongTitleAndArtist(currentSong);
            musicPlayerGUI.updatePlaybackSlider(currentSong);

            playCurrentSong();
        }
    }

    public void loadPlaylist(ArrayList<Song> newPlaylist){
        if(newPlaylist == null || newPlaylist.isEmpty()) return;

        pressedNext = true;

        if(!songFinished)
            stopSong();

        playlist = new ArrayList<>(newPlaylist);
        currentPlaylistIndex = 0;
        currentSong = playlist.get(0);
        currentFrame = 0;
        currentTimeInMilli = 0;
        isPaused = false;

        if (isShuffleActive) {
            buildShuffleOrder();
        } else {
            shuffleOrder.clear();
            shufflePosition = 0;
        }

        musicPlayerGUI.updateSongTitleAndArtist(currentSong);
        musicPlayerGUI.updatePlaybackSlider(currentSong);
        musicPlayerGUI.setPlaybackSliderValue(0);
        musicPlayerGUI.enablePauseButtonDisablePlayButton();

        playCurrentSong();
    }

    public void pauseSong(){
        if(advancedPlayer != null){
            isPaused = true;
            if (currentSong != null) {
                currentFrame = (int) (currentTimeInMilli * currentSong.getFrameRatePerMilliseconds());
            }
            advancedPlayer.stop();
            advancedPlayer.close();
            advancedPlayer = null;
            playbackSessionId++;
        }
    }

    public void stopSong(){
        playbackSessionId++;
        if(advancedPlayer != null){
            advancedPlayer.stop();
            advancedPlayer.close();
            advancedPlayer = null;
        }
    }

    public void togglePlayPause() {
        if (currentSong == null) return;

        if (advancedPlayer != null && !isPaused) {
            pauseSong();
            musicPlayerGUI.enablePlayButtonDisablePauseButton();
        } else {
            playCurrentSong();
            musicPlayerGUI.enablePauseButtonDisablePlayButton();
        }
    }

    public void nextSong(){
        if (playlist == null || playlist.isEmpty()) return;

        if (!hasNextSong()) {
            if (repeatMode == RepeatMode.PLAYLIST) {
                restartPlaylistLoop();
            }
            return;
        }

        pressedNext = true;

        if(!songFinished)
            stopSong();

        if (isShuffleActive) {
            shufflePosition++;
            currentPlaylistIndex = shuffleOrder.get(shufflePosition);
        } else {
            currentPlaylistIndex++;
        }

        currentSong = playlist.get(currentPlaylistIndex);

        currentFrame = 0;
        currentTimeInMilli = 0;
        isPaused = false;

        musicPlayerGUI.enablePauseButtonDisablePlayButton();
        musicPlayerGUI.updateSongTitleAndArtist(currentSong);
        musicPlayerGUI.updatePlaybackSlider(currentSong);
        musicPlayerGUI.setPlaybackSliderValue(0);

        playCurrentSong();
    }

    private void restartPlaylistLoop() {
        if (playlist == null || playlist.isEmpty()) return;

        pressedNext = true;

        if (!songFinished)
            stopSong();

        if (isShuffleActive) {
            shuffleOrder.clear();
            for (int i = 0; i < playlist.size(); i++) {
                shuffleOrder.add(i);
            }
            Collections.shuffle(shuffleOrder);
            shufflePosition = 0;
            currentPlaylistIndex = shuffleOrder.get(0);
        } else {
            currentPlaylistIndex = 0;
        }

        currentSong = playlist.get(currentPlaylistIndex);
        currentFrame = 0;
        currentTimeInMilli = 0;
        isPaused = false;

        musicPlayerGUI.enablePauseButtonDisablePlayButton();
        musicPlayerGUI.updateSongTitleAndArtist(currentSong);
        musicPlayerGUI.updatePlaybackSlider(currentSong);
        musicPlayerGUI.setPlaybackSliderValue(0);

        playCurrentSong();
    }

    public void prevSong(){
        if(currentSong == null) return;

        // If 3 seconds or more have elapsed, restart the current song from the beginning
        if (currentTimeInMilli >= 3000) {
            restartCurrentSong();
            return;
        }

        if(playlist == null || playlist.isEmpty()) {
            restartCurrentSong();
            return;
        }

        if (isShuffleActive) {
            ensureShuffleOrder();
            if (shufflePosition - 1 < 0) {
                restartCurrentSong();
                return;
            }
            shufflePosition--;
            currentPlaylistIndex = shuffleOrder.get(shufflePosition);
        } else {
            if (currentPlaylistIndex - 1 < 0) {
                restartCurrentSong();
                return;
            }
            currentPlaylistIndex--;
        }

        pressedPrev = true;

        if(!songFinished)
            stopSong();

        currentSong = playlist.get(currentPlaylistIndex);

        currentFrame = 0;
        currentTimeInMilli = 0;
        isPaused = false;

        musicPlayerGUI.enablePauseButtonDisablePlayButton();
        musicPlayerGUI.updateSongTitleAndArtist(currentSong);
        musicPlayerGUI.updatePlaybackSlider(currentSong);
        musicPlayerGUI.setPlaybackSliderValue(0);

        playCurrentSong();
    }

    private void restartCurrentSong() {
        pressedPrev = true;

        if (!songFinished)
            stopSong();

        currentFrame = 0;
        currentTimeInMilli = 0;
        isPaused = false;

        musicPlayerGUI.enablePauseButtonDisablePlayButton();
        musicPlayerGUI.setPlaybackSliderValue(0);

        playCurrentSong();
    }

    public void playCurrentSong(){
        if(currentSong == null) return;

        try{
            FileInputStream fileInputStream = new FileInputStream(currentSong.getFilePath());
            BufferedInputStream bufferedInputStream = new BufferedInputStream(fileInputStream);

            final long sessionId = ++playbackSessionId;
            songFinished = false;
            pressedNext = false;
            pressedPrev = false;

            final AdvancedPlayer player = new AdvancedPlayer(bufferedInputStream);
            advancedPlayer = player;
            player.setPlayBackListener(new PlaybackListener() {
                @Override
                public void playbackStarted(PlaybackEvent evt) {
                    if (playbackSessionId != sessionId) return;
                    MusicPlayer.this.playbackStarted(evt);
                }

                @Override
                public void playbackFinished(PlaybackEvent evt) {
                    if (playbackSessionId != sessionId) return;
                    MusicPlayer.this.playbackFinished(evt);
                }
            });

            startMusicThread(sessionId, player);

            startPlaybackSliderThread(sessionId);

        }catch(Exception e){
            e.printStackTrace();
        }
    }

    private void startMusicThread(final long sessionId, final AdvancedPlayer player){
        new Thread(new Runnable() {
            @Override
            public void run() {
                try{
                    if (playbackSessionId != sessionId) return;

                    if(isPaused){
                        synchronized(playSignal){
                            isPaused = false;

                            playSignal.notifyAll();
                        }

                        player.play(currentFrame, Integer.MAX_VALUE);
                    }else{
                        player.play();
                    }
                }catch(Exception e){
                    e.printStackTrace();
                }
            }
        }).start();
    }

    private void startPlaybackSliderThread(final long sessionId){
        new Thread(new Runnable() {
            @Override
            public void run() {
                if(isPaused){
                    try{
                        synchronized(playSignal){
                            if (isPaused && playbackSessionId == sessionId) {
                                playSignal.wait();
                            }
                        }
                    }catch(Exception e){
                        e.printStackTrace();
                    }
                }

                if (playbackSessionId != sessionId) return;

                long startTime = System.currentTimeMillis() - currentTimeInMilli;

                while(playbackSessionId == sessionId && !isPaused && !songFinished && !pressedNext && !pressedPrev){
                    try{
                        Song activeSong = currentSong;
                        if (activeSong == null) break;

                        currentTimeInMilli = (int) (System.currentTimeMillis() - startTime);
                        int calculatedFrame = (int) (currentTimeInMilli * activeSong.getFrameRatePerMilliseconds());
                        currentFrame = calculatedFrame;

                        if (playbackSessionId != sessionId) break;
                        SwingUtilities.invokeLater(() -> {
                            if (playbackSessionId == sessionId) {
                                musicPlayerGUI.setPlaybackSliderValue(calculatedFrame);
                            }
                        });

                        Thread.sleep(15);
                    }catch(Exception e){
                        e.printStackTrace();
                    }
                }
            }
        }).start();
    }

    @Override
    public void playbackStarted(PlaybackEvent evt) {
        System.out.println("Playback Started");
        songFinished = false;
        pressedNext = false;
        pressedPrev = false;
    }

    @Override
    public void playbackFinished(PlaybackEvent evt) {
        System.out.println("Playback Finished");
        if(isPaused){
            return;
        }else{
            if(pressedNext || pressedPrev) return;

            songFinished = true;

            if (repeatMode == RepeatMode.ONE && currentSong != null) {
                restartCurrentSong();
            } else if (playlist == null) {
                musicPlayerGUI.enablePlayButtonDisablePauseButton();
            } else if (hasNextSong()) {
                nextSong();
            } else if (repeatMode == RepeatMode.PLAYLIST) {
                restartPlaylistLoop();
            } else {
                musicPlayerGUI.enablePlayButtonDisablePauseButton();
            }
        }
    }
}
