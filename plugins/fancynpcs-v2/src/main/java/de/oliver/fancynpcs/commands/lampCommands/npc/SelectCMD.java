package de.oliver.fancynpcs.commands.lampCommands.npc;

import de.oliver.fancynpcs.FancyNpcs;
import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.commands.lampCommands.FancyContext;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public final class SelectCMD extends FancyContext {
    public static final SelectCMD INSTANCE = new SelectCMD();
    public static final NamespacedKey SELECTED_NPC_KEY = new NamespacedKey(FancyNpcs.getInstance(), "selected_npc");

    private SelectCMD() {
    }

    public static @Nullable Npc getSelectedNpc(@NotNull Player player) {
        String id = player.getPersistentDataContainer().get(SELECTED_NPC_KEY, PersistentDataType.STRING);
        return id == null ? null : FancyNpcs.getInstance().getNpcManager().getNpcById(id);
    }

    public static void selectNpc(@NotNull Player player, @NotNull Npc npc) {
        player.getPersistentDataContainer().set(SELECTED_NPC_KEY, PersistentDataType.STRING, npc.getData().getId());
    }

    @Command("npc select <npc>")
    @CommandPermission("fancynpcs.command.npc.select")
    public void onSelect(final BukkitCommandActor actor, final @NotNull Npc npc) {
        Player player = actor.requirePlayer();
        selectNpc(player, npc);
        translator.translate("npc_select_success").withPrefix().replace("npc", npc.getData().getName()).send(player);
    }
}
