import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

public class MusicPlayerGUI extends JFrame {
    public static final Color FRAME_COLOR = Color.BLACK;
    public static final Color TEXT_COLOR = Color.RED;

    private MusicPlayer musicPlayer;
    private JFileChooser jFileChooser;

    private JLabel songImage, songTitle, songArtist, playlistStatusLabel;
    private ImageIcon defaultCoverIcon;
    private JPanel playbackBtns;
    private JSlider playbackSlider;

    private DefaultListModel<String> songListModel;
    private JList<String> songList;
    private JLabel currentTimeLabel;

    private Map<String, List<String>> cachedPlaylistPaths = new LinkedHashMap<>();
    private Map<String, List<Song>> savedPlaylists = new LinkedHashMap<>();
    private boolean cloudLoaded = false;
    private List<Song> currentPlaylist = new ArrayList<>();

    private String currentPlaylistName = "";

    public MusicPlayerGUI() {
        super("FerMP3");
        UIManager.put("OptionPane.cancelButtonText", "Cancelar");
        UIManager.put("OptionPane.yesButtonText", "Sim");
        UIManager.put("OptionPane.noButtonText", "Não");
        UIManager.put("FileChooser.cancelButtonText", "Cancelar");
        UIManager.put("FileChooser.openButtonText", "Abrir");
        setSize(460, 720);
        //setDefaultCloseOperation(EXIT_ON_CLOSE); |was used to close everything|

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent windowEvent) {
                if (musicPlayer.getCurrentSong() != null) {
                    SessionManager.saveSession(
                            currentPlaylistName,
                            musicPlayer.getCurrentPlaylistIndex(),
                            musicPlayer.getCurrentFrame(),
                            musicPlayer.getCurrentTimeInMilli()
                    );
                }
                System.exit(0);
            }
        });

        setLocationRelativeTo(null);
        setResizable(false);
        setLayout(null);
        getContentPane().setBackground(FRAME_COLOR);

        try {
            BufferedImage original = ImageIO.read(new File("src/icons/Fer_Media_Player.png"));
            BufferedImage cropped = cropTransparentBorders(original);

            int[] sizes = {16, 24, 32, 48, 64, 128, 256};
            List<Image> icons = new ArrayList<>();

            for (int size : sizes) {
                BufferedImage resized = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2d = resized.createGraphics();
                g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2d.drawImage(cropped, 0, 0, size, size, null);
                g2d.dispose();
                icons.add(resized);
            }

            this.setIconImages(icons);
        } catch (Exception e) {
            System.out.println("Warning: Icon not found!");
        }



        musicPlayer = new MusicPlayer(this);
        jFileChooser = new JFileChooser();
        jFileChooser.setCurrentDirectory(new File("src/assets"));
        jFileChooser.setFileFilter(new FileNameExtensionFilter("MP3", "mp3"));

        addGuiComponents();
        addToolbar();
        setupSpacebarToggle();

        // Load cloud playlist metadata in the background so the UI opens immediately
        new SwingWorker<Map<String, List<String>>, Void>() {
            private List<Song> restoredSongs;
            private Properties restoredSession;

            @Override
            protected Map<String, List<String>> doInBackground() {
                Map<String, List<String>> paths = PlaylistManager.loadPlaylistPaths();
                restoredSession = SessionManager.loadSession();
                String savedPlaylist = restoredSession.getProperty("playlistName");

                if (savedPlaylist != null && paths.containsKey(savedPlaylist)) {
                    restoredSongs = new ArrayList<>();
                    for (String path : paths.get(savedPlaylist)) {
                        restoredSongs.add(new Song(path));
                    }
                }
                return paths;
            }

            @Override
            protected void done() {
                try {
                    cachedPlaylistPaths = get();
                    cloudLoaded = true;
                    if (musicPlayer.getCurrentSong() != null) return;

                    String savedPlaylist = restoredSession.getProperty("playlistName");
                    if (savedPlaylist != null && restoredSongs != null && !restoredSongs.isEmpty()) {
                        savedPlaylists.put(savedPlaylist, restoredSongs);
                        currentPlaylistName = savedPlaylist;
                        currentPlaylist.clear();
                        currentPlaylist.addAll(restoredSongs);
                        updateSongListView();

                        int savedIndex = Integer.parseInt(restoredSession.getProperty("songIndex", "0"));
                        int savedFrame = Integer.parseInt(restoredSession.getProperty("currentFrame", "0"));
                        int savedTime = Integer.parseInt(restoredSession.getProperty("timeInMilli", "0"));

                        if (savedIndex >= 0 && savedIndex < currentPlaylist.size()) {
                            Song savedSong = currentPlaylist.get(savedIndex);

                            updatePlaylistStatusLabel();
                            musicPlayer.setPlaylist(new ArrayList<>(currentPlaylist));
                            musicPlayer.restoreSession(savedSong, savedFrame, savedTime, savedIndex);
                        }
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }.execute();
    }

    private BufferedImage cropTransparentBorders(BufferedImage img) {
        int width = img.getWidth();
        int height = img.getHeight();
        int minX = width, minY = height, maxX = -1, maxY = -1;

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int alpha = (img.getRGB(x, y) >> 24) & 0xff;
                if (alpha > 10) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }

        if (maxX < minX || maxY < minY) {
            return img;
        }

        int cropW = maxX - minX + 1;
        int cropH = maxY - minY + 1;
        int side = Math.max(cropW, cropH);

        BufferedImage square = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = square.createGraphics();
        int offsetX = (side - cropW) / 2;
        int offsetY = (side - cropH) / 2;
        g.drawImage(img.getSubimage(minX, minY, cropW, cropH), offsetX, offsetY, null);
        g.dispose();

        return square;
    }


    private void addGuiComponents() {

        playlistStatusLabel = new JLabel("");
        playlistStatusLabel.setBounds(15, 24, getWidth() - 40, 20);
        playlistStatusLabel.setFont(new Font("Dialog", Font.PLAIN, 12));
        playlistStatusLabel.setForeground(Color.LIGHT_GRAY);
        playlistStatusLabel.setHorizontalAlignment(SwingConstants.CENTER);
        add(playlistStatusLabel);

        ImageIcon originalIcon = loadImage("src/icons/Fer_Media_Player.png");
        if (originalIcon != null) {
            Image scaledImage = originalIcon.getImage().getScaledInstance(getWidth() - 225, 225, Image.SCALE_SMOOTH);
            defaultCoverIcon = new ImageIcon(scaledImage);
        }
        songImage = new JLabel(defaultCoverIcon);
        songImage.setBounds(0, 50, getWidth() - 20, 225);
        songImage.setHorizontalAlignment(SwingConstants.CENTER);
        add(songImage);


        songTitle = new JLabel("Título da Música");
        songTitle.setBounds(15, 285, getWidth() - 40, 30);
        songTitle.setFont(new Font("Dialog", Font.BOLD, 24));
        songTitle.setForeground(TEXT_COLOR);
        songTitle.setHorizontalAlignment(SwingConstants.CENTER);
        add(songTitle);

        songArtist = new JLabel("Artista");
        songArtist.setBounds(15, 315, getWidth() - 40, 30);
        songArtist.setFont(new Font("Dialog", Font.PLAIN, 24));
        songArtist.setForeground(TEXT_COLOR);
        songArtist.setHorizontalAlignment(SwingConstants.CENTER);
        add(songArtist);

        playbackSlider = new JSlider(JSlider.HORIZONTAL, 0, 100, 0);
        playbackSlider.setBounds(getWidth() / 2 - 300 / 2, 365, 300, 40);
        playbackSlider.setBackground(null);
        playbackSlider.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        playbackSlider.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (musicPlayer.getCurrentSong() == null) return;
                musicPlayer.pauseSong();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (musicPlayer.getCurrentSong() == null) return;
                JSlider source = (JSlider) e.getSource();
                int frame = source.getValue();
                musicPlayer.setCurrentFrame(frame);
                musicPlayer.setCurrentTimeInMilli((int) (frame / musicPlayer.getCurrentSong().getFrameRatePerMilliseconds()));
                musicPlayer.playCurrentSong();
                enablePauseButtonDisablePlayButton();
            }
        });
        add(playbackSlider);

        addPlaybackBtns();

        songListModel = new DefaultListModel<>();
        songList = new JList<>(songListModel);
        JScrollPane scroll = new JScrollPane(songList);
        scroll.setPreferredSize(new Dimension(300, 100));


    }

    // Top menu bar configuration
    private void addToolbar() {
        JToolBar toolBar = new JToolBar();
        toolBar.setBounds(0, 0, getWidth(), 20);
        toolBar.setFloatable(false);
        JMenuBar menuBar = new JMenuBar();
        toolBar.add(menuBar);

        // Top menu categories
        JMenu songMenu = new JMenu("Música");
        JMenu playlistMenu = new JMenu("Playlist");
        menuBar.add(songMenu);
        menuBar.add(playlistMenu);

        // Menu actions
        JMenuItem loadSong = new JMenuItem("Carregar Música");
        loadSong.addActionListener(e -> {
            int result = jFileChooser.showOpenDialog(MusicPlayerGUI.this);
            File selectedFile = jFileChooser.getSelectedFile();

            if (result == JFileChooser.APPROVE_OPTION && selectedFile != null) {
                currentPlaylistName = "";
                updatePlaylistStatusLabel();

                Song song = new Song(selectedFile.getPath());
                musicPlayer.loadSong(song);
                updateSongTitleAndArtist(song);
                updatePlaybackSlider(song);
                enablePauseButtonDisablePlayButton();
            }
        });
        songMenu.add(loadSong);

        JMenuItem createPlaylist = new JMenuItem("Criar Playlist");
        createPlaylist.addActionListener(e -> new MusicPlaylistDialog(MusicPlayerGUI.this).setVisible(true));
        playlistMenu.add(createPlaylist);



        JMenuItem loadCloudPlaylist = new JMenuItem("Carregar da Nuvem");
        loadCloudPlaylist.addActionListener(e -> {
            if (cloudLoaded && !cachedPlaylistPaths.isEmpty()) {
                showPlaylistSelectionDialog();
            } else {
                syncPlaylistsFromCloud(loadCloudPlaylist, true);
            }
        });
        playlistMenu.add(loadCloudPlaylist);

        JMenuItem syncCloudPlaylists = new JMenuItem("Sincronizar Nuvem");
        syncCloudPlaylists.addActionListener(e -> syncPlaylistsFromCloud(syncCloudPlaylists, false));
        playlistMenu.add(syncCloudPlaylists);

        JMenuItem deleteCloudPlaylist = new JMenuItem("Excluir Playlist");
        deleteCloudPlaylist.addActionListener(e -> {
            if (cloudLoaded && !cachedPlaylistPaths.isEmpty()) {
                showDeletePlaylistDialog(deleteCloudPlaylist);
            } else {
                syncPlaylistsFromCloud(deleteCloudPlaylist, false);
            }
        });
        playlistMenu.add(deleteCloudPlaylist);
        add(toolBar);
    }

    private void showDeletePlaylistDialog(JMenuItem triggerItem) {
        if (cachedPlaylistPaths.isEmpty()) {
            JOptionPane.showMessageDialog(MusicPlayerGUI.this, "Nenhuma playlist encontrada.");
            return;
        }

        String[] playlistNames = cachedPlaylistPaths.keySet().toArray(new String[0]);
        String selectedPlaylist = (String) JOptionPane.showInputDialog(
                MusicPlayerGUI.this,
                "Escolha a playlist para excluir:",
                "FerMP3",
                JOptionPane.WARNING_MESSAGE,
                null,
                playlistNames,
                playlistNames[0]
        );

        if (selectedPlaylist == null) return;

        int confirm = JOptionPane.showConfirmDialog(
                MusicPlayerGUI.this,
                "Tem certeza que deseja excluir a playlist '" + selectedPlaylist + "'?",
                "FerMP3",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (confirm != JOptionPane.YES_OPTION) return;

        triggerItem.setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                return PlaylistManager.deletePlaylist(selectedPlaylist);
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                triggerItem.setEnabled(true);
                try {
                    if (get()) {
                        cachedPlaylistPaths.remove(selectedPlaylist);
                        savedPlaylists.remove(selectedPlaylist);
                        if (selectedPlaylist.equals(currentPlaylistName)) {
                            currentPlaylistName = "";
                            updatePlaylistStatusLabel();
                        }
                        JOptionPane.showMessageDialog(
                                MusicPlayerGUI.this,
                                "Playlist '" + selectedPlaylist + "' excluída com sucesso!"
                        );
                    } else {
                        JOptionPane.showMessageDialog(
                                MusicPlayerGUI.this,
                                "Não foi possível excluir a playlist '" + selectedPlaylist + "'."
                        );
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(MusicPlayerGUI.this, "Erro ao excluir playlist da nuvem.");
                }
            }
        }.execute();
    }

    private void syncPlaylistsFromCloud(JMenuItem triggerItem, boolean openSelectionAfter) {
        System.out.println("Syncing with Supabase...");
        triggerItem.setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        new SwingWorker<Map<String, List<String>>, Void>() {
            @Override
            protected Map<String, List<String>> doInBackground() {
                return PlaylistManager.loadPlaylistPaths();
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                triggerItem.setEnabled(true);
                try {
                    cachedPlaylistPaths = get();
                    savedPlaylists.clear();
                    cloudLoaded = true;

                    if (openSelectionAfter) {
                        showPlaylistSelectionDialog();
                    } else {
                        JOptionPane.showMessageDialog(
                                MusicPlayerGUI.this,
                                "Playlists sincronizadas! (" + cachedPlaylistPaths.size() + " encontradas)"
                        );
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(MusicPlayerGUI.this, "Erro ao carregar playlists da nuvem.");
                }
            }
        }.execute();
    }

    private void showPlaylistSelectionDialog() {
        if (cachedPlaylistPaths.isEmpty()) {
            JOptionPane.showMessageDialog(MusicPlayerGUI.this, "Nenhuma playlist encontrada.");
            return;
        }

        String[] playlistNames = cachedPlaylistPaths.keySet().toArray(new String[0]);
        String selectedPlaylist = (String) JOptionPane.showInputDialog(
                MusicPlayerGUI.this,
                "Escolha uma playlist:",
                "FerMP3",
                JOptionPane.QUESTION_MESSAGE,
                null,
                playlistNames,
                playlistNames[0]
        );
        if (selectedPlaylist != null) {
            loadPlaylist(selectedPlaylist);
        }
    }

    public void addPlaylistToCache(String name, List<Song> songs) {
        List<String> paths = new ArrayList<>();
        for (Song song : songs) {
            if (song.getFilePath() != null && !song.getFilePath().isEmpty()) {
                paths.add(song.getFilePath());
            }
        }
        cachedPlaylistPaths.put(name, paths);
        savedPlaylists.put(name, new ArrayList<>(songs));
        cloudLoaded = true;
    }

    // Playback control buttons
    private void addPlaybackBtns() {
        playbackBtns = new JPanel();
        playbackBtns.setBounds(0, 565, getWidth() - 10, 80);
        playbackBtns.setBackground(null);

        Cursor handCursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);

        JButton prevButton = new JButton(loadImage("src/icons/previous.png"));
        prevButton.setBorderPainted(false);
        prevButton.setBackground(null);
        prevButton.setFocusable(false);
        prevButton.setCursor(handCursor);
        prevButton.addActionListener(e -> musicPlayer.prevSong());
        playbackBtns.add(prevButton);

        JButton playButton = new JButton(loadImage("src/icons/play.png"));
        playButton.setBorderPainted(false);
        playButton.setBackground(null);
        playButton.setFocusable(false);
        playButton.setCursor(handCursor);
        playButton.addActionListener(e -> {
            if (musicPlayer.getCurrentSong() == null) return;
            enablePauseButtonDisablePlayButton();
            musicPlayer.playCurrentSong();
        });
        playbackBtns.add(playButton);

        JButton pauseButton = new JButton(loadImage("src/icons/pause.png"));
        pauseButton.setBorderPainted(false);
        pauseButton.setBackground(null);
        pauseButton.setFocusable(false);
        pauseButton.setCursor(handCursor);
        pauseButton.setVisible(false);
        pauseButton.addActionListener(e -> {
            if (musicPlayer.getCurrentSong() == null) return;
            enablePlayButtonDisablePauseButton();
            musicPlayer.pauseSong();
        });
        playbackBtns.add(pauseButton);

        JButton nextButton = new JButton(loadImage("src/icons/next.png"));
        nextButton.setBorderPainted(false);
        nextButton.setBackground(null);
        nextButton.setFocusable(false);
        nextButton.setCursor(handCursor);
        nextButton.addActionListener(e -> musicPlayer.nextSong());
        playbackBtns.add(nextButton);

        ImageIcon shuffleOffIcon = loadTintedIcon("src/icons/shuffle.png", 26, Color.LIGHT_GRAY, false);
        ImageIcon shuffleOnIcon = loadTintedIcon("src/icons/shuffle.png", 26, TEXT_COLOR, false);

        JButton shuffleButton = createToggleIconButton(shuffleOffIcon);
        shuffleButton.setBounds(160, 428, 46, 46);
        shuffleButton.setCursor(handCursor);
        shuffleButton.setToolTipText("Shuffle: Desligado");

        shuffleButton.addActionListener(e -> {
            musicPlayer.toggleShuffle();
            boolean isActive = !Boolean.TRUE.equals(shuffleButton.getClientProperty("active"));
            shuffleButton.putClientProperty("active", isActive);
            shuffleButton.setIcon(isActive ? shuffleOnIcon : shuffleOffIcon);
            shuffleButton.setToolTipText(isActive ? "Shuffle: Ligado" : "Shuffle: Desligado");
            shuffleButton.repaint();
        });

        ImageIcon repeatOffIcon = loadTintedIcon("src/icons/repeat.png", 26, Color.LIGHT_GRAY, false);
        ImageIcon repeatPlaylistIcon = loadTintedIcon("src/icons/repeat.png", 26, TEXT_COLOR, false);
        ImageIcon repeatOneIcon = loadTintedIcon("src/icons/repeat.png", 26, TEXT_COLOR, true);

        JButton repeatButton = createToggleIconButton(repeatOffIcon);
        repeatButton.setBounds(244, 428, 46, 46);
        repeatButton.setCursor(handCursor);
        repeatButton.setToolTipText("Repetir: Desligado");

        repeatButton.addActionListener(e -> {
            MusicPlayer.RepeatMode mode = musicPlayer.cycleRepeatMode();
            if (mode == MusicPlayer.RepeatMode.OFF) {
                repeatButton.putClientProperty("active", false);
                repeatButton.setIcon(repeatOffIcon);
                repeatButton.setToolTipText("Repetir: Desligado");
            } else if (mode == MusicPlayer.RepeatMode.PLAYLIST) {
                repeatButton.putClientProperty("active", true);
                repeatButton.setIcon(repeatPlaylistIcon);
                repeatButton.setToolTipText("Repetir: Playlist");
            } else {
                repeatButton.putClientProperty("active", true);
                repeatButton.setIcon(repeatOneIcon);
                repeatButton.setToolTipText("Repetir: 1 música");
            }
            repeatButton.repaint();
        });

        // Adding directly to the JFrame instead of the playback panel
        add(shuffleButton);
        add(repeatButton);
        add(playbackBtns);
    }

    private JButton createToggleIconButton(ImageIcon icon) {
        JButton button = new JButton(icon) {
            @Override
            protected void paintComponent(Graphics g) {
                if (Boolean.TRUE.equals(getClientProperty("active"))) {
                    Graphics2D g2d = (Graphics2D) g.create();
                    g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2d.setColor(TEXT_COLOR);
                    g2d.setStroke(new BasicStroke(2f));
                    g2d.draw(new RoundRectangle2D.Float(2, 2, getWidth() - 4, getHeight() - 4, 14, 14));
                    g2d.dispose();
                }
                super.paintComponent(g);
            }
        };
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setFocusable(false);
        button.putClientProperty("active", false);
        return button;
    }

    private ImageIcon loadTintedIcon(String imagePath, int size, Color color, boolean addOneBadge) {
        try {
            BufferedImage original = ImageIO.read(new File(imagePath));
            BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2d = scaled.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.drawImage(original, 0, 0, size, size, null);

            // Tint only non-transparent pixels while preserving smooth edges
            g2d.setComposite(AlphaComposite.SrcIn);
            g2d.setColor(color);
            g2d.fillRect(0, 0, size, size);

            if (addOneBadge) {
                g2d.setComposite(AlphaComposite.SrcOver);
                g2d.setFont(new Font("Dialog", Font.BOLD, 11));
                FontMetrics fm = g2d.getFontMetrics();
                String badge = "1";
                int textX = (size - fm.stringWidth(badge)) / 2;
                int textY = (size + fm.getAscent() - fm.getDescent()) / 2;
                g2d.setColor(Color.WHITE);
                g2d.drawString(badge, textX, textY);
            }

            g2d.dispose();
            return new ImageIcon(scaled);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public void setPlaybackSliderValue(int frame) {
        playbackSlider.setValue(frame);
        if (currentTimeLabel != null && musicPlayer.getCurrentSong() != null) {

            int currentTimeMs = (int) (frame / musicPlayer.getCurrentSong().getFrameRatePerMilliseconds());

            int totalSeconds = currentTimeMs / 1000;
            int minutes = totalSeconds / 60;
            int seconds = totalSeconds % 60;

            String timeString = String.format("%02d:%02d", minutes, seconds);

            currentTimeLabel.setText(timeString);
        }
    }

    public void updateSongTitleAndArtist(Song song) {
        if (song == null) return;
        SwingUtilities.invokeLater(() -> {
            songTitle.setText(song.getSongTitle());
            songArtist.setText(song.getSongArtist());
            updateSongCover(song);
        });
    }

    private void updateSongCover(Song song) {
        if (song != null && song.getAlbumCover() != null) {
            songImage.setIcon(createScaledRoundedCover(song.getAlbumCover(), 225, 16));
        } else {
            songImage.setIcon(defaultCoverIcon);
        }
    }

    private ImageIcon createScaledRoundedCover(BufferedImage source, int maxSize, int cornerRadius) {
        double scale = Math.min((double) maxSize / source.getWidth(), (double) maxSize / source.getHeight());
        int targetW = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int targetH = Math.max(1, (int) Math.round(source.getHeight() * scale));

        BufferedImage output = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = output.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setClip(new RoundRectangle2D.Float(0, 0, targetW, targetH, cornerRadius, cornerRadius));
        g2d.drawImage(source, 0, 0, targetW, targetH, null);
        g2d.dispose();

        return new ImageIcon(output);
    }

    private void updatePlaylistStatusLabel() {
        if (playlistStatusLabel == null) return;
        if (currentPlaylistName != null && !currentPlaylistName.isEmpty()) {
            playlistStatusLabel.setText("Playlist: " + currentPlaylistName);
        } else {
            playlistStatusLabel.setText("");
        }
    }

    public void updatePlaybackSlider(Song song) {
        if (song == null || song.getMp3File() == null) return;
        playbackSlider.setMaximum(song.getMp3File().getFrameCount());

        Hashtable<Integer, JLabel> labelTable = new Hashtable<>();
        currentTimeLabel = new JLabel("00:00");
        currentTimeLabel.setForeground(Color.LIGHT_GRAY);
        JLabel endTimeLabel = new JLabel(song.getSongLength());
        endTimeLabel.setForeground(Color.LIGHT_GRAY);

        labelTable.put(0, currentTimeLabel);
        labelTable.put(song.getMp3File().getFrameCount(), endTimeLabel);

        playbackSlider.setLabelTable(labelTable);
        playbackSlider.setPaintLabels(true);
    }

    public void enablePauseButtonDisablePlayButton() {
        JButton playButton = (JButton) playbackBtns.getComponent(1);
        JButton pauseButton = (JButton) playbackBtns.getComponent(2);

        playButton.setVisible(false);
        playButton.setEnabled(false);
        pauseButton.setVisible(true);
        pauseButton.setEnabled(true);
    }

    public void enablePlayButtonDisablePauseButton() {
        JButton playButton = (JButton) playbackBtns.getComponent(1);
        JButton pauseButton = (JButton) playbackBtns.getComponent(2);

        playButton.setVisible(true);
        playButton.setEnabled(true);
        pauseButton.setVisible(false);
        pauseButton.setEnabled(false);
    }

    private ImageIcon loadImage(String imagePath) {
        try {
            BufferedImage image = ImageIO.read(new File(imagePath));
            return new ImageIcon(image);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    private void loadPlaylist(String name) {
        List<Song> cachedSongs = savedPlaylists.get(name);
        if (cachedSongs != null) {
            startLoadedPlaylist(name, cachedSongs);
            return;
        }

        List<String> paths = cachedPlaylistPaths.get(name);
        if (paths == null || paths.isEmpty()) {
            JOptionPane.showMessageDialog(this, "A playlist '" + name + "' está vazia!");
            return;
        }

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<List<Song>, Void>() {
            @Override
            protected List<Song> doInBackground() {
                List<Song> songs = new ArrayList<>();
                for (String path : paths) {
                    songs.add(new Song(path));
                }
                return songs;
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    List<Song> songs = get();
                    savedPlaylists.put(name, songs);
                    startLoadedPlaylist(name, songs);
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(MusicPlayerGUI.this, "Erro ao abrir a playlist '" + name + "'.");
                }
            }
        }.execute();
    }

    private void startLoadedPlaylist(String name, List<Song> songs) {
        if (songs != null && !songs.isEmpty()) {
            currentPlaylistName = name;
            currentPlaylist.clear();
            currentPlaylist.addAll(songs);
            updateSongListView();
            updatePlaylistStatusLabel();
            musicPlayer.loadPlaylist(new ArrayList<>(currentPlaylist));
        } else {
            JOptionPane.showMessageDialog(this, "A playlist '" + name + "' está vazia!");
        }
    }

    private void updateSongListView() {
        songListModel.clear();
        for (Song s : currentPlaylist) {
            songListModel.addElement(s.getSongTitle() + " - " + s.getSongArtist() + " (" + s.getSongLength() + ")");
        }
    }
    private void setupSpacebarToggle() {
        InputMap inputMap = this.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = this.getRootPane().getActionMap();

        inputMap.put(KeyStroke.getKeyStroke("SPACE"), "playPause");

        actionMap.put("playPause", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (musicPlayer != null) {
                    musicPlayer.togglePlayPause();
                }
            }
        });
    }
}

