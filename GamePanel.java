import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;

public class GamePanel extends JPanel {
    private World world;
    private Camera camera;
    private Player player;
    private Renderer renderer;

    private boolean[] keys = new boolean[256];

    // Called when the player presses '=' to leave Play Mode. Needed because
    // with mouse look active the cursor is hidden and pinned to center, so
    // the "Switch to Editor Mode" button up in the control panel is
    // physically impossible to click on - this is the keyboard way out.
    private Runnable exitToEditor;

    // For FPS-style mouse look: the pointer is hidden and continuously
    // warped back to the panel's center after every movement, so there's
    // no screen edge to run out of room against - you can keep turning by
    // just moving the mouse, the way the click-and-drag scheme never could.
    private Robot robot;
    private Point screenCenter;
    private boolean recentering = false;
    private static final Cursor BLANK_CURSOR = Toolkit.getDefaultToolkit().createCustomCursor(
        new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB), new Point(0, 0), "blank");

    public GamePanel(World world, Camera camera, Player player, Renderer renderer, Runnable exitToEditor) {
        this.world = world;
        this.camera = camera;
        this.player = player;
        this.renderer = renderer;
        this.exitToEditor = exitToEditor;

        setBackground(Color.BLACK);
        setFocusable(true);

        try {
            robot = new Robot();
        } catch (AWTException e) {
            // No permission/support for synthetic mouse control on this
            // system - fall back to leaving the cursor visible and free.
            // Look will just stop at the screen edge in that case, same as
            // before, rather than crashing.
            robot = null;
        }

        // Keyboard input
        addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() < keys.length) {
                    // Only fire on the initial press, not on OS key-repeat -
                    // keys[...] is still false the first time this key goes
                    // down, and only gets set true right after this check.
                    if (e.getKeyCode() == KeyEvent.VK_EQUALS && !keys[e.getKeyCode()]) {
                        if (exitToEditor != null) exitToEditor.run();
                    }
                    keys[e.getKeyCode()] = true;
                }
            }

            public void keyReleased(KeyEvent e) {
                if (e.getKeyCode() < keys.length) {
                    keys[e.getKeyCode()] = false;
                }
            }
        });

        // Prevent movement getting "stuck on" if focus is lost mid-keypress
        // (e.g. clicking a UI button or alt-tabbing away) - without this,
        // keyReleased never fires and the player keeps moving on its own.
        // Mouse look is also tied to focus: captured (hidden, recentered)
        // while this panel has focus, released back to a normal free
        // cursor the moment it doesn't (e.g. switching to Editor Mode).
        addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) {
                enableMouseLook();
            }

            public void focusLost(FocusEvent e) {
                java.util.Arrays.fill(keys, false);
                disableMouseLook();
            }
        });

        // Mouse look: any pointer movement rotates the camera, whether or
        // not a button is held (mouseMoved fires with no button down,
        // mouseDragged fires with one held - we want both). Each real
        // movement is measured against the last known center, then the
        // pointer is warped straight back to center so it can never reach
        // an edge.
        MouseMotionAdapter lookHandler = new MouseMotionAdapter() {
            public void mouseMoved(MouseEvent e) {
                handleMouseLook(e);
            }

            public void mouseDragged(MouseEvent e) {
                handleMouseLook(e);
            }
        };
        addMouseMotionListener(lookHandler);
    }

    private void handleMouseLook(MouseEvent e) {
        if (recentering) {
            // This event is the synthetic one caused by our own
            // recenterMouse() call below, not real input - skip it so it
            // doesn't get read as a huge, wrong rotation.
            recentering = false;
            return;
        }
        if (screenCenter == null || !isShowing()) return;

        Point current = e.getLocationOnScreen();
        int dx = current.x - screenCenter.x;
        int dy = current.y - screenCenter.y;

        if (dx != 0 || dy != 0) {
            camera.rotate(-dy * 0.005f, -dx * 0.005f);
        }

        recenterMouse();
    }

    private void recenterMouse() {
        if (robot == null || !isShowing()) return;

        Point center = new Point(getWidth() / 2, getHeight() / 2);
        SwingUtilities.convertPointToScreen(center, this);
        screenCenter = center;
        recentering = true;
        robot.mouseMove(center.x, center.y);
    }

    private void enableMouseLook() {
        setCursor(BLANK_CURSOR);
        recenterMouse();
    }

    private void disableMouseLook() {
        setCursor(Cursor.getDefaultCursor());
        screenCenter = null;
    }

    public void update() {
        // Handle player movement based on view direction
        float moveX = 0;
        float moveZ = 0;

        // Same convention as Camera.getForward()/getRight(): forward's X
        // component is -sin(yaw), right's Z component is +sin(yaw). This is
        // what actually matches the direction rendered by project(), so
        // movement stays aligned with the view at every yaw instead of
        // drifting off as you turn.
        float cameraYaw = camera.yaw;
        float forwardX = -(float)Math.sin(cameraYaw);
        float forwardZ = (float)Math.cos(cameraYaw);
        float rightX = (float)Math.cos(cameraYaw);
        float rightZ = (float)Math.sin(cameraYaw);

        // WASD movement, relative to where the camera is looking
        if (keys[KeyEvent.VK_W]) {
            moveX += forwardX;
            moveZ += forwardZ;
        }
        if (keys[KeyEvent.VK_S]) {
            moveX -= forwardX;
            moveZ -= forwardZ;
        }
        if (keys[KeyEvent.VK_A]) {
            moveX -= rightX;
            moveZ -= rightZ;
        }
        if (keys[KeyEvent.VK_D]) {
            moveX += rightX;
            moveZ += rightZ;
        }

        // Normalize movement
        float length = (float)Math.sqrt(moveX * moveX + moveZ * moveZ);
        if (length > 0) {
            moveX /= length;
            moveZ /= length;
        }

        // The (unrendered) player faces the same direction as the camera
        player.rotation = camera.yaw;

        player.move(moveX, moveZ);
        player.update(world);

        // Camera rides along at the player's eye height. No separate
        // camera collision is needed - player.update() above already
        // resolved movement against the world, so this position is
        // always valid.
        camera.attachToPlayer(player.x, player.y, player.z, Player.EYE_HEIGHT);
    }

    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D)g;

        // Render world
        renderer.renderWorld(g2d, world, camera, getWidth(), getHeight(), false);

        // First person: we don't render our own body (previously this drew
        // the player's model right around the camera's own eye position,
        // which would have looked like being trapped inside your own torso)

        // Draw HUD
        g2d.setColor(Color.WHITE);
        g2d.setFont(new Font("Arial", Font.BOLD, 14));
        g2d.drawString("PLAY MODE", 10, 20);
        g2d.drawString("WASD: Move | Mouse: Look | =: Editor Mode", 10, 40);
        g2d.drawString("Position: " + (int)player.x + ", " + (int)player.y + ", " + (int)player.z, 10, 60);

        // Draw crosshair
        g2d.setColor(new Color(255, 255, 255, 200));
        int cx = getWidth() / 2;
        int cy = getHeight() / 2;
        g2d.drawLine(cx - 8, cy, cx + 8, cy);
        g2d.drawLine(cx, cy - 8, cx, cy + 8);
    }
}
