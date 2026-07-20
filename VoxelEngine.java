import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

public class VoxelEngine extends JFrame {
    private World world;
    private Camera camera;
    private Player player;
    private Renderer renderer;
    private EditorPanel editorPanel;
    private GamePanel gamePanel;
    private JPanel controlPanel;
    private JButton modeToggleButton;
    private boolean isPlayMode = false;
    private Timer gameTimer;

    public VoxelEngine() {
        setTitle("Voxel Engine - Editor Mode");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        // Run full screen, undecorated (no title bar/borders) - this is a
        // game, not a document window. Falls back to a plain maximized
        // (still decorated) window on any display that doesn't support
        // exclusive full-screen mode.
        GraphicsDevice device = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        if (device.isFullScreenSupported()) {
            setUndecorated(true);
            setResizable(false);
            device.setFullScreenWindow(this);
        } else {
            setExtendedState(JFrame.MAXIMIZED_BOTH);
        }

        // Initialize components
        world = new World(32, 16, 32);
        camera = new Camera(16, 10, -10);
        // Spawn on top of the ground (y=1) instead of floating at y=10 -
        // previously the player fell about 9 blocks through the air every
        // single time you switched into Play Mode, which read as a bug.
        player = new Player(16, 1, 16);
        renderer = new Renderer();

        // Create panels
        editorPanel = new EditorPanel(world, camera, renderer);
        gamePanel = new GamePanel(world, camera, player, renderer, this::toggleMode);

        // Create control panel
        createControlPanel();

        // Start in editor mode
        add(editorPanel, BorderLayout.CENTER);
        add(controlPanel, BorderLayout.NORTH);

        // Game loop timer (60 FPS)
        gameTimer = new Timer(16, new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                if (isPlayMode) {
                    gamePanel.update();
                    gamePanel.repaint();
                } else {
                    // Editor camera movement is now polled every frame here
                    // (previously it only repainted - movement happened
                    // directly inside key events, which is what made it choppy)
                    editorPanel.update();
                    editorPanel.repaint();
                }
            }
        });
        gameTimer.start();

        setVisible(true);
    }

    private void createControlPanel() {
        controlPanel = new JPanel();
        controlPanel.setLayout(new FlowLayout(FlowLayout.LEFT));
        controlPanel.setBackground(new Color(60, 60, 60));

        // Mode toggle button
        modeToggleButton = new JButton("Switch to Play Mode");
        modeToggleButton.setFont(new Font("Arial", Font.BOLD, 14));
        modeToggleButton.setFocusable(false);
        modeToggleButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                toggleMode();
            }
        });

        // Save button
        JButton saveButton = new JButton("Save World");
        saveButton.setFocusable(false);
        saveButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                // Show file chooser
                JFileChooser fileChooser = new JFileChooser();
                fileChooser.setDialogTitle("Save World");
                fileChooser.setSelectedFile(new java.io.File("MyWorld.vxl"));

                // Add file filter for .vxl files
                fileChooser.setFileFilter(new javax.swing.filechooser.FileFilter() {
                    public boolean accept(java.io.File f) {
                        return f.isDirectory() || f.getName().toLowerCase().endsWith(".vxl");
                    }
                    public String getDescription() {
                        return "Voxel World Files (*.vxl)";
                    }
                });

                int result = fileChooser.showSaveDialog(VoxelEngine.this);
                if (result == JFileChooser.APPROVE_OPTION) {
                    java.io.File file = fileChooser.getSelectedFile();
                    String path = file.getAbsolutePath();

                    // Add .vxl extension if not present
                    if (!path.toLowerCase().endsWith(".vxl")) {
                        path += ".vxl";
                    }

                    world.saveToFile(path);
                    JOptionPane.showMessageDialog(VoxelEngine.this,
                        "World saved to:\n" + path);
                }
            }
        });

        // Load button
        JButton loadButton = new JButton("Load World");
        loadButton.setFocusable(false);
        loadButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                // Show file chooser
                JFileChooser fileChooser = new JFileChooser();
                fileChooser.setDialogTitle("Load World");

                // Add file filter for .vxl files
                fileChooser.setFileFilter(new javax.swing.filechooser.FileFilter() {
                    public boolean accept(java.io.File f) {
                        return f.isDirectory() || f.getName().toLowerCase().endsWith(".vxl");
                    }
                    public String getDescription() {
                        return "Voxel World Files (*.vxl)";
                    }
                });

                int result = fileChooser.showOpenDialog(VoxelEngine.this);
                if (result == JFileChooser.APPROVE_OPTION) {
                    java.io.File file = fileChooser.getSelectedFile();
                    String path = file.getAbsolutePath();

                    world.loadFromFile(path);
                    editorPanel.repaint();
                    gamePanel.repaint();
                    JOptionPane.showMessageDialog(VoxelEngine.this,
                        "World loaded from:\n" + path);
                }
            }
        });

        JLabel titleLabel = new JLabel("  VOXEL ENGINE  ");
        titleLabel.setForeground(Color.WHITE);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 16));

        controlPanel.add(titleLabel);
        controlPanel.add(modeToggleButton);
        controlPanel.add(saveButton);
        controlPanel.add(loadButton);
    }

    private void toggleMode() {
        isPlayMode = !isPlayMode;

        // Remove current panel
        if (isPlayMode) {
            remove(editorPanel);
            add(gamePanel, BorderLayout.CENTER);
            modeToggleButton.setText("Switch to Editor Mode");
            setTitle("Voxel Engine - Play Mode");
            gamePanel.requestFocus();

            // Reset player position (on the ground, not floating in the sky)
            player.setPosition(16, 1, 16);

            // First-person: camera looks level, straight ahead, and sits
            // right at the player's eyes.
            camera.yaw = 0;
            camera.pitch = 0;
            camera.attachToPlayer(player.x, player.y, player.z, Player.EYE_HEIGHT);
        } else {
            remove(gamePanel);
            add(editorPanel, BorderLayout.CENTER);
            modeToggleButton.setText("Switch to Play Mode");
            setTitle("Voxel Engine - Editor Mode");

            // Make sure editor gets focus
            SwingUtilities.invokeLater(new Runnable() {
                public void run() {
                    editorPanel.requestFocusInWindow();
                }
            });
        }

        revalidate();
        repaint();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                new VoxelEngine();
            }
        });
    }
}
