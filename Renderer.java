import java.awt.*;
import java.util.*;

public class Renderer {
    
    public Renderer() {
    }
    
    // Render the world from camera perspective
    public void renderWorld(Graphics2D g, World world, Camera camera, 
                           int screenWidth, int screenHeight, boolean drawGrid) {
        // Backdrop is just sky - solid blue, filling the whole screen behind
        // everything. There used to also be a static green "ground" rectangle
        // covering the bottom half of the screen, always, regardless of
        // where the camera was looking - so looking straight up still showed
        // green along the bottom edge. The actual ground is already provided
        // by the real voxel terrain drawn below; it doesn't need a fake
        // backdrop standing in for it too.
        g.setColor(new Color(135, 206, 235)); // Sky blue
        g.fillRect(0, 0, screenWidth, screenHeight);
        
        // Collect all visible voxels
        java.util.List<VoxelFace> faces = new java.util.ArrayList<VoxelFace>();
        
        int renderDistance = 50;
        for (int x = 0; x < world.getWidth(); x++) {
            for (int y = 0; y < world.getHeight(); y++) {
                for (int z = 0; z < world.getDepth(); z++) {
                    byte voxel = world.getVoxel(x, y, z);
                    if (voxel == World.AIR) continue;
                    
                    // Skip barrier blocks in play mode (make them invisible)
                    // In editor mode (drawGrid=true), they'll show with red tint
                    if (voxel == World.BARRIER && !drawGrid) continue;
                    
                    float dist = camera.distanceTo(x + 0.5f, y + 0.5f, z + 0.5f);
                    if (dist > renderDistance) continue;
                    
                    // Check which faces are visible (not adjacent to solid blocks)
                    addVisibleFaces(faces, world, x, y, z, voxel, camera, 
                                  screenWidth, screenHeight);
                }
            }
        }
        
        // Sort faces by distance (painter's algorithm)
        Collections.sort(faces, new Comparator<VoxelFace>() {
            public int compare(VoxelFace a, VoxelFace b) {
                return Float.compare(b.distance, a.distance);
            }
        });
        
        // Draw all faces
        for (VoxelFace face : faces) {
            g.setColor(face.color);
            g.fillPolygon(face.xPoints, face.yPoints, 4);
            
            if (drawGrid) {
                g.setColor(Color.BLACK);
                g.drawPolygon(face.xPoints, face.yPoints, 4);
            }
        }
    }
    
    private void addVisibleFaces(java.util.List<VoxelFace> faces, World world, 
                                int x, int y, int z, byte voxel, Camera camera,
                                int screenWidth, int screenHeight) {
        Color baseColor = world.getBlockColor(voxel);
        
        // Define cube vertices
        float[][] vertices = {
            {x, y, z},         // 0: bottom-left-back
            {x+1, y, z},       // 1: bottom-right-back
            {x+1, y+1, z},     // 2: top-right-back
            {x, y+1, z},       // 3: top-left-back
            {x, y, z+1},       // 4: bottom-left-front
            {x+1, y, z+1},     // 5: bottom-right-front
            {x+1, y+1, z+1},   // 6: top-right-front
            {x, y+1, z+1}      // 7: top-left-front
        };
        
        int[][] screenVerts = new int[8][2];
        float[] depths = new float[8];
        for (int i = 0; i < 8; i++) {
            screenVerts[i] = camera.project(vertices[i][0], vertices[i][1], 
                                           vertices[i][2], screenWidth, screenHeight);
            depths[i] = camera.cameraSpaceDepth(vertices[i][0], vertices[i][1], vertices[i][2]);
        }
        
        // Front face (+Z)
        if (!world.isSolid(x, y, z + 1)) {
            addFace(faces, screenVerts, depths, new int[]{4, 5, 6, 7}, baseColor, 
                   x, y, z+1, camera);
        }
        
        // Back face (-Z)
        if (!world.isSolid(x, y, z - 1)) {
            addFace(faces, screenVerts, depths, new int[]{1, 0, 3, 2}, baseColor.darker(), 
                   x, y, z, camera);
        }
        
        // Right face (+X)
        if (!world.isSolid(x + 1, y, z)) {
            addFace(faces, screenVerts, depths, new int[]{5, 1, 2, 6}, baseColor.darker(), 
                   x+1, y, z, camera);
        }
        
        // Left face (-X)
        if (!world.isSolid(x - 1, y, z)) {
            addFace(faces, screenVerts, depths, new int[]{0, 4, 7, 3}, baseColor.darker(), 
                   x, y, z, camera);
        }
        
        // Top face (+Y)
        if (!world.isSolid(x, y + 1, z)) {
            addFace(faces, screenVerts, depths, new int[]{3, 7, 6, 2}, baseColor.brighter(), 
                   x, y+1, z, camera);
        }
        
        // Bottom face (-Y)
        if (!world.isSolid(x, y - 1, z)) {
            addFace(faces, screenVerts, depths, new int[]{0, 1, 5, 4}, baseColor.darker().darker(), 
                   x, y, z, camera);
        }
    }
    
    private void addFace(java.util.List<VoxelFace> faces, int[][] screenVerts, float[] depths,
                        int[] indices, Color color, float cx, float cy, float cz,
                        Camera camera) {
        // Skip faces with any vertex behind (or right at) the near plane.
        // project() clamps the divide-by-zero so it won't crash, but a
        // vertex that's actually behind the camera still gets projected to
        // a wildly wrong screen position - this is what stops those points
        // from ballooning into huge, screen-covering polygons.
        float near = 0.15f;
        for (int idx : indices) {
            if (depths[idx] < near) return;
        }

        VoxelFace face = new VoxelFace();
        face.xPoints = new int[4];
        face.yPoints = new int[4];
        
        for (int i = 0; i < 4; i++) {
            face.xPoints[i] = screenVerts[indices[i]][0];
            face.yPoints[i] = screenVerts[indices[i]][1];
        }
        
        face.color = color;
        face.distance = camera.distanceTo(cx, cy, cz);
        faces.add(face);
    }
    
    private static class VoxelFace {
        int[] xPoints;
        int[] yPoints;
        Color color;
        float distance;
    }
}
