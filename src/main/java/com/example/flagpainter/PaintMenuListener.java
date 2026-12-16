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

    public static final String MENU_TITLE = "Flaggen-Maler (L-Klick: Malen | R-Klick: Loeschen)";
    private static final int ROWS = 6;
    private static final int COLS = 9;
    private static final int CANVAS_SLOTS = 45; // Slots 0..44 (5 Reihen Canvas)

    private final FlagPainterPlugin plugin;
    private final NamespacedKey customFlagKey;
    private final Map<UUID, Color> selectedColor = new HashMap<>();
    private final Map<UUID, Color[][]> playerCanvases = new HashMap<>();

    // Farbauswahl in der untersten Reihe (Slots 45..50)
    private record PaletteEntry(Material icon, Color color, String label) {}

    private static final List<PaletteEntry> PALETTE = List.of(
            new PaletteEntry(Material.RED_WOOL, new Color(180, 35, 35), "Rot"),
            new PaletteEntry(Material.BLUE_WOOL, new Color(35, 75, 195), "Blau"),
            new PaletteEntry(Material.YELLOW_WOOL, new Color(235, 195, 35), "Gelb"),
            new PaletteEntry(Material.GREEN_WOOL, new Color(45, 145, 55), "Gruen"),
            new PaletteEntry(Material.WHITE_WOOL, new Color(240, 240, 240), "Weiss"),
            new PaletteEntry(Material.BLACK_WOOL, new Color(25, 25, 28), "Schwarz")
    );

    public PaintMenuListener(FlagPainterPlugin plugin) {
        this.plugin = plugin;
        this.customFlagKey = new NamespacedKey(plugin, "custom_flag");
    }

    public void openMenu(Player player) {
        Color[][] grid = playerCanvases.computeIfAbsent(player.getUniqueId(), id -> createBlankGrid());
        Color currentColor = selectedColor.computeIfAbsent(player.getUniqueId(), id -> PALETTE.get(0).color());

        Inventory inv = Bukkit.createInventory(null, 54, Component.text(MENU_TITLE));

        // 1. Leinwand füllen (Slots 0..44)
        for (int slot = 0; slot < CANVAS_SLOTS; slot++) {
            int r = slot / COLS;
            int c = slot % COLS;
            inv.setItem(slot, createCanvasSlotItem(grid[r][c]));
        }

        // 2. Farbpalette (Slots 45..50)
        for (int i = 0; i < PALETTE.size(); i++) {
            PaletteEntry entry = PALETTE.get(i);
            boolean active = entry.color().equals(currentColor);
            ItemStack item = new ItemStack(entry.icon());
            ItemMeta meta = item.getItemMeta();
            meta.displayName(Component.text("Farbe: " + entry.label() + (active ? " [AKTIV]" : ""),
                    active ? NamedTextColor.GREEN : NamedTextColor.WHITE));
            item.setItemMeta(meta);
            inv.setItem(45 + i, item);
        }

        // 3. Leeren-Button (Slot 52)
        ItemStack clearBtn = new ItemStack(Material.BARRIER);
        ItemMeta clearMeta = clearBtn.getItemMeta();
        clearMeta.displayName(Component.text("Leinwand leeren", NamedTextColor.RED));
        clearBtn.setItemMeta(clearMeta);
        inv.setItem(52, clearBtn);

        // 4. Flagge-als-Karte erstellen (Slot 53)
        ItemStack craftBtn = new ItemStack(Material.FILLED_MAP);
        ItemMeta craftMeta = craftBtn.getItemMeta();
        craftMeta.displayName(Component.text("Flaggen-Karte erstellen", NamedTextColor.GOLD));
        craftBtn.setItemMeta(craftMeta);
        inv.setItem(53, craftBtn);

        player.openInventory(inv);
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!event.getView().getTitle().equals(MENU_TITLE)) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= 54) return;

        // Verhindert, dass Items aus dem Menü entnommen oder verschoben werden
        event.setCancelled(true);

        Color[][] grid = playerCanvases.computeIfAbsent(player.getUniqueId(), id -> createBlankGrid());

        // Klick auf Leinwand (Slots 0..44)
        if (rawSlot < CANVAS_SLOTS) {
            int r = rawSlot / COLS;
            int c = rawSlot % COLS;

            if (event.getClick() == ClickType.RIGHT) {
                grid[r][c] = new Color(240, 240, 240); // Weiss / radieren
            } else {
                Color active = selectedColor.computeIfAbsent(player.getUniqueId(), id -> PALETTE.get(0).color());
                grid[r][c] = active;
            }

            event.getInventory().setItem(rawSlot, createCanvasSlotItem(grid[r][c]));
            return;
        }

        // Klick auf Farbpalette (Slots 45..50)
        if (rawSlot >= 45 && rawSlot < 45 + PALETTE.size()) {
            PaletteEntry picked = PALETTE.get(rawSlot - 45);
            selectedColor.put(player.getUniqueId(), picked.color());
            openMenu(player);
            return;
        }

        // Leeren (Slot 52)
        if (rawSlot == 52) {
            playerCanvases.put(player.getUniqueId(), createBlankGrid());
            openMenu(player);
            return;
        }

        // Karte erstellen (Slot 53)
        if (rawSlot == 53) {
            ItemStack flagMap = buildFlagMapItem(player, grid);
            player.getInventory().addItem(flagMap);
            player.closeInventory();
            player.sendMessage(Component.text("Deine Flaggen-Karte ist fertig! Haeng sie in einen Rahmen.", NamedTextColor.GREEN));
        }
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent event) {
        if (event.getView().getTitle().equals(MENU_TITLE)) {
            event.setCancelled(true);
        }
    }

    private ItemStack buildFlagMapItem(Player player, Color[][] grid) {
        Color[][] copy = new Color[ROWS][COLS];
        for (int r = 0; r < ROWS; r++) {
            System.arraycopy(grid[r], 0, copy[r], 0, COLS);
        }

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

    private ItemStack createCanvasSlotItem(Color color) {
        Material mat = closestWool(color);
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text("Pixel", NamedTextColor.GRAY));
        stack.setItemMeta(meta);
        return stack;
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
        return best.icon();
    }

    private Color[][] createBlankGrid() {
        Color[][] grid = new Color[ROWS][COLS];
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                grid[r][c] = new Color(240, 240, 240);
            }
        }
        return grid;
    }
}