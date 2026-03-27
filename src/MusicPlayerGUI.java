import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.*;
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

    private JLabel songTitle, songArtist;
    private JPanel playbackBtns;
    private JPanel painel;
    private JSlider playbackSlider;
    private JComboBox<String> playlistComboBox;

    private DefaultListModel<String> modeloListaMusicas;
    private JList<String> listaMusicas;

    private Map<String, List<Song>> playlistsSalvas;
    private List<Song> playlistAtual = new ArrayList<>();

    public MusicPlayerGUI() {
        super("Fer4ko's Music Player");
        setSize(460, 720);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);
        setLayout(null);
        getContentPane().setBackground(FRAME_COLOR);

        musicPlayer = new MusicPlayer(this);
        jFileChooser = new JFileChooser();
        jFileChooser.setCurrentDirectory(new File("src/assets"));
        jFileChooser.setFileFilter(new FileNameExtensionFilter("MP3", "mp3"));

        addGuiComponents();
        addToolbar();
        setupSpacebarToggle();

        playlistsSalvas = PlaylistManager.carregarPlaylists();
        for (String nome : playlistsSalvas.keySet()) {
            playlistComboBox.addItem(nome);
        }
    }

    private void addGuiComponents() {
        painel = new JPanel();
        painel.setLayout(new BoxLayout(painel, BoxLayout.Y_AXIS));
        painel.setBounds(10, 420, 360, 160);
        painel.setBackground(FRAME_COLOR);
        add(painel);

        JLabel songImage = new JLabel(loadImage("src/assets/record.png"));
        songImage.setBounds(0, 50, getWidth() - 20, 225);
        add(songImage);

        songTitle = new JLabel("Song Title");
        songTitle.setBounds(0, 285, getWidth() - 10, 30);
        songTitle.setFont(new Font("Dialog", Font.BOLD, 24));
        songTitle.setForeground(TEXT_COLOR);
        songTitle.setHorizontalAlignment(SwingConstants.CENTER);
        add(songTitle);

        songArtist = new JLabel("Artist");
        songArtist.setBounds(0, 315, getWidth() - 10, 30);
        songArtist.setFont(new Font("Dialog", Font.PLAIN, 24));
        songArtist.setForeground(TEXT_COLOR);
        songArtist.setHorizontalAlignment(SwingConstants.CENTER);
        add(songArtist);

        playbackSlider = new JSlider(JSlider.HORIZONTAL, 0, 100, 0);
        playbackSlider.setBounds(getWidth() / 2 - 300 / 2, 365, 300, 40);
        playbackSlider.setBackground(null);
        playbackSlider.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                musicPlayer.pauseSong();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                JSlider source = (JSlider) e.getSource();
                int frame = source.getValue();
                musicPlayer.setCurrentFrame(frame);
                musicPlayer.setCurrentTimeInMilli((int) (frame / (2.08 * musicPlayer.getCurrentSong().getFrameRatePerMilliseconds())));
                musicPlayer.playCurrentSong();
                enablePauseButtonDisablePlayButton();
            }
        });
        add(playbackSlider);

        addPlaybackBtns();

        modeloListaMusicas = new DefaultListModel<>();
        listaMusicas = new JList<>(modeloListaMusicas);
        JScrollPane scroll = new JScrollPane(listaMusicas);
        scroll.setPreferredSize(new Dimension(300, 100));


        playlistComboBox = new JComboBox<>();
        playlistComboBox.addActionListener(e -> {
            String selecionada = (String) playlistComboBox.getSelectedItem();
            if (selecionada != null) {
                carregarPlaylist(selecionada);
            }
        });
    }

    private void addToolbar() {
        JToolBar toolBar = new JToolBar();
        toolBar.setBounds(0, 0, getWidth(), 20);
        toolBar.setFloatable(false);

        JMenuBar menuBar = new JMenuBar();
        toolBar.add(menuBar);

        JMenu songMenu = new JMenu("Song");
        JMenu playlistMenu = new JMenu("Playlist");
        menuBar.add(songMenu);
        menuBar.add(playlistMenu);

        JMenuItem loadSong = new JMenuItem("Load Song");
        loadSong.addActionListener(e -> {
            int result = jFileChooser.showOpenDialog(MusicPlayerGUI.this);
            File selectedFile = jFileChooser.getSelectedFile();

            if (result == JFileChooser.APPROVE_OPTION && selectedFile != null) {
                Song song = new Song(selectedFile.getPath());
                musicPlayer.loadSong(song);
                updateSongTitleAndArtist(song);
                updatePlaybackSlider(song);
                enablePauseButtonDisablePlayButton();
            }
        });
        songMenu.add(loadSong);


        JMenuItem createPlaylist = new JMenuItem("Create Playlist");
        createPlaylist.addActionListener(e -> new MusicPlaylistDialog(MusicPlayerGUI.this).setVisible(true));
        playlistMenu.add(createPlaylist);

        JMenuItem loadPlaylist = new JMenuItem("Load Playlist");
        loadPlaylist.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileFilter(new FileNameExtensionFilter("Playlist", "txt"));
            chooser.setCurrentDirectory(new File("src/assets"));

            int result = chooser.showOpenDialog(MusicPlayerGUI.this);
            File selectedFile = chooser.getSelectedFile();

            if (result == JFileChooser.APPROVE_OPTION && selectedFile != null) {
                musicPlayer.stopSong();
                musicPlayer.loadPlaylist(selectedFile);
            }
        });
        playlistMenu.add(loadPlaylist);

        add(toolBar);
    }

    private void addPlaybackBtns() {
        playbackBtns = new JPanel();
        playbackBtns.setBounds(0, 565, getWidth() - 10, 80);
        playbackBtns.setBackground(null);

        JButton prevButton = new JButton(loadImage("src/assets/previous.png"));
        prevButton.setBorderPainted(false);
        prevButton.setBackground(null);
        prevButton.setFocusable(false);
        prevButton.addActionListener(e -> musicPlayer.prevSong());
        playbackBtns.add(prevButton);

        JButton playButton = new JButton(loadImage("src/assets/play.png"));
        playButton.setBorderPainted(false);
        playButton.setBackground(null);
        playButton.setFocusable(false);
        playButton.addActionListener(e -> {
            enablePauseButtonDisablePlayButton();
            musicPlayer.playCurrentSong();
        });
        playbackBtns.add(playButton);

        JButton pauseButton = new JButton(loadImage("src/assets/pause.png"));
        pauseButton.setBorderPainted(false);
        pauseButton.setBackground(null);
        pauseButton.setFocusable(false);
        pauseButton.setVisible(false);
        pauseButton.addActionListener(e -> {
            enablePlayButtonDisablePauseButton();
            musicPlayer.pauseSong();
        });
        playbackBtns.add(pauseButton);

        JButton nextButton = new JButton(loadImage("src/assets/next.png"));
        nextButton.setBorderPainted(false);
        nextButton.setBackground(null);
        nextButton.setFocusable(false);
        nextButton.addActionListener(e -> musicPlayer.nextSong());
        playbackBtns.add(nextButton);

        add(playbackBtns);

      /*  JButton salvarPlaylistBtn = new JButton("Salvar Playlist");
        salvarPlaylistBtn.addActionListener(e -> salvarPlaylistAtual());
        painel.add(salvarPlaylistBtn);*/
    }

   /* private void addOrdenarButtons() {
        JButton ordenarPorTituloBtn = new JButton("Ordenar por Título");
        ordenarPorTituloBtn.addActionListener(e -> {
            Collections.sort(playlistAtual);
            atualizarListaVisual();
        });

        JButton ordenarPorArtistaBtn = new JButton("Ordenar por Artista");
        ordenarPorArtistaBtn.addActionListener(e -> {
            playlistAtual.sort(Song.porArtista());
            atualizarListaVisual();
        });

        JButton ordenarPorDuracaoBtn = new JButton("Ordenar por Duração");
        ordenarPorDuracaoBtn.addActionListener(e -> {
            playlistAtual.sort(Song.porDuracao());
            atualizarListaVisual();
        });
        painel.add(ordenarPorTituloBtn);
        painel.add(ordenarPorArtistaBtn);
        painel.add(ordenarPorDuracaoBtn);
    }*/

    public void setPlaybackSliderValue(int frame) {
        playbackSlider.setValue(frame);
    }

    public void updateSongTitleAndArtist(Song song) {
        songTitle.setText(song.getSongTitle());
        songArtist.setText(song.getSongArtist());
    }

    public void updatePlaybackSlider(Song song) {
        playbackSlider.setMaximum(song.getMp3File().getFrameCount());

        Hashtable<Integer, JLabel> labelTable = new Hashtable<>();
        labelTable.put(0, new JLabel("00:00"));
        labelTable.put(song.getMp3File().getFrameCount(), new JLabel(song.getSongLength()));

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

    /*private void salvarPlaylistAtual() {
        if (playlistAtual == null || playlistAtual.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Nenhuma música na playlist atual.");
            return;
        }

        String nome = JOptionPane.showInputDialog(this, "Digite o nome da playlist:");
        if (nome != null && !nome.trim().isEmpty()) {
            PlaylistManager.salvarPlaylist(nome.trim(), playlistAtual);
        } else {
            JOptionPane.showMessageDialog(this, "Nome inválido.");
        }
    }*/

    private void carregarPlaylist(String nome) {
        List<Song> musicas = playlistsSalvas.get(nome);
        if (musicas != null) {
            playlistAtual.clear();
            playlistAtual.addAll(musicas);
            atualizarListaVisual();
            JOptionPane.showMessageDialog(this, "Playlist '" + nome + "' carregada com sucesso!");
        }
    }

    private void atualizarListaVisual() {
        modeloListaMusicas.clear();
        for (Song s : playlistAtual) {
            modeloListaMusicas.addElement(s.getSongTitle() + " - " + s.getSongArtist() + " (" + s.getSongLength() + ")");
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
                    // Lembre-se que você precisa ter criado esse método lá na classe MusicPlayer!
                    musicPlayer.togglePlayPause();
                }
            }
        });
    }
}

