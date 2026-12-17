package com.example.flagpainter;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class FlagPainterPlugin extends JavaPlugin implements Listener {

    private NamespacedKey canvasKey;
    private final Map<Integer, FlagMapRenderer> renderers = new HashMap<>();
    private final Map<UUID, Color> playerColors = new HashMap<>();

    private static final Map<String, Color> COLORS = Map.ofEntries(
            Map.entry("rot", FlagPresets.RED),
            Map.entry("blau", FlagPresets.BLUE),
            Map.entry("gelb", FlagPresets.GOLD),
            Map.entry("gruen", FlagPresets.GREEN),
            Map.entry("weiss", FlagPresets.WHITE),
            Map.entry("schwarz", FlagPresets.BLACK),
            Map.entry("orange", new Color(235, 125, 30)),
            Map.entry("hellblau", FlagPresets.LIGHT_BLUE),
            Map.entry("lila", new Color(125, 50, 180)),
            Map.entry("pink", new Color(235, 130, 165))
    );

    @Override
    public void onEnable() {
        this.canvasKey = new NamespacedKey(this, "live_canvas");
        getServer().getPluginManager().registerEvents(this, this);

        // /flagcanvas -> gibt eine leere Mal-Karte
        LiteralCommandNode<CommandSourceStack> canvasCmd = Commands.literal("flagcanvas")
                .executes(ctx -> {
                    if (ctx.getSource().getSender() instanceof Player player) {
                        MapView view = Bukkit.createMap(player.getWorld());
                        view.getRenderers().forEach(view::removeRenderer);
                        FlagMapRenderer renderer = new FlagMapRenderer();
                        view.addRenderer(renderer);
                        renderers.put(view.getId(), renderer);

                        ItemStack mapItem = new ItemStack(Material.FILLED_MAP);
                        MapMeta meta = (MapMeta) mapItem.getItemMeta();
                        meta.setMapView(view);
                        meta.displayName(Component.text("Mal-Leinwand", NamedTextColor.AQUA));
                        meta.getPersistentDataContainer().set(canvasKey, PersistentDataType.BYTE, (byte) 1);
                        mapItem.setItemMeta(meta);

                        player.getInventory().addItem(mapItem);
                        player.sendMessage(Component.text("Haeng die Leinwand in einen Rahmen und mal per Rechtsklick mit dem Fadenkreuz!", NamedTextColor.GREEN));
                    }
                    return Command.SINGLE_SUCCESS;
                })
                .build();

        // /flagcolor <farbe>
        LiteralCommandNode<CommandSourceStack> colorCmd = Commands.literal("flagcolor")
                .then(Commands.argument("farbe", StringArgumentType.word())
                        .executes(ctx -> {
                            if (ctx.getSource().getSender() instanceof Player player) {
                                String name = StringArgumentType.getString(ctx, "farbe").toLowerCase();
                                Color color = COLORS.get(name);
                                if (color == null) {
                                    player.sendMessage(Component.text("Farben: " + String.join(", ", COLORS.keySet()), NamedTextColor.RED));
                                    return Command.SINGLE_SUCCESS;
                                }
                                playerColors.put(player.getUniqueId(), color);
                                player.sendMessage(Component.text("Pinselfarbe: " + name, NamedTextColor.GREEN));
                            }
                            return Command.SINGLE_SUCCESS;
                        }))
                .build();

        // /flagpreset <de|dz|it|fr|jp|se>
        LiteralCommandNode<CommandSourceStack> presetCmd = Commands.literal("flagpreset")
                .then(Commands.argument("land", StringArgumentType.word())
                        .executes(ctx -> {
                            if (ctx.getSource().getSender() instanceof Player player) {
                                String id = StringArgumentType.getString(ctx, "land").toLowerCase();
                                ItemFrame frame = getTargetFrame(player);
                                if (frame == null) {
                                    player.sendMessage(Component.text("Schau direkt auf eine Leinwand im Rahmen!", NamedTextColor.RED));
                                    return Command.SINGLE_SUCCESS;
                                }
                                FlagMapRenderer renderer = getCanvasRenderer(frame.getItem());
                                if (renderer == null) return Command.SINGLE_SUCCESS;

                                FlagPresets.Preset match = FlagPresets.all().stream()
                                        .filter(p -> p.id().equalsIgnoreCase(id))
                                        .findFirst()
                                        .orElse(null);
                                if (match == null) {
                                    player.sendMessage(Component.text("Vorlagen: de, dz, it, fr, jp, se", NamedTextColor.RED));
                                    return Command.SINGLE_SUCCESS;
                                }
                                renderer.setGrid(match.grid());
                                player.sendMessage(Component.text("Vorlage '" + match.displayName() + "' geladen!", NamedTextColor.GREEN));
                            }
                            return Command.SINGLE_SUCCESS;
                        }))
                .build();

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(canvasCmd);
            event.registrar().register(colorCmd);
            event.registrar().register(presetCmd);
        });
    }

    @EventHandler
    public void onPaintRightClick(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof ItemFrame frame)) return;
        FlagMapRenderer renderer = getCanvasRenderer(frame.getItem());
        if (renderer == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();
        Color color = playerColors.getOrDefault(player.getUniqueId(), FlagPresets.RED);
        paintAtCrosshair(player, frame, renderer, color);
    }

    @EventHandler
    public void onEraseLeftClick(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (!(event.getEntity() instanceof ItemFrame frame)) return;
        FlagMapRenderer renderer = getCanvasRenderer(frame.getItem());
        if (renderer == null) return;

        event.setCancelled(true);
        paintAtCrosshair(player, frame, renderer, FlagPresets.WHITE);
    }

    private void paintAtCrosshair(Player player, ItemFrame frame, FlagMapRenderer renderer, Color color) {
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult hit = frame.getWorld().rayTraceEntities(eye, dir, 6.0, e -> e.equals(frame));
        if (hit == null || hit.getHitPosition() == null) return;

        Vector pos = hit.getHitPosition();
        Location fLoc = frame.getLocation();
        BlockFace face = frame.getFacing();

        double u = 0.5;
        double v = 0.5 - (pos.getY() - fLoc.getY());

        switch (face) {
            case NORTH -> u = 0.5 - (pos.getX() - fLoc.getX());
            case SOUTH -> u = 0.5 + (pos.getX() - fLoc.getX());
            case WEST -> u = 0.5 + (pos.getZ() - fLoc.getZ());
            case EAST -> u = 0.5 - (pos.getZ() - fLoc.getZ());
            default -> {
                return;
            }
        }

        int mapX = (int) Math.max(0, Math.min(127, Math.round(u * 127.0)));
        int mapY = (int) Math.max(0, Math.min(127, Math.round(v * 127.0)));
        renderer.drawBrush(mapX, mapY, 3, color);
    }

    private ItemFrame getTargetFrame(Player player) {
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult hit = player.getWorld().rayTraceEntities(eye, dir, 6.0, e -> e instanceof ItemFrame);
        if (hit != null && hit.getHitEntity() instanceof ItemFrame frame) {
            return frame;
        }
        return null;
    }

    private FlagMapRenderer getCanvasRenderer(ItemStack item) {
        if (item == null || item.getType() != Material.FILLED_MAP) return null;
        if (!(item.getItemMeta() instanceof MapMeta meta)) return null;
        if (!meta.getPersistentDataContainer().has(canvasKey, PersistentDataType.BYTE)) return null;
        MapView view = meta.getMapView();
        if (view == null) return null;
        return renderers.get(view.getId());
    }
}