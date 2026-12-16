package com.example.flagpainter;

import org.bukkit.entity.Player;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.jetbrains.annotations.NotNull;

import java.awt.Color;

public class FlagMapRenderer extends MapRenderer {

    private final Color[][] grid;
    private boolean rendered = false;

    public FlagMapRenderer(Color[][] grid) {
        super(false);
        this.grid = grid;
    }

    @Override
    public void render(@NotNull MapView map, @NotNull MapCanvas canvas, @NotNull Player player) {
        if (rendered) return;

        int rows = grid.length;       // 6
        int cols = grid[0].length;    // 9

        for (int mapX = 0; mapX < 128; mapX++) {
            for (int mapY = 0; mapY < 128; mapY++) {
                int col = Math.min(cols - 1, (mapX * cols) / 128);
                int row = Math.min(rows - 1, (mapY * rows) / 128);
                Color color = grid[row][col];
                if (color != null) {
                    canvas.setPixelColor(mapX, mapY, color);
                }
            }
        }

        rendered = true;
    }
}