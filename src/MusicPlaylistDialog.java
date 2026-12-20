import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.List;

public class MusicPlaylistDialog extends JDialog {
    private MusicPlayerGUI musicPlayerGUI;

    private ArrayList<String> songPaths;

    public MusicPlaylistDialog(MusicPlayerGUI musicPlayerGUI){
        this.musicPlayerGUI = musicPlayerGUI;
        songPaths = new ArrayList<>();

        setTitle("Criar Playlist");
        setSize(400, 400);
        setResizable(false);
        getContentPane().setBackground(MusicPlayerGUI.FRAME_COLOR);
        setLayout(null);
        setModal(true);
        setLocationRelativeTo(musicPlayerGUI);

        addDialogComponents();
    }

    private void addDialogComponents(){
        JPanel songContainer = new JPanel();
        songContainer.setLayout(new BoxLayout(songContainer, BoxLayout.Y_AXIS));
        songContainer.setBounds((int)(getWidth() * 0.025), 10, (int)(getWidth() * 0.90), (int) (getHeight() * 0.75));
        add(songContainer);

        JButton addSongButton = new JButton("Adicionar");
        addSongButton.setBounds(60, (int) (getHeight() * 0.80), 100, 25);
        addSongButton.setFont(new Font("Dialog", Font.BOLD, 14));
        addSongButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                JFileChooser jFileChooser = new JFileChooser();
                jFileChooser.setFileFilter(new FileNameExtensionFilter("MP3", "mp3"));
                jFileChooser.setCurrentDirectory(new File("src/assets"));
                int result = jFileChooser.showOpenDialog(MusicPlaylistDialog.this);

                File selectedFile = jFileChooser.getSelectedFile();
                if(result == JFileChooser.APPROVE_OPTION && selectedFile != null){
                    JLabel filePathLabel = new JLabel(selectedFile.getPath());
                    filePathLabel.setFont(new Font("Dialog", Font.BOLD, 12));
                    filePathLabel.setBorder(BorderFactory.createLineBorder(Color.BLACK));

                    songPaths.add(filePathLabel.getText());

                    songContainer.add(filePathLabel);

                    songContainer.revalidate();
                }
            }
        });
        add(addSongButton);

        JButton savePlaylistButton = new JButton("Salvar");
        savePlaylistButton.setBounds(215, (int) (getHeight() * 0.80), 100, 25);
        savePlaylistButton.setFont(new Font("Dialog", Font.BOLD, 14));
        savePlaylistButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (songPaths.isEmpty()) {
                    JOptionPane.showMessageDialog(MusicPlaylistDialog.this, "Adicione pelo menos uma música antes de salvar.");
                    return;
                }

                String playlistName = JOptionPane.showInputDialog(MusicPlaylistDialog.this, "Digite o nome da nova playlist:");

                if (playlistName != null && !playlistName.trim().isEmpty()) {
                    String trimmedName = playlistName.trim();
                    savePlaylistButton.setEnabled(false);
                    addSongButton.setEnabled(false);
                    setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

                    List<String> pathsCopy = new ArrayList<>(songPaths);
                    List<Song> savedSongsHolder = new ArrayList<>();
                    new SwingWorker<String, Void>() {
                        @Override
                        protected String doInBackground() {
                            if (PlaylistManager.playlistExists(trimmedName)) {
                                return "DUPLICATE";
                            }
                            List<Song> songsToSave = new ArrayList<>();
                            for (String path : pathsCopy) {
                                songsToSave.add(new Song(path));
                            }
                            boolean saved = PlaylistManager.savePlaylist(trimmedName, songsToSave);
                            if (saved) {
                                savedSongsHolder.addAll(songsToSave);
                                return "OK";
                            }
                            return "ERROR";
                        }

                        @Override
                        protected void done() {
                            setCursor(Cursor.getDefaultCursor());
                            savePlaylistButton.setEnabled(true);
                            addSongButton.setEnabled(true);
                            try {
                                String result = get();
                                if ("DUPLICATE".equals(result)) {
                                    JOptionPane.showMessageDialog(MusicPlaylistDialog.this,
                                            "Já existe uma playlist com o nome '" + trimmedName + "'. Escolha outro nome.");
                                } else if ("OK".equals(result)) {
                                    musicPlayerGUI.addPlaylistToCache(trimmedName, savedSongsHolder);
                                    JOptionPane.showMessageDialog(MusicPlaylistDialog.this,
                                            "Playlist '" + trimmedName + "' salva com sucesso!");
                                    MusicPlaylistDialog.this.dispose();
                                } else {
                                    JOptionPane.showMessageDialog(MusicPlaylistDialog.this,
                                            "Erro ao salvar a playlist '" + trimmedName + "' na nuvem.");
                                }
                            } catch (Exception ex) {
                                ex.printStackTrace();
                                JOptionPane.showMessageDialog(MusicPlaylistDialog.this,
                                        "Erro ao salvar a playlist na nuvem.");
                            }
                        }
                    }.execute();
                }
            }
        });
        add(savePlaylistButton);
    }
}
