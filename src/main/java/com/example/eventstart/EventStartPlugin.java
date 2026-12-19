package com.example.eventstart;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;

public class EventStartPlugin extends JavaPlugin implements Listener {

    private boolean frozen = false;
    private BukkitTask countdownTask;

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);

        // /eventfreeze -> alle zum Spawn teleportieren & einfrieren
        LiteralCommandNode<CommandSourceStack> freezeCmd = Commands.literal("eventfreeze")
                .requires(source -> source.getSender().hasPermission("eventstart.admin"))
                .executes(ctx -> {
                    Location spawn = ctx.getSource().getSender() instanceof Player p
                            ? p.getWorld().getSpawnLocation()
                            : Bukkit.getWorlds().get(0).getSpawnLocation();

                    frozen = true;
                    cancelCountdown();

                    for (Player player : Bukkit.getOnlinePlayers()) {
                        player.teleport(spawn);
                        player.sendMessage(Component.text("Alle wurden zum Spawn teleportiert! Warte auf den Start...", NamedTextColor.YELLOW));
                    }

                    ctx.getSource().getSender().sendMessage(Component.text("Alle Spieler wurden am Spawn eingefroren. Nutze /eventstart fuer den 60s-Timer.", NamedTextColor.GREEN));
                    return Command.SINGLE_SUCCESS;
                })
                .build();

        // /eventstart -> 60s Countdown starten, danach alle loslaufen lassen
        LiteralCommandNode<CommandSourceStack> startCmd = Commands.literal("eventstart")
                .requires(source -> source.getSender().hasPermission("eventstart.admin"))
                .executes(ctx -> {
                    if (countdownTask != null) {
                        ctx.getSource().getSender().sendMessage(Component.text("Der Countdown laeuft bereits!", NamedTextColor.RED));
                        return Command.SINGLE_SUCCESS;
                    }

                    frozen = true;
                    startCountdown(60);
                    ctx.getSource().getSender().sendMessage(Component.text("60-Sekunden-Countdown gestartet!", NamedTextColor.GREEN));
                    return Command.SINGLE_SUCCESS;
                })
                .build();

        // /eventunfreeze -> sofort freigeben
        LiteralCommandNode<CommandSourceStack> unfreezeCmd = Commands.literal("eventunfreeze")
                .requires(source -> source.getSender().hasPermission("eventstart.admin"))
                .executes(ctx -> {
                    cancelCountdown();
                    frozen = false;
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        player.sendMessage(Component.text("Du kannst dich wieder bewegen!", NamedTextColor.GREEN));
                    }
                    ctx.getSource().getSender().sendMessage(Component.text("Freeze wurde aufgehoben.", NamedTextColor.GREEN));
                    return Command.SINGLE_SUCCESS;
                })
                .build();

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(freezeCmd);
            event.registrar().register(startCmd);
            event.registrar().register(unfreezeCmd);
        });
    }

    @Override
    public void onDisable() {
        cancelCountdown();
        frozen = false;
    }

    private void startCountdown(int totalSeconds) {
        final int[] remaining = {totalSeconds};

        countdownTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            int sec = remaining[0];

            if (sec <= 0) {
                frozen = false;
                cancelCountdown();

                Title goTitle = Title.title(
                        Component.text("LOS!", NamedTextColor.GREEN, TextDecoration.BOLD),
                        Component.text("Das Event hat begonnen!", NamedTextColor.WHITE),
                        Title.Times.times(Duration.ZERO, Duration.ofSeconds(2), Duration.ofMillis(500))
                );

                for (Player player : Bukkit.getOnlinePlayers()) {
                    player.showTitle(goTitle);
                    player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 1.2f);
                }
                return;
            }

            for (Player player : Bukkit.getOnlinePlayers()) {
                player.sendActionBar(Component.text("Start in ", NamedTextColor.YELLOW)
                        .append(Component.text(sec + "s", NamedTextColor.GOLD, TextDecoration.BOLD)));

                if (sec == 60 || sec == 30 || sec == 10 || sec <= 5) {
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, sec <= 5 ? 1.5f : 1.0f);
                }
            }

            remaining[0]--;
        }, 0L, 20L);
    }

    private void cancelCountdown() {
        if (countdownTask != null) {
            countdownTask.cancel();
            countdownTask = null;
        }
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!frozen) return;

        // Umschauen erlauben, aber X/Y/Z-Bewegung blockieren
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;

        if (from.getX() != to.getX() || from.getZ() != to.getZ() || from.getY() != to.getY()) {
            event.setTo(new Location(from.getWorld(), from.getX(), from.getY(), from.getZ(), to.getYaw(), to.getPitch()));
        }
    }
}