import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

public class EditorPanel extends JPanel {
    private World world;
    private Camera camera;
    private Renderer renderer;
    private BlockPalette palette;

    private Point lastMouse = new Point();
    private byte selectedBlock = World.GRASS;
    private boolean deleteMode = false;
    private boolean[] keys = new boolean[256];

    public EditorPanel(World world, Camera camera, Renderer renderer) {
        this.world = world;
        this.camera = camera;
        this.renderer = renderer;
        this.palette = new BlockPalette();

        setLayout(new BorderLayout());
        setBackground(Color.BLACK);
        setFocusable(true);

        // Add palette to the right side
        add(palette, BorderLayout.EAST);

        // Mouse controls: click to get focus, and place/delete blocks
        // (previously this was split across two separate MouseListeners
        // that both handled mouseClicked - harmless but redundant)
        addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                requestFocusInWindow();
            }

            public void mousePressed(MouseEvent e) {
                lastMouse = e.getPoint();
                requestFocusInWindow();

                if (e.getButton() == MouseEvent.BUTTON1 && !e.isControlDown()) {
                    placeOrDeleteBlock(e.getX(), e.getY());
                }
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            public void mouseDragged(MouseEvent e) {
                int dx = e.getX() - lastMouse.x;
                int dy = e.getY() - lastMouse.y;

                if (SwingUtilities.isRightMouseButton(e) ||
                    (SwingUtilities.isLeftMouseButton(e) && e.isControlDown())) {
                    // Rotate camera
                    camera.rotate(-dy * 0.01f, -dx * 0.01f);
                } else if (SwingUtilities.isMiddleMouseButton(e)) {
                    // Pan camera
                    float[] right = camera.getRight();
                    camera.x -= right[0] * dx * 0.05f;
                    camera.z -= right[2] * dx * 0.05f;
                    camera.y += dy * 0.05f;
                }

                lastMouse = e.getPoint();
                repaint();
            }
        });

        // Mouse wheel for zoom: dolly the free camera forward/backward
        // along the direction it's facing. Previously this changed a
        // "distance" value that had no actual effect on the camera's
        // position at all - scrolling silently did nothing visually.
        addMouseWheelListener(new MouseWheelListener() {
            public void mouseWheelMoved(MouseWheelEvent e) {
                float[] fwd = camera.getForward();
                float amount = e.getWheelRotation() * 1.0f;
                camera.x += fwd[0] * amount;
                camera.y += fwd[1] * amount;
                camera.z += fwd[2] * amount;
                repaint();
            }
        });

        // Keyboard input is just recorded here; movement is applied once
        // per frame in update(). Previously the camera moved directly
        // inside keyPressed, which meant speed was tied to the OS's
        // key-repeat delay/rate instead of a steady frame rate - that's
        // what made movement feel stuttery and inconsistent.
        addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() < keys.length) keys[e.getKeyCode()] = true;
            }

            public void keyReleased(KeyEvent e) {
                if (e.getKeyCode() < keys.length) keys[e.getKeyCode()] = false;
            }
        });

        // If this panel loses focus while a key is physically held down
        // (clicking a palette button, switching to Play Mode, alt-tabbing),
        // keyReleased never fires and that key would stay "on" forever,
        // causing the camera to drift on its own. Clear everything on
        // focus loss to prevent that.
        addFocusListener(new FocusAdapter() {
            public void focusLost(FocusEvent e) {
                java.util.Arrays.fill(keys, false);
            }
        });
    }

    // Called once per frame by the main game loop timer in VoxelEngine.
    public void update() {
        float moveSpeed = 0.2f;
        float moveX = 0, moveZ = 0;

        // These match Camera.getForward()/getRight()'s sign convention (the
        // one that's actually consistent with what project() renders), so
        // W always moves toward where the camera is really looking, no
        // matter which way you've turned.
        if (keys[KeyEvent.VK_W]) {
            moveX -= (float)Math.sin(camera.yaw);
            moveZ += (float)Math.cos(camera.yaw);
        }
        if (keys[KeyEvent.VK_S]) {
            moveX += (float)Math.sin(camera.yaw);
            moveZ -= (float)Math.cos(camera.yaw);
        }
        if (keys[KeyEvent.VK_A]) {
            moveX -= (float)Math.cos(camera.yaw);
            moveZ -= (float)Math.sin(camera.yaw);
        }
        if (keys[KeyEvent.VK_D]) {
            moveX += (float)Math.cos(camera.yaw);
            moveZ += (float)Math.sin(camera.yaw);
        }

        // Normalize so diagonal movement isn't faster than straight movement
        float len = (float)Math.sqrt(moveX * moveX + moveZ * moveZ);
        if (len > 0) {
            moveX /= len;
            moveZ /= len;
            camera.x += moveX * moveSpeed;
            camera.z += moveZ * moveSpeed;
        }

        if (keys[KeyEvent.VK_SPACE]) camera.y += moveSpeed;
        if (keys[KeyEvent.VK_SHIFT]) camera.y -= moveSpeed;
    }

    private void placeOrDeleteBlock(int screenX, int screenY) {
        // Raycast from camera to find block
        float[] origin = {camera.x, camera.y, camera.z};
        float[] dir = getMouseRayDirection(screenX, screenY);

        // Raycast with very small steps for accuracy on all sides
        float maxDist = 50;
        float step = 0.01f; // Very small step to catch all faces

        int prevX = -999, prevY = -999, prevZ = -999;

        for (float t = 0.1f; t < maxDist; t += step) {
            float px = origin[0] + dir[0] * t;
            float py = origin[1] + dir[1] * t;
            float pz = origin[2] + dir[2] * t;

            int bx = (int)Math.floor(px);
            int by = (int)Math.floor(py);
            int bz = (int)Math.floor(pz);

            byte voxel = world.getVoxel(bx, by, bz);

            if (voxel != World.AIR) {
                // Hit a solid block
                if (deleteMode) {
                    world.setVoxel(bx, by, bz, World.AIR);
                    repaint();
                } else {
                    // Place block at previous position ONLY if we have a valid previous position
                    if (prevX != -999 && prevY != -999 && prevZ != -999) {
                        if (world.getVoxel(prevX, prevY, prevZ) == World.AIR) {
                            world.setVoxel(prevX, prevY, prevZ, selectedBlock);
                            repaint();
                        }
                    }
                }
                break; // Stop after first hit
            }

            // Update previous position only when we move to a new voxel
            if (bx != prevX || by != prevY || bz != prevZ) {
                prevX = bx;
                prevY = by;
                prevZ = bz;
            }
        }
        // DO NOT place blocks if we didn't hit anything - no random air placement!
    }

    private float[] getMouseRayDirection(int screenX, int screenY) {
        // Account for the palette on the right side
        int viewportWidth = getWidth() - palette.getPreferredSize().width;
        // Delegate to Camera so picking always matches what's rendered
        // (Camera.getRayDirection is the exact inverse of Camera.project)
        return camera.getRayDirection(screenX, screenY, viewportWidth, getHeight());
    }

    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D)g;

        int w = getWidth() - palette.getPreferredSize().width;
        renderer.renderWorld(g2d, world, camera, w, getHeight(), true);

        // Draw crosshair
        g2d.setColor(Color.WHITE);
        g2d.drawLine(w/2 - 10, getHeight()/2, w/2 + 10, getHeight()/2);
        g2d.drawLine(w/2, getHeight()/2 - 10, w/2, getHeight()/2 + 10);

        // Draw selected block info
        g2d.setColor(Color.WHITE);
        g2d.setFont(new Font("Arial", Font.BOLD, 14));
        String mode = deleteMode ? "DELETE" : "PLACE: " + World.getBlockName(selectedBlock);
        g2d.drawString(mode, 10, 20);
        g2d.drawString("Camera: " + (int)camera.x + ", " + (int)camera.y + ", " + (int)camera.z, 10, 40);
    }

    // Block palette panel
    private class BlockPalette extends JPanel {
        public BlockPalette() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBackground(new Color(50, 50, 50));
            setPreferredSize(new Dimension(180, 600));

            JLabel title = new JLabel("BLOCK PALETTE");
            title.setForeground(Color.WHITE);
            title.setAlignmentX(Component.CENTER_ALIGNMENT);
            add(title);
            add(Box.createVerticalStrut(10));

            // CAMERA SETTINGS SECTION
            JLabel cameraTitle = new JLabel("CAMERA SETTINGS");
            cameraTitle.setForeground(Color.YELLOW);
            cameraTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
            add(cameraTitle);
            add(Box.createVerticalStrut(5));

            JLabel scrollHint = new JLabel("(scroll to fly forward/back)");
            scrollHint.setForeground(Color.LIGHT_GRAY);
            scrollHint.setAlignmentX(Component.CENTER_ALIGNMENT);
            add(scrollHint);
            add(Box.createVerticalStrut(5));

            // Pitch slider (up/down angle)
            JLabel pitchLabel = new JLabel("Pitch: " + (int)Math.toDegrees(camera.pitch) + "°");
            pitchLabel.setForeground(Color.WHITE);
            pitchLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            add(pitchLabel);

            // Range matches Camera.rotate()'s own clamp (-85 to 85) -
            // previously this allowed +/-89, letting the slider push pitch
            // past what mouse-drag rotation would ever allow.
            JSlider pitchSlider = new JSlider(-85, 85, (int)Math.toDegrees(camera.pitch));
            pitchSlider.setMaximumSize(new Dimension(160, 30));
            pitchSlider.addChangeListener(e -> {
                camera.pitch = (float)Math.toRadians(pitchSlider.getValue());
                pitchLabel.setText("Pitch: " + pitchSlider.getValue() + "°");
            });
            add(pitchSlider);
            add(Box.createVerticalStrut(10));

            JLabel separator = new JLabel("----------");
            separator.setForeground(Color.WHITE);
            separator.setAlignmentX(Component.CENTER_ALIGNMENT);
            add(separator);
            add(Box.createVerticalStrut(10));

            // Delete mode toggle
            JButton deleteButton = new JButton("DELETE MODE");
            deleteButton.setAlignmentX(Component.CENTER_ALIGNMENT);
            deleteButton.setMaximumSize(new Dimension(160, 30));
            deleteButton.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    deleteMode = !deleteMode;
                    deleteButton.setBackground(deleteMode ? Color.RED : null);
                    deleteButton.setText(deleteMode ? "PLACE MODE" : "DELETE MODE");
                }
            });
            add(deleteButton);
            add(Box.createVerticalStrut(10));

            // Add block buttons
            for (byte i = 1; i < World.getBlockTypeCount(); i++) {
                addBlockButton(i);
            }
        }

        private void addBlockButton(final byte blockType) {
            JButton button = new JButton(World.getBlockName(blockType));
            button.setAlignmentX(Component.CENTER_ALIGNMENT);
            button.setMaximumSize(new Dimension(160, 30));
            button.setBackground(world.getBlockColor(blockType));
            button.setFocusable(false);

            button.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    selectedBlock = blockType;
                    deleteMode = false;
                    requestFocus();
                }
            });

            add(button);
            add(Box.createVerticalStrut(5));
        }
    }
}
