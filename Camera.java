public class Camera {
    public float x, y, z;
    public float pitch, yaw;

    public Camera(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.pitch = 0;
        this.yaw = 0;
    }

    public void rotate(float deltaPitch, float deltaYaw) {
        pitch += deltaPitch;
        yaw += deltaYaw;

        // Clamp pitch to prevent camera going through floor or flipping over
        // Allow -85 to +85 degrees (don't let camera go too low or too high)
        float maxPitch = (float)Math.toRadians(85);
        float minPitch = (float)Math.toRadians(-85);

        if (pitch > maxPitch) pitch = maxPitch;
        if (pitch < minPitch) pitch = minPitch;
    }

    // First-person: the camera sits directly at the player's eye position.
    // No smoothing, no distance, no shoulder offset, no orbit/collision math
    // needed here at all - the player's own movement collision (in
    // Player.update()) already keeps this position valid, since the camera
    // just rides along with it. That's what got rid of the whole class of
    // "camera clips through walls" / "camera goes everywhere" bugs from the
    // third-person version - there's no separate camera position to go
    // wrong anymore.
    public void attachToPlayer(float playerX, float playerY, float playerZ, float eyeHeight) {
        this.x = playerX;
        this.y = playerY + eyeHeight;
        this.z = playerZ;
    }

    // Get camera forward direction (for movement)
    // NOTE: horizontal (X) component uses -sin(yaw), not +sin(yaw). project()
    // rotates points by -yaw when converting world space to camera space, so
    // the direction that actually renders as "straight ahead" is
    // (-sin(yaw), cos(yaw)), not (sin(yaw), cos(yaw)). Using the wrong sign
    // here was harmless at yaw=0 (sin(0)=0) but grew increasingly wrong the
    // more you turned, which is what made WASD feel like it "rotated the
    // wrong way" relative to the view as you looked around.
    // Vertical (Y) component is +sin(pitch): positive pitch now means
    // looking up (see project()'s pitch fix), so forward should tilt
    // upward (positive Y) as pitch increases.
    public float[] getForward() {
        return new float[] {
            (float)(-Math.sin(yaw) * Math.cos(pitch)),
            (float)(Math.sin(pitch)),
            (float)(Math.cos(yaw) * Math.cos(pitch))
        };
    }

    // Get camera right direction (for strafing)
    // Same fix as getForward(): the true rendered "right" direction is
    // (cos(yaw), sin(yaw)), matching the -yaw convention used in project().
    public float[] getRight() {
        return new float[] {
            (float)Math.cos(yaw),
            0,
            (float)(Math.sin(yaw))
        };
    }

    // Effective focal length in pixels, scaled to screen size so the
    // apparent field of view/zoom stays consistent no matter how the
    // window is resized.
    private float getFov(int screenHeight) {
        float safeHeight = Math.max(screenHeight, 1);
        return safeHeight * 0.65f;
    }

    // Raw camera-space depth of a world point, i.e. finalZ from project()
    // WITHOUT the divide-by-zero clamp. Used by the renderer to detect
    // vertices that are behind or right at the camera, so it can skip those
    // faces instead of letting project()'s clamp turn them into wildly
    // mis-projected, screen-covering polygons. This is what caused Play
    // Mode specifically to show "ground" when looking steeply up: the
    // camera there sits low, close to the ground blocks right around the
    // player, so their vertices are the ones most likely to end up behind
    // the near plane. The free Editor camera sits much higher, well clear
    // of any single block, so it rarely hit this.
    public float cameraSpaceDepth(float worldX, float worldY, float worldZ) {
        float dx = worldX - x;
        float dz = worldZ - z;

        float cosYaw = (float)Math.cos(-yaw);
        float sinYaw = (float)Math.sin(-yaw);
        float cosPitch = (float)Math.cos(pitch);
        float sinPitch = (float)Math.sin(pitch);

        float rz = dx * sinYaw + dz * cosYaw;
        float dy = worldY - y;
        return dy * sinPitch + rz * cosPitch;
    }

    // Project 3D point to 2D screen coordinates
    public int[] project(float worldX, float worldY, float worldZ,
                        int screenWidth, int screenHeight) {
        // Translate to camera space
        float dx = worldX - x;
        float dy = worldY - y;
        float dz = worldZ - z;

        // Rotate by camera orientation
        float cosYaw = (float)Math.cos(-yaw);
        float sinYaw = (float)Math.sin(-yaw);
        // NOTE: pitch here is NOT negated like yaw is. With cosPitch/sinPitch
        // using +pitch, positive pitch now rotates the view upward (matches
        // dragging the mouse up increasing pitch, and matches getForward()
        // below). Previously this used sin(-pitch)/cos(-pitch), which meant
        // increasing pitch actually tilted the camera DOWN - so trying to
        // look up just tilted you further into the floor.
        float cosPitch = (float)Math.cos(pitch);
        float sinPitch = (float)Math.sin(pitch);

        // Yaw rotation
        float rx = dx * cosYaw - dz * sinYaw;
        float rz = dx * sinYaw + dz * cosYaw;

        // Pitch rotation
        float ry = dy * cosPitch - rz * sinPitch;
        float finalZ = dy * sinPitch + rz * cosPitch;

        // Perspective projection
        float fov = getFov(screenHeight);
        if (finalZ < 0.1f) finalZ = 0.1f; // Avoid division by zero

        int screenX = (int)(screenWidth / 2 + (rx * fov / finalZ));
        int screenY = (int)(screenHeight / 2 - (ry * fov / finalZ));

        return new int[] {screenX, screenY};
    }

    // Inverse of project(): given a screen pixel, returns the world-space
    // unit direction of the ray passing through that pixel from the camera.
    // This is the exact mathematical inverse of project() above (same fov,
    // same rotation order) - keeping the two in sync is what makes mouse
    // picking in the editor line up with what's actually rendered on screen.
    public float[] getRayDirection(int screenX, int screenY, int screenWidth, int screenHeight) {
        float fov = getFov(screenHeight);

        float rx = (screenX - screenWidth / 2f) / fov;
        float ry = (screenHeight / 2f - screenY) / fov;
        float finalZ = 1f;

        // Inverse of project()'s (now-corrected) pitch rotation.
        float cosP = (float)Math.cos(pitch);
        float sinP = (float)Math.sin(pitch);
        float rz = -ry * sinP + finalZ * cosP;
        float dy = ry * cosP + finalZ * sinP;

        float cosA = (float)Math.cos(yaw);
        float sinA = (float)Math.sin(yaw);
        float dx = rx * cosA - rz * sinA;
        float dz = rx * sinA + rz * cosA;

        float len = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 0.0001f) len = 1f;
        return new float[] { dx / len, dy / len, dz / len };
    }

    // Get distance from camera to point
    public float distanceTo(float worldX, float worldY, float worldZ) {
        float dx = worldX - x;
        float dy = worldY - y;
        float dz = worldZ - z;
        return (float)Math.sqrt(dx*dx + dy*dy + dz*dz);
    }
}
