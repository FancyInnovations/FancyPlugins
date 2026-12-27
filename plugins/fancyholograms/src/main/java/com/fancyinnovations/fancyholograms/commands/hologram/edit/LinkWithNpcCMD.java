package com.fancyinnovations.fancyholograms.commands.hologram.edit;

import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.commands.suggestions.NpcNameSuggestion;
import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.Npc;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.annotation.SuggestWith;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public class LinkWithNpcCMD extends FancyContext {

    public static final LinkWithNpcCMD INSTANCE = new LinkWithNpcCMD();

    protected LinkWithNpcCMD() {
    }

    @Command({"hologram edit <hologram> link_with_npc <npc>"})
    @Description("Links the hologram with an NPC")
    @CommandPermission("fancyholograms.commands.hologram.edit.link_with_npc")
    public void link(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull @SuggestWith(NpcNameSuggestion.class) String npc
    ) {
        if (!isFancyNpcsEnabled()) {
            translator.translate("commands.hologram.edit.link_with_npc.fancynpcs_not_installed")
                    .withPrefix()
                    .send(actor.sender());
            return;
        }

        if (hologram.getData().getLinkedNpcName() != null) {
            translator.translate("commands.hologram.edit.link_with_npc.already_linked")
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .replace("npc", hologram.getData().getLinkedNpcName())
                    .send(actor.sender());
            return;
        }

        String npcName = findNpcName(npc);
        if (npcName == null) {
            translator.translate("commands.hologram.edit.link_with_npc.npc_not_found")
                    .withPrefix()
                    .replace("name", npc)
                    .send(actor.sender());
            return;
        }

        hologram.getData().setLinkedNpcName(npcName);

        syncHologram(hologram);

        if (config.isSaveOnChangedEnabled()) {
            plugin.getStorage().save(hologram.getData());
        }

        translator.translate("commands.hologram.edit.link_with_npc.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("npc", npcName)
                .send(actor.sender());
    }

    protected String findNpcName(String name) {
        Npc npc = FancyNpcsPlugin.get().getNpcManager().getNpc(name);
        return npc == null ? null : npc.getData().getName();
    }

    protected void syncHologram(Hologram hologram) {
        plugin.getControllerImpl().syncHologramWithNpc(hologram);
    }
}
