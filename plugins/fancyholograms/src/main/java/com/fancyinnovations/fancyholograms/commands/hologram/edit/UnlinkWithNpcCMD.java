package com.fancyinnovations.fancyholograms.commands.hologram.edit;

import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.Npc;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public class UnlinkWithNpcCMD extends FancyContext {

    public static final UnlinkWithNpcCMD INSTANCE = new UnlinkWithNpcCMD();

    protected UnlinkWithNpcCMD() {
    }

    @Command({"hologram edit <hologram> unlink_with_npc", "hologram edit <hologram> unlink_npc"})
    @Description("Unlinks the hologram from an NPC")
    @CommandPermission("fancyholograms.commands.hologram.edit.unlink_with_npc")
    public void unlink(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram
    ) {
        if (!isFancyNpcsEnabled()) {
            translator.translate("commands.hologram.edit.link_with_npc.fancynpcs_not_installed")
                    .withPrefix()
                    .send(actor.sender());
            return;
        }

        String npcName = hologram.getData().getLinkedNpcName();
        if (npcName == null) {
            translator.translate("commands.hologram.edit.unlink_with_npc.not_linked")
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .send(actor.sender());
            return;
        }

        hologram.getData().setLinkedNpcName(null);
        restoreDisplayName(npcName);

        if (config.isSaveOnChangedEnabled()) {
            plugin.getStorage().save(hologram.getData());
        }

        translator.translate("commands.hologram.edit.unlink_with_npc.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .send(actor.sender());
    }

    protected void restoreDisplayName(String name) {
        Npc npc = FancyNpcsPlugin.get().getNpcManager().getNpc(name);
        if (npc != null) {
            npc.getData().setDisplayName(npc.getData().getName());
            npc.updateForAll();
        }
    }
}
