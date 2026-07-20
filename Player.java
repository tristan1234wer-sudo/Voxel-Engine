import java.awt.*;

public class Player {
    public float x, y, z;
    public float rotation = 0; // Player facing direction
    public float velocityX = 0;
    public float velocityZ = 0;
    public float velocityY = 0;
    private float speed = 0.15f;
    private boolean onGround = false;

    // Horizontal collision half-width. Collision used to check only the
    // player's exact x,z point, which meant nothing stopped that point (and
    // the camera, which rides at the same x,z) from ending up right at, or
    // a hair's breadth inside, a solid block's face. Standing that close put
    // the camera's near clip plane inside the block itself, which is what
    // made its inner faces visible - it looked like you could "see inside"
    // stacked blocks. Keeping a small buffer away from every block face
    // stops the camera from ever getting close enough for that to happen.
    private static final float RADIUS = 0.35f;

    // How high above the player's feet the first-person camera sits.
    public static final float EYE_HEIGHT = 2.6f;
    
    // Player voxel model colors (based on uploaded image)
    private static final Color SKIN_COLOR = new Color(230, 200, 150);
    private static final Color HAIR_COLOR = new Color(139, 115, 85);
    private static final Color SHIRT_COLOR = new Color(0, 200, 255);
    private static final Color PANTS_COLOR = new Color(200, 50, 255);
    private static final Color EYE_COLOR = Color.BLACK;
    private static final Color MOUTH_COLOR = Color.BLACK;
    
    public Player(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }
    
    public void setPosition(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.velocityX = 0;
        this.velocityZ = 0;
        this.velocityY = 0;
    }
    
    public void move(float dx, float dz) {
        velocityX = dx * speed;
        velocityZ = dz * speed;
    }

