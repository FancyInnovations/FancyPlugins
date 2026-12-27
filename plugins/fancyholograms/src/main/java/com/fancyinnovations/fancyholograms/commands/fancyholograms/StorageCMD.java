package com.fancyinnovations.fancyholograms.commands.fancyholograms;

import com.fancyinnovations.fancyholograms.commands.FancyContext;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public class StorageCMD extends FancyContext {

    public static final StorageCMD INSTANCE = new StorageCMD();

    protected StorageCMD() {
    }

    protected boolean saveHolograms() {
        return plugin.savePersistentHolograms();
    }

    protected boolean reloadHolograms() {
        return plugin.reloadHolograms();
    }

    @Command("fancyholograms storage save")
    @Description("Saves all holograms to the storage")
    @CommandPermission("fancyholograms.commands.fancyholograms.storage.save")
    public void save(
            final BukkitCommandActor actor
    ) {
        String message = saveHolograms()
                ? "commands.fancyholograms.storage.save.success"
                : "commands.fancyholograms.storage.save.failed";
        translator.translate(message)
                .withPrefix()
                .send(actor.sender());
    }

    @Command("fancyholograms storage load")
    @Description("Loads all holograms from the storage")
    @CommandPermission("fancyholograms.commands.fancyholograms.storage.load")
    public void load(
            final BukkitCommandActor actor
    ) {
        String message = reloadHolograms()
                ? "commands.fancyholograms.storage.load.success"
                : "commands.fancyholograms.storage.load.failed";
        translator.translate(message)
                .withPrefix()
                .send(actor.sender());
    }

}
