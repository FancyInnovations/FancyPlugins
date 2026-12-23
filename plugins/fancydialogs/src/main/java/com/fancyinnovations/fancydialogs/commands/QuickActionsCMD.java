package com.fancyinnovations.fancydialogs.commands;

import com.fancyinnovations.fancydialogs.quickactions.QuickActionsLauncher;
import org.bukkit.entity.Player;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public final class QuickActionsCMD {

    public static final QuickActionsCMD INSTANCE = new QuickActionsCMD();

    private QuickActionsCMD() {
    }

    @Command({"quickactions", "qa"})
    @Description("Opens the quick actions menu")
    @CommandPermission("fancydialogs.commands.quickactions")
    public void onQuickActionsOpen(
            final Player actor
    ) {
        QuickActionsLauncher.openMenu(actor);
    }
}