    // True if a RADIUS-wide box centered on (testX, testZ) - at the
    // player's current feet and head height - is free of solid blocks.
    // Checking a box instead of a single point is what keeps the player
    // (and the camera riding along with it) a consistent minimum distance
    // from every block face, instead of letting them walk right up to
    // (or a hair into) one.
    private boolean isClear(World world, float testX, float testZ) {
        int minX = (int)Math.floor(testX - RADIUS);
        int maxX = (int)Math.floor(testX + RADIUS);
        int minZ = (int)Math.floor(testZ - RADIUS);
        int maxZ = (int)Math.floor(testZ + RADIUS);
        int feetY = (int)Math.floor(y);
        int headY = (int)Math.floor(y + 1);

        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                if (world.isSolid(cx, feetY, cz) || world.isSolid(cx, headY, cz)) {
                    return false;
                }
            }
        }
        return true;
    }
    
    public void update(World world) {
        // Horizontal movement with collision
        float newX = x + velocityX;
        float newZ = z + velocityZ;
        
        // Check collision at player's feet and body, using a small box
        // (RADIUS wide) around the tested position rather than a single
        // point - see RADIUS's comment above for why.
        boolean canMoveX = isClear(world, newX, z);
        boolean canMoveZ = isClear(world, x, newZ);
        
        if (canMoveX) x = newX;
        if (canMoveZ) z = newZ;
        
        // Check if standing on ground (check block directly below)
        int blockBelowX = (int)Math.floor(x);
        int blockBelowY = (int)Math.floor(y - 0.05f);
        int blockBelowZ = (int)Math.floor(z);
        
        onGround = world.isSolid(blockBelowX, blockBelowY, blockBelowZ);
        
        if (onGround) {
            // Snap to exact ground level to prevent bouncing
            float groundLevel = blockBelowY + 1.0f;
            if (Math.abs(y - groundLevel) < 0.1f) {
                y = groundLevel;
                velocityY = 0;
            } else if (y < groundLevel) {
                y = groundLevel;
                velocityY = 0;
            }
        } else {
            // Apply gravity when in air
            velocityY -= 0.015f;
            if (velocityY < -0.3f) velocityY = -0.3f; // Terminal velocity
            y += velocityY;
            
            // Don't fall below 0
            if (y < 0) {
                y = 0;
                velocityY = 0;
                onGround = true;
            }
        }
        
        // Rotation is controlled externally by GamePanel (camera direction)
        
        // Dampen velocity
        velocityX *= 0.7f;
        velocityZ *= 0.7f;
    }
    
    // Render the player as voxels with animation
    public void render(Graphics2D g, Camera camera, int screenWidth, int screenHeight) {
        // Animation offset for walking
        float walkCycle = (System.currentTimeMillis() % 1000) / 1000f * (float)Math.PI * 2;
        float legSwing = (float)Math.sin(walkCycle) * 0.2f;
        float armSwing = (float)Math.cos(walkCycle) * 0.15f;
        
        boolean isMoving = Math.abs(velocityX) > 0.01f || Math.abs(velocityZ) > 0.01f;
        float swing = isMoving ? 1.0f : 0.0f;
        
        // BODY PARTS - all relative to player position with rotation
        float cosRot = (float)Math.cos(rotation);
        float sinRot = (float)Math.sin(rotation);
        
        // Helper function to rotate offset around player
        // Original offset (ox, oz), rotated by player.rotation
        
        // Legs (bottom, animated)
        float leftLegOffX = -0.25f;
        float leftLegOffZ = legSwing * swing * 0.3f;
        float rightLegOffX = 0.25f;
        float rightLegOffZ = -legSwing * swing * 0.3f;
        
        // Rotate leg positions
        float leftLegX = x + (leftLegOffX * cosRot - leftLegOffZ * sinRot);
        float leftLegZ = z + (leftLegOffX * sinRot + leftLegOffZ * cosRot);
        float rightLegX = x + (rightLegOffX * cosRot - rightLegOffZ * sinRot);
        float rightLegZ = z + (rightLegOffX * sinRot + rightLegOffZ * cosRot);
        
        drawPlayerCube(g, camera, screenWidth, screenHeight,
                      leftLegX, y + 0.6f, leftLegZ, 0.4f, 1.2f, 0.4f, PANTS_COLOR);
        drawPlayerCube(g, camera, screenWidth, screenHeight,
                      rightLegX, y + 0.6f, rightLegZ, 0.4f, 1.2f, 0.4f, PANTS_COLOR);
        
        // Torso (middle)
        drawPlayerCube(g, camera, screenWidth, screenHeight,
                      x, y + 1.8f, z, 1.2f, 1.2f, 0.6f, SHIRT_COLOR);
        
        // Arms (attached to torso, animated)
        float leftArmOffX = -0.7f;
        float leftArmOffZ = armSwing * swing * 0.2f;
        float rightArmOffX = 0.7f;
        float rightArmOffZ = -armSwing * swing * 0.2f;
        
        // Rotate arm positions
        float leftArmX = x + (leftArmOffX * cosRot - leftArmOffZ * sinRot);
        float leftArmZ = z + (leftArmOffX * sinRot + leftArmOffZ * cosRot);
        float rightArmX = x + (rightArmOffX * cosRot - rightArmOffZ * sinRot);
        float rightArmZ = z + (rightArmOffX * sinRot + rightArmOffZ * cosRot);
        
        drawPlayerCube(g, camera, screenWidth, screenHeight,
                      leftArmX, y + 1.8f, leftArmZ, 0.4f, 1.0f, 0.4f, SHIRT_COLOR);
        drawPlayerCube(g, camera, screenWidth, screenHeight,
                      rightArmX, y + 1.8f, rightArmZ, 0.4f, 1.0f, 0.4f, SHIRT_COLOR);
        
        // Head (on top of body)
        drawPlayerCube(g, camera, screenWidth, screenHeight, 
                      x, y + 2.8f, z, 0.8f, 0.8f, 0.8f, SKIN_COLOR);
        
        // Hair on top of head
        drawPlayerCube(g, camera, screenWidth, screenHeight,
                      x, y + 3.3f, z, 0.85f, 0.25f, 0.85f, HAIR_COLOR);
    }
    
    private void drawPlayerCube(Graphics2D g, Camera camera, int screenWidth, int screenHeight,
                               float cx, float cy, float cz, float w, float h, float d, Color color) {
        // Project 3D cube to 2D screen with proper face culling
        float halfW = w / 2;
        float halfH = h / 2;
        float halfD = d / 2;
        
        // 8 corners of the cube
        float[][] corners = {
            {cx - halfW, cy - halfH, cz - halfD}, // 0: bottom-left-back
            {cx + halfW, cy - halfH, cz - halfD}, // 1: bottom-right-back
            {cx + halfW, cy + halfH, cz - halfD}, // 2: top-right-back
            {cx - halfW, cy + halfH, cz - halfD}, // 3: top-left-back
            {cx - halfW, cy - halfH, cz + halfD}, // 4: bottom-left-front
            {cx + halfW, cy - halfH, cz + halfD}, // 5: bottom-right-front
            {cx + halfW, cy + halfH, cz + halfD}, // 6: top-right-front
            {cx - halfW, cy + halfH, cz + halfD}  // 7: top-left-front
        };
        
        int[][] screenCorners = new int[8][2];
        for (int i = 0; i < 8; i++) {
            int[] proj = camera.project(corners[i][0], corners[i][1], corners[i][2], 
                                       screenWidth, screenHeight);
            screenCorners[i] = proj;
        }
        
        // Calculate camera position relative to cube for face culling
        float camDx = camera.x - cx;
        float camDy = camera.y - cy;
        float camDz = camera.z - cz;
        
        // Draw visible faces (back to front)
        // Front face (+Z) - visible if camera is in front
        if (camDz > 0) {
            g.setColor(color);
            drawQuad(g, screenCorners[4], screenCorners[5], screenCorners[6], screenCorners[7]);
        }
        
        // Back face (-Z) - visible if camera is behind
        if (camDz < 0) {
            g.setColor(color.darker());
            drawQuad(g, screenCorners[1], screenCorners[0], screenCorners[3], screenCorners[2]);
        }
        
        // Right face (+X) - visible if camera is to the right
        if (camDx > 0) {
            g.setColor(color.darker());
            drawQuad(g, screenCorners[5], screenCorners[1], screenCorners[2], screenCorners[6]);
        }
        
        // Left face (-X) - visible if camera is to the left
        if (camDx < 0) {
            g.setColor(color.darker());
            drawQuad(g, screenCorners[0], screenCorners[4], screenCorners[7], screenCorners[3]);
        }
        
        // Top face (+Y) - visible if camera is above
        if (camDy > 0) {
            g.setColor(color.brighter());
            drawQuad(g, screenCorners[3], screenCorners[7], screenCorners[6], screenCorners[2]);
        }
        
        // Bottom face (-Y) - visible if camera is below
        if (camDy < 0) {
            g.setColor(color.darker().darker());
            drawQuad(g, screenCorners[0], screenCorners[1], screenCorners[5], screenCorners[4]);
        }
    }
    
    private void drawQuad(Graphics2D g, int[] p1, int[] p2, int[] p3, int[] p4) {
        int[] xPoints = {p1[0], p2[0], p3[0], p4[0]};
        int[] yPoints = {p1[1], p2[1], p3[1], p4[1]};
        g.fillPolygon(xPoints, yPoints, 4);
        g.setColor(Color.BLACK);
        g.drawPolygon(xPoints, yPoints, 4);
    }
}
