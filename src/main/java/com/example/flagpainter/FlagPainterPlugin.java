package com.example.flagpainter;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class FlagPainterPlugin extends JavaPlugin {

    private PaintMenuListener menuListener;

    @Override
    public void onEnable() {
        this.menuListener = new PaintMenuListener(this);
        getServer().getPluginManager().registerEvents(menuListener, this);

        LiteralCommandNode<CommandSourceStack> paintCmd = Commands.literal("flagpaint")
                .executes(ctx -> {
                    if (ctx.getSource().getSender() instanceof Player player) {
                        menuListener.openMenu(player);
                    }
                    return Command.SINGLE_SUCCESS;
                })
                .build();

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(paintCmd)
        );
    }
}