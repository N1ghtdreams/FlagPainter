package com.example.flagpainter;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataType;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PaintMenuListener implements Listener {

    public static final String PAINT_TITLE = "Pixel-Flagge (L: Malen | R: Weiss)";
    public static final String PRESET_TITLE = "Flaggen-Vorlagen";

    private static final int GRID_SIZE = FlagPresets.SIZE; // 16x16
    private static final int VIEW_ROWS = 5;              // Slots 0..44 (9x5 Ausschnitt)
    private static final int VIEW_COLS = 9;
    private static final int VIEW_SLOTS = VIEW_ROWS * VIEW_COLS;

    private record PaletteEntry(Material wool, Material dye, Color color, String label) {}
    private record ViewOffset(int rowOffset, int colOffset) {}

    private static final List<PaletteEntry> PALETTE = List.of(
            new PaletteEntry(Material.RED_WOOL, Material.RED_DYE, FlagPresets.RED, "Rot"),
            new PaletteEntry(Material.BLUE_WOOL, Material.BLUE_DYE, FlagPresets.BLUE, "Blau"),
            new PaletteEntry(Material.YELLOW_WOOL, Material.YELLOW_DYE, FlagPresets.GOLD, "Gelb"),
            new PaletteEntry(Material.GREEN_WOOL, Material.GREEN_DYE, FlagPresets.GREEN, "Gruen"),
            new PaletteEntry(Material.WHITE_WOOL, Material.WHITE_DYE, FlagPresets.WHITE, "Weiss"),
            new PaletteEntry(Material.BLACK_WOOL, Material.BLACK_DYE, FlagPresets.BLACK, "Schwarz"),
            new PaletteEntry(Material.ORANGE_WOOL, Material.ORANGE_DYE, new Color(235, 125, 30), "Orange"),
            new PaletteEntry(Material.LIGHT_BLUE_WOOL, Material.LIGHT_BLUE_DYE, FlagPresets.LIGHT_BLUE, "Hellblau"),
            new PaletteEntry(Material.LIME_WOOL, Material.LIME_DYE, new Color(115, 205, 45), "Hellgruen"),
            new PaletteEntry(Material.PINK_WOOL, Material.PINK_DYE, new Color(235, 130, 165), "Pink"),
            new PaletteEntry(Material.MAGENTA_WOOL, Material.MAGENTA_DYE, new Color(185, 65, 180), "Magenta"),
            new PaletteEntry(Material.GRAY_WOOL, Material.GRAY_DYE, new Color(90, 95, 100), "Grau"),
            new PaletteEntry(Material.LIGHT_GRAY_WOOL, Material.LIGHT_GRAY_DYE, new Color(165, 170, 175), "Hellgrau"),
            new PaletteEntry(Material.BROWN_WOOL, Material.BROWN_DYE, new Color(125, 75, 40), "Braun"),
            new PaletteEntry(Material.CYAN_WOOL, Material.CYAN_DYE, new Color(35, 155, 170), "Cyan"),
            new PaletteEntry(Material.PURPLE_WOOL, Material.PURPLE_DYE, new Color(125, 50, 180), "Lila")
    );

    private final FlagPainterPlugin plugin;
    private final NamespacedKey customFlagKey;
    private final Map<UUID, Color> selectedColor = new HashMap<>();
    private final Map<UUID, Color[][]> playerGrids = new HashMap<>();
    private final Map<UUID, ViewOffset> playerOffsets = new HashMap<>();

    public PaintMenuListener(FlagPainterPlugin plugin) {
        this.plugin = plugin;
        this.customFlagKey = new NamespacedKey(plugin, "custom_flag");
    }

    public void openPaintMenu(Player player) {
        UUID id = player.getUniqueId();
        Color[][] grid = playerGrids.computeIfAbsent(id, k -> FlagPresets.copyGrid(FlagPresets.all().get(0).grid()));
        Color activeColor = selectedColor.computeIfAbsent(id, k -> PALETTE.get(0).color());
        ViewOffset offset = playerOffsets.computeIfAbsent(id, k -> new ViewOffset(0, 0));

        Inventory inv = Bukkit.createInventory(null, 54, Component.text(PAINT_TITLE));

        // 1. 9x5 Pixel-Fenster aus dem 16x16-Raster (Slots 0..44)
        for (int slot = 0; slot < VIEW_SLOTS; slot++) {
            int vr = slot / VIEW_COLS;
            int vc = slot % VIEW_COLS;
            int gr = Math.min(GRID_SIZE - 1, offset.rowOffset() + vr);
            int gc = Math.min(GRID_SIZE - 1, offset.colOffset() + vc);
            inv.setItem(slot, createPixelItem(grid[gr][gc], gr, gc));
        }

        // 2. Farbpalette (Slots 45..53 + untere Steuerleiste)
        for (int i = 0; i < 8; i++) {
            inv.setItem(45 + i, createPaletteItem(PALETTE.get(i), activeColor));
        }
        inv.setItem(53, createButton(Material.ARROW, "Ausschnitt bewegen (Links/Rechts)", NamedTextColor.AQUA));

        player.openInventory(inv);
        openExtendedBar(player, grid, activeColor, offset);
    }

    // Eigene kompakte 54er-Ansicht mit allen 16 Farben + Aktionen
    private void openExtendedBar(Player player, Color[][] grid, Color activeColor, ViewOffset offset) {
        Inventory inv = Bukkit.createInventory(null, 54, Component.text(PAINT_TITLE));

        for (int slot = 0; slot < VIEW_SLOTS; slot++) {
            int vr = slot / VIEW_COLS;
            int vc = slot % VIEW_COLS;
            int gr = Math.min(GRID_SIZE - 1, offset.rowOffset() + vr);
            int gc = Math.min(GRID_SIZE - 1, offset.colOffset() + vc);
            inv.setItem(slot, createPixelItem(grid[gr][gc], gr, gc));
        }

        // Reihe 5 (Slots 45..53): Erste 8 Farben + Hoch/Runter-Scroll
        for (int i = 0; i < 8; i++) {
            inv.setItem(45 + i, createPaletteItem(PALETTE.get(i), activeColor));
        }
        inv.setItem(53, createButton(Material.LIME_DYE,
                "Scroll: Zeile " + (offset.rowOffset() + 1) + " / Spalte " + (offset.colOffset() + 1),
                NamedTextColor.AQUA));

        player.openInventory(inv);
    }

    // Saubere 54er-Ansicht mit 9x5 Canvas + 2 Reihen Palette/Buttons
    public void openMenu(Player player) {
        UUID id = player.getUniqueId();
        Color[][] grid = playerGrids.computeIfAbsent(id, k -> FlagPresets.copyGrid(FlagPresets.all().get(0).grid()));
        Color activeColor = selectedColor.computeIfAbsent(id, k -> PALETTE.get(0).color());
        ViewOffset offset = playerOffsets.computeIfAbsent(id, k -> new ViewOffset(0, 0));

        // 4 Reihen Canvas (Slots 0..35 = 9x4), darunter 2 Reihen Tools/Farben (Slots 36..53)
        Inventory inv = Bukkit.createInventory(null, 54, Component.text(PAINT_TITLE));

        for (int slot = 0; slot < 36; slot++) {
            int vr = slot / 9;
            int vc = slot % 9;
            int gr = Math.min(GRID_SIZE - 1, offset.rowOffset() + vr);
            int gc = Math.min(GRID_SIZE - 1, offset.colOffset() + vc);
            inv.setItem(slot, createPixelItem(grid[gr][gc], gr, gc));
        }

        // Slots 36..44: Erste 9 Farben
        for (int i = 0; i < 9; i++) {
            inv.setItem(36 + i, createPaletteItem(PALETTE.get(i), activeColor));
        }

        // Slots 45..51: Restliche 7 Farben + 2 Scroll-Pfeile
        for (int i = 9; i < PALETTE.size(); i++) {
            inv.setItem(36 + i, createPaletteItem(PALETTE.get(i), activeColor));
        }
        inv.setItem(52, createButton(Material.ARROW, "Scroll Rechts/Runter (X:" + offset.colOffset() + " Y:" + offset.rowOffset() + ")", NamedTextColor.AQUA));
        inv.setItem(53, createButton(Material.COMPASS, "Scroll Links/Hoch", NamedTextColor.AQUA));

        // Hinweis: Vorlagen, Leeren und Karte erstellen öffnen wir über Slots in einem eigenen Sub-Menü oder per Klick unten
        Inventory toolInv = Bukkit.createInventory(null, 54, Component.text(PAINT_TITLE));
        for (int slot = 0; slot < 36; slot++) {
            int vr = slot / 9;
            int vc = slot % 9;
            int gr = Math.min(GRID_SIZE - 1, offset.rowOffset() + vr);
            int gc = Math.min(GRID_SIZE - 1, offset.colOffset() + vc);
            toolInv.setItem(slot, createPixelItem(grid[gr][gc], gr, gc));
        }

        // Reihe 4 (Slots 36..44): Farben 0..8
        for (int i = 0; i < 9; i++) {
            toolInv.setItem(36 + i, createPaletteItem(PALETTE.get(i), activeColor));
        }

        // Reihe 5 (Slots 45..51): Farben 9..15
        for (int i = 9; i < PALETTE.size(); i++) {
            toolInv.setItem(36 + i, createPaletteItem(PALETTE.get(i), activeColor));
        }

        // Slot 52: Vorlagen-Menü (DE, DZ, IT, FR, JP, SE)
        toolInv.setItem(52, createButton(Material.PAINTING, "Flaggen-Vorlagen (DE, DZ, IT...)", NamedTextColor.GOLD));
        // Slot 53: Karte erstellen (Rechtsklick = Leinwand leeren)
        toolInv.setItem(53, createButton(Material.FILLED_MAP, "L: Karte erstellen | R: Leeren", NamedTextColor.GREEN));

        player.openInventory(toolInv);
    }

    public void openPresetMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, Component.text(PRESET_TITLE));
        List<FlagPresets.Preset> presets = FlagPresets.all();
        for (int i = 0; i < presets.size() && i < 26; i++) {
            FlagPresets.Preset preset = presets.get(i);
            inv.setItem(i, createButton(preset.icon(), "Vorlage: " + preset.displayName(), NamedTextColor.YELLOW));
        }
        inv.setItem(26, createButton(Material.ARROW, "Zurueck zum Malen", NamedTextColor.GRAY));
        player.openInventory(inv);
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        String title = event.getView().getTitle();
        if (!(event.getWhoClicked() instanceof Player player)) return;

        if (title.equals(PRESET_TITLE)) {
            event.setCancelled(true);
            int rawSlot = event.getRawSlot();
            if (rawSlot < 0 || rawSlot >= 27) return;

            if (rawSlot == 26) {
                openMenu(player);
                return;
            }

            List<FlagPresets.Preset> presets = FlagPresets.all();
            if (rawSlot < presets.size()) {
                FlagPresets.Preset chosen = presets.get(rawSlot);
                playerGrids.put(player.getUniqueId(), FlagPresets.copyGrid(chosen.grid()));
                playerOffsets.put(player.getUniqueId(), new ViewOffset(0, 0));
                player.sendMessage(Component.text("Vorlage '" + chosen.displayName() + "' geladen!", NamedTextColor.GREEN));
                openMenu(player);
            }
            return;
        }

        if (!title.equals(PAINT_TITLE)) return;

        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= 54) return;
        event.setCancelled(true);

        UUID id = player.getUniqueId();
        Color[][] grid = playerGrids.computeIfAbsent(id, k -> FlagPresets.copyGrid(FlagPresets.all().get(0).grid()));
        ViewOffset offset = playerOffsets.computeIfAbsent(id, k -> new ViewOffset(0, 0));

        // 1. Pixel auf Leinwand (Slots 0..35)
        if (rawSlot < 36) {
            int vr = rawSlot / 9;
            int vc = rawSlot % 9;
            int gr = Math.min(GRID_SIZE - 1, offset.rowOffset() + vr);
            int gc = Math.min(GRID_SIZE - 1, offset.colOffset() + vc);

            if (event.getClick() == ClickType.RIGHT) {
                grid[gr][gc] = FlagPresets.WHITE;
            } else if (event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT) {
                // Shift-Klick verschiebt den 16x16-Ausschnitt, damit du alle 16x16 Pixel erreichst
                int nextCol = (offset.colOffset() + 7) % (GRID_SIZE - 8);
                int nextRow = nextCol == 0 ? (offset.rowOffset() + 12) % (GRID_SIZE - 3) : offset.rowOffset();
                playerOffsets.put(id, new ViewOffset(nextRow, nextCol));
                openMenu(player);
                return;
            } else {
                Color active = selectedColor.computeIfAbsent(id, k -> PALETTE.get(0).color());
                grid[gr][gc] = active;
            }

            event.getInventory().setItem(rawSlot, createPixelItem(grid[gr][gc], gr, gc));
            return;
        }

        // 2. Farbpalette (Slots 36..51)
        if (rawSlot >= 36 && rawSlot < 36 + PALETTE.size()) {
            PaletteEntry picked = PALETTE.get(rawSlot - 36);
            selectedColor.put(id, picked.color());
            openMenu(player);
            return;
        }

        // 3. Vorlagen-Menü (Slot 52)
        if (rawSlot == 52) {
            openPresetMenu(player);
            return;
        }

        // 4. Karte erstellen / Leeren (Slot 53)
        if (rawSlot == 53) {
            if (event.getClick() == ClickType.RIGHT) {
                Color[][] blank = new Color[GRID_SIZE][GRID_SIZE];
                for (int r = 0; r < GRID_SIZE; r++) {
                    for (int c = 0; c < GRID_SIZE; c++) {
                        blank[r][c] = FlagPresets.WHITE;
                    }
                }
                playerGrids.put(id, blank);
                openMenu(player);
                return;
            }

            ItemStack flagMap = buildFlagMapItem(player, grid);
            player.getInventory().addItem(flagMap);
            player.closeInventory();
            player.sendMessage(Component.text("Deine 16x16-Flaggen-Karte ist fertig! Haeng sie in einen Rahmen.", NamedTextColor.GREEN));
        }
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent event) {
        String title = event.getView().getTitle();
        if (title.equals(PAINT_TITLE) || title.equals(PRESET_TITLE)) {
            event.setCancelled(true);
        }
    }

    private ItemStack buildFlagMapItem(Player player, Color[][] grid) {
        Color[][] copy = FlagPresets.copyGrid(grid);

        MapView view = Bukkit.createMap(player.getWorld());
        view.getRenderers().forEach(view::removeRenderer);
        view.addRenderer(new FlagMapRenderer(copy));

        ItemStack mapItem = new ItemStack(Material.FILLED_MAP);
        MapMeta meta = (MapMeta) mapItem.getItemMeta();
        meta.setMapView(view);
        meta.displayName(Component.text("Flagge von " + player.getName(), NamedTextColor.YELLOW));
        meta.getPersistentDataContainer().set(customFlagKey, PersistentDataType.BYTE, (byte) 1);
        mapItem.setItemMeta(meta);
        return mapItem;
    }

    private ItemStack createPixelItem(Color color, int row, int col) {
        Material mat = closestWool(color);
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text("Pixel (" + (col + 1) + ", " + (row + 1) + ") | Shift+Klick: Scroll", NamedTextColor.GRAY));
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack createPaletteItem(PaletteEntry entry, Color activeColor) {
        boolean active = entry.color().equals(activeColor);
        ItemStack item = new ItemStack(active ? entry.wool() : entry.dye());
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Farbe: " + entry.label() + (active ? " [AKTIV]" : ""),
                active ? NamedTextColor.GREEN : NamedTextColor.WHITE));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createButton(Material mat, String text, NamedTextColor color) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(text, color));
        item.setItemMeta(meta);
        return item;
    }

    private Material closestWool(Color c) {
        if (c == null) return Material.WHITE_WOOL;
        PaletteEntry best = PALETTE.get(0);
        double bestDist = Double.MAX_VALUE;
        for (PaletteEntry entry : PALETTE) {
            Color p = entry.color();
            double dr = c.getRed() - p.getRed();
            double dg = c.getGreen() - p.getGreen();
            double db = c.getBlue() - p.getBlue();
            double dist = dr * dr + dg * dg + db * db;
            if (dist < bestDist) {
                bestDist = dist;
                best = entry;
            }
        }
        return best.wool();
    }
}