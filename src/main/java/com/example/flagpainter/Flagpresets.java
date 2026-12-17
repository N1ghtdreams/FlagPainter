package com.example.flagpainter;

import org.bukkit.Material;

import java.awt.Color;
import java.util.List;

public final class FlagPresets {

    public static final int SIZE = 16;

    public record Preset(String id, String displayName, Material icon, Color[][] grid) {}

    public static final Color BLACK = new Color(25, 25, 28);
    public static final Color RED = new Color(195, 35, 45);
    public static final Color GOLD = new Color(240, 195, 25);
    public static final Color WHITE = new Color(245, 245, 245);
    public static final Color GREEN = new Color(25, 135, 65);
    public static final Color BLUE = new Color(30, 75, 190);
    public static final Color LIGHT_BLUE = new Color(110, 175, 235);

    private FlagPresets() {}

    public static List<Preset> all() {
        return List.of(
                new Preset("de", "Deutschland", Material.RED_BANNER, germany()),
                new Preset("dz", "Algerien", Material.GREEN_BANNER, algeria()),
                new Preset("it", "Italien", Material.LIME_BANNER, italy()),
                new Preset("fr", "Frankreich", Material.BLUE_BANNER, france()),
                new Preset("jp", "Japan", Material.WHITE_BANNER, japan()),
                new Preset("se", "Schweden", Material.YELLOW_BANNER, sweden())
        );
    }

    public static Color[][] copyGrid(Color[][] source) {
        Color[][] copy = new Color[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            System.arraycopy(source[r], 0, copy[r], 0, SIZE);
        }
        return copy;
    }

    private static Color[][] blank(Color fill) {
        Color[][] g = new Color[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                g[r][c] = fill;
            }
        }
        return g;
    }

    private static Color[][] germany() {
        Color[][] g = new Color[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            Color stripe = r < 5 ? BLACK : (r < 11 ? RED : GOLD);
            for (int c = 0; c < SIZE; c++) {
                g[r][c] = stripe;
            }
        }
        return g;
    }

    private static Color[][] italy() {
        Color[][] g = new Color[SIZE][SIZE];
        for (int c = 0; c < SIZE; c++) {
            Color stripe = c < 5 ? GREEN : (c < 11 ? WHITE : RED);
            for (int r = 0; r < SIZE; r++) {
                g[r][c] = stripe;
            }
        }
        return g;
    }

    private static Color[][] france() {
        Color[][] g = new Color[SIZE][SIZE];
        for (int c = 0; c < SIZE; c++) {
            Color stripe = c < 5 ? BLUE : (c < 11 ? WHITE : RED);
            for (int r = 0; r < SIZE; r++) {
                g[r][c] = stripe;
            }
        }
        return g;
    }

    private static Color[][] japan() {
        Color[][] g = blank(WHITE);
        for (int r = 5; r <= 10; r++) {
            for (int c = 5; c <= 10; c++) {
                boolean corner = (r == 5 || r == 10) && (c == 5 || c == 10);
                if (!corner) {
                    g[r][c] = RED;
                }
            }
        }
        return g;
    }

    private static Color[][] sweden() {
        Color[][] g = blank(BLUE);
        for (int r = 6; r <= 9; r++) {
            for (int c = 0; c < SIZE; c++) {
                g[r][c] = GOLD;
            }
        }
        for (int r = 0; r < SIZE; r++) {
            for (int c = 5; c <= 8; c++) {
                g[r][c] = GOLD;
            }
        }
        return g;
    }

    private static Color[][] algeria() {
        Color[][] g = new Color[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                g[r][c] = c < 8 ? GREEN : WHITE;
            }
        }

        // Roter Halbmond in der Mitte
        int[][] crescent = {
                {4, 8}, {4, 9},
                {5, 7}, {5, 10},
                {6, 6},
                {7, 6},
                {8, 6},
                {9, 6},
                {10, 7}, {10, 10},
                {11, 8}, {11, 9}
        };
        for (int[] p : crescent) {
            g[p[0]][p[1]] = RED;
        }

        // Kleiner roter Stern rechts im Halbmond
        int[][] star = {
                {6, 10},
                {7, 9}, {7, 10}, {7, 11},
                {8, 9}, {8, 11},
                {9, 9}, {9, 11}
        };
        for (int[] p : star) {
            g[p[0]][p[1]] = RED;
        }

        return g;
    }
}