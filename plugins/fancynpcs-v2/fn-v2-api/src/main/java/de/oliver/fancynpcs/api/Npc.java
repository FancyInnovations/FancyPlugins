package de.oliver.fancynpcs.api;

import de.oliver.fancylib.RandomUtils;
import de.oliver.fancylib.serverSoftware.ServerSoftware;
import de.oliver.fancylib.translations.Translator;
import de.oliver.fancynpcs.api.actions.ActionTrigger;
import de.oliver.fancynpcs.api.actions.NpcAction;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutor;
import de.oliver.fancynpcs.api.events.NpcInteractEvent;
import de.oliver.fancynpcs.api.utils.Interval;
import de.oliver.fancynpcs.api.utils.Interval.Unit;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public abstract class Npc {

    /**
     * Permission that bypasses the interaction cooldown of all NPCs.
     */
    public static final String BYPASS_COOLDOWN_PERMISSION = "fancynpcs.bypass.cooldown";

    private static final NpcAttribute INVISIBLE_ATTRIBUTE = FancyNpcsPlugin.get().getAttributeManager().getAttributeByName(EntityType.PLAYER, "invisible");
    private static final char[] localNameChars = {'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f', 'k', 'l', 'm', 'n', 'o', 'r'};
    protected final Map<UUID, Boolean> isTeamCreated = new ConcurrentHashMap<>();
    protected final Map<UUID, Boolean> isVisibleForPlayer = new ConcurrentHashMap<>();
    protected final Map<UUID, Boolean> isLookingAtPlayer = new ConcurrentHashMap<>();
    protected final Map<UUID, Long> lastPlayerInteraction = new ConcurrentHashMap<>();
    /**
     * Cached plugin instance to avoid expensive call via plugin manager.
     */
    protected final FancyNpcsPlugin fancyNpcsPlugin = FancyNpcsPlugin.get();
    protected final String teamName;
    private final Translator translator = fancyNpcsPlugin.getTranslator();
    protected NpcData data;
    protected boolean saveToFile;

    public Npc(NpcData data) {
        this.data = data;
        this.teamName = generateTeamName();
        this.saveToFile = true;
    }

    protected String generateLocalName() {
        StringBuilder localName = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            localName.append('&').append(localNameChars[(int) RandomUtils.randomInRange(0, localNameChars.length)]);
        }

        return ChatColor.translateAlternateColorCodes('&', localName.toString());
    }

    protected String generateTeamName() {
        return "npc-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    public abstract void create();

    public abstract void spawn(Player player);

    public void spawnForAll() {
        fancyNpcsPlugin.getNpcThread().submit(() -> {
            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                spawn(onlinePlayer);
            }
        });
    }

    public abstract void remove(Player player);

    public void removeForAll() {
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            remove(onlinePlayer);
        }
    }

    /**
     * Checks if the NPC should be visible for the player.
     *
     * @param player The player to check for.
     * @return True if the NPC should be visible for the player, otherwise false.
     */
    protected boolean shouldBeVisible(Player player) {
        if (!data.getVisibility().canSee(player, this)) {
            return false;
        }

        int visibilityDistance = (data.getVisibilityDistance() > -1) ? data.getVisibilityDistance() : fancyNpcsPlugin.getFancyNpcConfig().getVisibilityDistance();

        if (visibilityDistance == 0) {
            return false;
        }

        if (!data.isSpawnEntity()) {
            return false;
        }

        if (data.getLocation() == null) {
            return false;
        }

        if (player.getLocation().getWorld() != data.getLocation().getWorld()) {
            return false;
        }

        if (visibilityDistance != Integer.MAX_VALUE && data.getLocation().distanceSquared(player.getLocation()) > visibilityDistance * visibilityDistance) {
            return false;
        }

        return !fancyNpcsPlugin.getFancyNpcConfig().isSkipInvisibleNpcs()
                || !data.getAttributes().getOrDefault(INVISIBLE_ATTRIBUTE, "false").equalsIgnoreCase("true")
                || data.isGlowing() || !data.getEquipment().isEmpty();
    }

    public void checkAndUpdateVisibility(Player player) {
        fancyNpcsPlugin.getNpcThread().submit(() -> {
            boolean shouldBeVisible = shouldBeVisible(player);
            boolean wasVisible = isVisibleForPlayer.getOrDefault(player.getUniqueId(), false);

            if (shouldBeVisible && !wasVisible) {
                spawn(player);

                // Respawn the npc to fix visibility issues on Folia
                if (ServerSoftware.isFolia() && fancyNpcsPlugin.getFeatureFlagConfig().getFeatureFlag("enable-folia-visibility-fix").isEnabled()) {
                    fancyNpcsPlugin.getNpcThread().schedule(() -> {
                        remove(player);
                        spawn(player);
                    }, 100, TimeUnit.MILLISECONDS);
                }

            } else if (!shouldBeVisible && wasVisible) {
                remove(player);
            }
        });
    }

    public void checkAndUpdateVisibilityForAll() {
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            checkAndUpdateVisibility(onlinePlayer);
        }
    }

    public abstract void lookAt(Player player, Location location);

    public abstract void update(Player player, boolean swingArm);

    public void update(Player player) {
        update(player, fancyNpcsPlugin.getFancyNpcConfig().isSwingArmOnUpdate());
    }

    public void updateForAll(boolean swingArm) {
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            update(onlinePlayer, swingArm);
        }
    }

    public void updateForAll() {
        updateForAll(fancyNpcsPlugin.getFancyNpcConfig().isSwingArmOnUpdate());
    }

    public abstract void move(Player player, boolean swingArm);

    public void move(Player player) {
        move(player, fancyNpcsPlugin.getFancyNpcConfig().isSwingArmOnUpdate());
    }

    public void moveForAll(boolean swingArm) {
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            move(onlinePlayer, swingArm);
        }
    }

    public void moveForAll() {
        moveForAll(fancyNpcsPlugin.getFancyNpcConfig().isSwingArmOnUpdate());
    }

    public void interact(Player player) {
        interact(player, ActionTrigger.CUSTOM);
    }

    public boolean hasInteractionCooldownBypass(@NotNull Player player) {
        return player.hasPermission(BYPASS_COOLDOWN_PERMISSION) || player.hasPermission("fancynpcs.bypass.cooldown." + data.getName());
    }

    public void interact(Player player, ActionTrigger actionTrigger) {
        List<NpcAction.NpcActionData> actions = data.getActions(actionTrigger);
        boolean hasActions = !actions.isEmpty();
        if (!hasActions && (actionTrigger == ActionTrigger.LEFT_CLICK || actionTrigger == ActionTrigger.RIGHT_CLICK)) {
            hasActions = !data.getActions(ActionTrigger.ANY_CLICK).isEmpty();
        }
        boolean hasOnClick = data.getOnClick() != null;

        // Triggers without actions nor onClick handler neither check nor trigger the interaction cooldown.
        if ((hasActions || hasOnClick) && data.getInteractionCooldown() > 0 && !hasInteractionCooldownBypass(player)) {
            final long interactionCooldownMillis = (long) (data.getInteractionCooldown() * 1000);
            final long lastInteractionMillis = lastPlayerInteraction.getOrDefault(player.getUniqueId(), 0L);
            final Interval interactionCooldownLeft = Interval.between(lastInteractionMillis + interactionCooldownMillis, System.currentTimeMillis(), Unit.MILLISECONDS);
            if (interactionCooldownLeft.as(Unit.MILLISECONDS) > 0) {

                if (!fancyNpcsPlugin.getFancyNpcConfig().isInteractionCooldownMessageDisabled()) {
                    translator.translate("interaction_on_cooldown").replace("time", interactionCooldownLeft.toString()).send(player);
                }

                return;
            }
            lastPlayerInteraction.put(player.getUniqueId(), System.currentTimeMillis());
        }

        if (!new NpcInteractEvent(this, data.getOnClick(), actions, player, actionTrigger).callEvent()) {
            return;
        }

        // onClick
        if (data.getOnClick() != null) {
            data.getOnClick().accept(player);
        }

        // actions
        ActionExecutor.execute(actionTrigger, this, player);

        if (actionTrigger == ActionTrigger.LEFT_CLICK || actionTrigger == ActionTrigger.RIGHT_CLICK) {
            ActionExecutor.execute(ActionTrigger.ANY_CLICK, this, player);
        }
    }

    protected abstract void refreshEntityData(Player serverPlayer);

    public abstract int getEntityId();

    /**
     * Gets the backing Nms entity.
     *
     * <p><b>
     * DO NOT USE THIS METHOD! IT IS INTENDED FOR INTERNAL USE ONLY AND MAY CHANGE WITHOUT NOTICE.
     * IF YOU USE THIS METHOD, YOUR PLUGIN MAY BREAK IN FUTURE VERSIONS OF FANCYNPCS.
     * </p></b>
     * <p><b>
     * DO NOT ASK FOR SUPPORT IF YOU USE THIS METHOD - YOU WILL BE BANNED FROM THE DISCORD SERVER IF YOU ASK FOR SUPPORT ABOUT THIS METHOD!
     * </p></b>
     *
     * @param <T> the {@link NpcData#getType()} of the npc
     * @return the entity if the npc is created
     */
    @ApiStatus.Internal
    public abstract <T> T getNmsEntity_DO_NOT_USE();

    public NpcData getData() {
        return data;
    }

    public abstract float getEyeHeight();

    public Map<UUID, Boolean> getIsTeamCreated() {
        return isTeamCreated;
    }

    public Map<UUID, Boolean> getIsVisibleForPlayer() {
        return isVisibleForPlayer;
    }

    public boolean isShownFor(Player player) {
        return isVisibleForPlayer.getOrDefault(player.getUniqueId(), false);
    }

    public Map<UUID, Boolean> getIsLookingAtPlayer() {
        return isLookingAtPlayer;
    }

    public Map<UUID, Long> getLastPlayerInteraction() {
        return lastPlayerInteraction;
    }

    public boolean isDirty() {
        return data.isDirty();
    }

    public void setDirty(boolean dirty) {
        data.setDirty(dirty);
    }

    public boolean isSaveToFile() {
        return saveToFile;
    }

    public void setSaveToFile(boolean saveToFile) {
        this.saveToFile = saveToFile;
    }

    /**
     * Runs a task on the player's scheduler, when using Folia.
     *
     * @param player The player whose scheduler to run the task on.
     * @param task   The task to run.
     */
    @ApiStatus.Internal
    protected void runOnPlayerScheduler(Player player, Runnable task) {
        if (ServerSoftware.isFolia()) {
            player.getScheduler().run(
                    fancyNpcsPlugin.getPlugin(),
                    (t) -> task.run(),
                    null
            );
            return;
        }

        task.run();
    }
}
