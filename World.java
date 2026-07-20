import java.io.*;
import java.awt.Color;

public class World {
    private byte[][][] voxels;
    private int width, height, depth;
    
    // Block types
    public static final byte AIR = 0;
    public static final byte GRASS = 1;
    public static final byte DIRT = 2;
    public static final byte STONE = 3;
    public static final byte WOOD = 4;
    public static final byte LEAVES = 5;
    public static final byte SAND = 6;
    public static final byte WATER = 7;
    public static final byte BRICK = 8;
    public static final byte GLASS = 9;
    public static final byte BARRIER = 10; // Invisible barrier block
    
    // Block colors
    private static final Color[] BLOCK_COLORS = {
        new Color(0, 0, 0, 0),        // AIR (transparent)
        new Color(50, 200, 50),        // GRASS
        new Color(139, 90, 43),        // DIRT
        new Color(128, 128, 128),      // STONE
        new Color(139, 90, 0),         // WOOD
        new Color(34, 139, 34),        // LEAVES
        new Color(238, 214, 175),      // SAND
        new Color(30, 144, 255, 180),  // WATER (semi-transparent)
        new Color(178, 34, 34),        // BRICK
        new Color(173, 216, 230, 100), // GLASS (transparent)
        new Color(255, 0, 0, 50)       // BARRIER (mostly invisible, slight red tint in editor)
    };
    
    private static final String[] BLOCK_NAMES = {
        "Air", "Grass", "Dirt", "Stone", "Wood", 
        "Leaves", "Sand", "Water", "Brick", "Glass", "Barrier"
    };
    
    public World(int width, int height, int depth) {
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.voxels = new byte[width][height][depth];
        
        generateDefaultTerrain();
    }
    
    private void generateDefaultTerrain() {
        // Create a simple flat terrain
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                voxels[x][0][z] = GRASS;
            }
        }
    }
    
    public byte getVoxel(int x, int y, int z) {
        if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= depth) {
            return AIR;
        }
        return voxels[x][y][z];
    }
    
    public void setVoxel(int x, int y, int z, byte value) {
        if (x >= 0 && x < width && y >= 0 && y < height && z >= 0 && z < depth) {
            voxels[x][y][z] = value;
        }
    }
    
    public boolean isSolid(int x, int y, int z) {
        byte voxel = getVoxel(x, y, z);
        // Barrier blocks are solid (stop player) but invisible
        return voxel != AIR && voxel != WATER && voxel != GLASS;
    }
    
    public Color getBlockColor(byte blockType) {
        if (blockType >= 0 && blockType < BLOCK_COLORS.length) {
            return BLOCK_COLORS[blockType];
        }
        return Color.MAGENTA;
    }
    
    public static String getBlockName(byte blockType) {
        if (blockType >= 0 && blockType < BLOCK_NAMES.length) {
            return BLOCK_NAMES[blockType];
        }
        return "Unknown";
    }
    
    public static int getBlockTypeCount() {
        return BLOCK_NAMES.length;
    }
    
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getDepth() { return depth; }
    
    // Save world to file
    public void saveToFile(String filename) {
        try {
            DataOutputStream out = new DataOutputStream(
                new FileOutputStream(filename));
            
            out.writeInt(width);
            out.writeInt(height);
            out.writeInt(depth);
            
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    for (int z = 0; z < depth; z++) {
                        out.writeByte(voxels[x][y][z]);
                    }
                }
            }
            
            out.close();
        } catch (IOException e) {
            System.err.println("Error saving world: " + e.getMessage());
        }
    }
    
    // Load world from file
    public void loadFromFile(String filename) {
        try {
            DataInputStream in = new DataInputStream(
                new FileInputStream(filename));
            
            int w = in.readInt();
            int h = in.readInt();
            int d = in.readInt();
            
            if (w != width || h != height || d != depth) {
                System.err.println("World dimensions don't match!");
                in.close();
                return;
            }
            
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    for (int z = 0; z < depth; z++) {
                        voxels[x][y][z] = in.readByte();
                    }
                }
            }
            
            in.close();
        } catch (IOException e) {
            System.err.println("Error loading world: " + e.getMessage());
        }
    }
}
