package de.oliver.fancynpcs.listeners;

import com.destroystokyo.paper.profile.ProfileProperty;
import de.oliver.fancynpcs.FancyNpcs;
import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.actions.NpcAction;
import de.oliver.fancynpcs.api.skins.SkinData;
import org.apache.logging.log4j.util.Strings;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PlayerJoinListener implements Listener {

    private final FancyNpcs plugin = FancyNpcs.getInstance();

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerJoin(PlayerJoinEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();

        // don't spawn the npc for player if he just joined
        int spawnDelayOnJoin = plugin.getFancyNpcConfig().getSpawnDelayOnJoin();
        if (spawnDelayOnJoin > 0) {
            plugin.getVisibilityTracker().addJoinDelayPlayer(uuid);
            plugin.getScheduler().runTaskLater(null, spawnDelayOnJoin, () -> plugin.getVisibilityTracker().removeJoinDelayPlayer(uuid));
        }

        // VisibilityTracker may see the player in Bukkit.getOnlinePlayers() before PlayerJoinEvent fires;
        // preserve true entries so an already-created team is not sent with CREATE a second time.
        for (Npc npc : plugin.getNpcManagerImpl().getAllNpcs()) {
            npc.getIsVisibleForPlayer().putIfAbsent(uuid, false);
            npc.getIsLookingAtPlayer().putIfAbsent(uuid, false);
            npc.getIsTeamCreated().putIfAbsent(uuid, false);
        }

        if (!plugin.getFancyNpcConfig().isMuteVersionNotification() && event.getPlayer().hasPermission("FancyNpcs.admin")) {
            plugin.getScheduler().runTaskAsynchronously(
                    () -> plugin.getVersionConfig().checkVersionAndDisplay(event.getPlayer(), true)
            );

            playerCommandAsOpWarning(event.getPlayer());
        }

        for (ProfileProperty property : event.getPlayer().getPlayerProfile().getProperties()) {
            if (!property.getName().equals("textures")) {
                continue;
            }

            SkinData skinData = new SkinData(
                    event.getPlayer().getUniqueId().toString(),
                    SkinData.SkinVariant.AUTO,
                    property.getValue(),
                    property.getSignature()
            );

            plugin.getSkinManagerImpl().getMemCache().addSkin(skinData);
        }
    }

    private void playerCommandAsOpWarning(Player p) {
        List<String> affected = new ArrayList<>();

        for (Npc npc : plugin.getNpcManagerImpl().getAllNpcs()) {
            for (List<NpcAction.NpcActionData> actions : npc.getData().getActions().values()) {
                for (NpcAction.NpcActionData action : actions) {
                    if (action.action().getName().equalsIgnoreCase("player_command_as_op")) {
                        affected.add(npc.getData().getName());
                    }
                }
            }
        }

        if (affected.isEmpty()) {
            return;
        }

        plugin.getTranslator().translate("player_command_as_op_warning")
                .withPrefix()
                .send(p);

        plugin.getTranslator().translate("player_command_as_op_warning_affected")
                .withPrefix()
                .replace("affected_npcs", Strings.join(affected, ','))
                .send(p);
    }
}
