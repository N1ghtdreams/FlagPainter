package com.example.flagpainter;

import org.bukkit.entity.Player;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.jetbrains.annotations.NotNull;

import java.awt.Color;
import java.awt.image.BufferedImage;

public class FlagMapRenderer extends MapRenderer {

    private final BufferedImage image128;
    private boolean dirty = true;

    public FlagMapRenderer() {
        super(false);
        this.image128 = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        fill(FlagPresets.WHITE);
    }

    public void fill(Color color) {
        int rgb = color.getRGB();
        for (int x = 0; x < 128; x++) {
            for (int y = 0; y < 128; y++) {
                image128.setRGB(x, y, rgb);
            }
        }
        dirty = true;
    }

    public void setGrid(Color[][] grid) {
        int rows = grid.length;
        int cols = grid[0].length;
        for (int x = 0; x < 128; x++) {
            for (int y = 0; y < 128; y++) {
                int col = Math.min(cols - 1, (x * cols) / 128);
                int row = Math.min(rows - 1, (y * rows) / 128);
                Color c = grid[row][col];
                image128.setRGB(x, y, (c != null ? c : FlagPresets.WHITE).getRGB());
            }
        }
        dirty = true;
    }

    public void drawBrush(int centerX, int centerY, int radius, Color color) {
        int rgb = color.getRGB();
        int rSq = radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                if (dx * dx + dy * dy <= rSq) {
                    int px = centerX + dx;
                    int py = centerY + dy;
                    if (px >= 0 && px < 128 && py >= 0 && py < 128) {
                        image128.setRGB(px, py, rgb);
                    }
                }
            }
        }
        dirty = true;
    }

    @Override
    public void render(@NotNull MapView map, @NotNull MapCanvas canvas, @NotNull Player player) {
        if (!dirty) return;
        canvas.drawImage(0, 0, image128);
        dirty = false;
    }
}