package com.fancyinnovations.fancyholograms.controller;

import com.fancyinnovations.fancyholograms.api.HologramController;
import com.fancyinnovations.fancyholograms.api.data.DisplayHologramData;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.util.FoliaSchedulerHelper;
import com.google.common.cache.CacheBuilder;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import de.oliver.fancylib.serverSoftware.ServerSoftware;
import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.NpcAttribute;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public class HologramControllerImpl implements HologramController {

    private static final long TASK_FAILURE_LOG_COOLDOWN_MS = 60_000L;
    /**
     * Last time a failure was logged per task/hologram key, to avoid flooding the console every tick.
     */
    private final Map<String, Long> taskFailureLogTimes = new ConcurrentHashMap<>();

    private void showHologramTo(@NotNull final Hologram hologram, @NotNull final Player player) {
        boolean isVisible = hologram.isViewer(player);
        boolean shouldSee = shouldSeeHologram(hologram, player);

        if (isVisible || !shouldSee) {
            return;
        }

        hologram.spawnTo(player);

        if (ServerSoftware.isFolia() && FancyHologramsPlugin.get().getFHConfiguration().isFoliaVisibilityFixEnabled()) {
            FancyHologramsPlugin.get().getHologramThread().schedule(() -> {
                hologram.despawnFrom(player);
                hologram.spawnTo(player);
            }, 100, TimeUnit.MILLISECONDS);
        }
    }

    private void hideHologramFrom(@NotNull final Hologram hologram, @NotNull final Player player) {
        boolean isVisible = hologram.isViewer(player);
        boolean shouldSee = shouldSeeHologram(hologram, player);

        if (!isVisible || shouldSee) {
            return;
        }

        hologram.despawnFrom(player);
    }

    public void updateHologramData(@NotNull final Hologram hologram, @NotNull final Player player) {
        FoliaSchedulerHelper.playerScheduler(player, () -> {
            boolean isVisible = hologram.isViewer(player);
            boolean shouldSee = shouldSeeHologram(hologram, player);

            if (!isVisible || !shouldSee) {
                return;
            }

            hologram.updateFor(player);
            hologram.getData().getTraitTrait().onUpdate(player);
        });
    }

    private boolean shouldSeeHologram(@NotNull final Hologram hologram, @NotNull final Player player) {
        if (!meetsVisibilityConditions(hologram, player)) {
            return false;
        }

        return isWithinVisibilityDistance(hologram, player);
    }

    @Override
    public void refreshHologram(@NotNull final Hologram hologram, @NotNull final Player player) {
        FoliaSchedulerHelper.playerScheduler(player, () -> {
            hideHologramFrom(hologram, player);
            showHologramTo(hologram, player);
        });
    }

    private boolean meetsVisibilityConditions(@NotNull final Hologram hologram, @NotNull final Player player) {
        return hologram.getData().getVisibility().canSee(player, hologram);
    }

    private boolean isWithinVisibilityDistance(@NotNull final Hologram hologram, @NotNull final Player player) {
        if (!hologram.getData().getWorldName().equals(player.getWorld().getName())) {
            return false;
        }

        final Location location = hologram.getData().getLocation();
        if (location.getWorld() == null) {
            return false;
        }

        int visibilityDistance = hologram.getData().getVisibilityDistance();
        double distanceSquared = location.distanceSquared(player.getLocation());

        return distanceSquared <= visibilityDistance * visibilityDistance;
    }

    public void initRefreshTask() {
        // A periodic task is cancelled for good once it throws, so every iteration is guarded.
        FancyHologramsPlugin.get().getHologramThread().scheduleWithFixedDelay(() -> {
            final List<Player> players = List.copyOf(Bukkit.getOnlinePlayers());
            for (Hologram hologram : FancyHologramsPlugin.get().getRegistry().getAll()) {
                for (Player player : players) {
                    try {
                        refreshHologram(hologram, player);
                    } catch (Throwable throwable) {
                        logTaskFailure("visibility:" + hologram.getData().getName(), "Failed to update visibility of hologram " + hologram.getData().getName() + " for " + player.getName(), throwable);
                    }
                }
            }
        }, 0, 1, TimeUnit.SECONDS);
    }

    public void initUpdateTask() {
        final var updateTimes = CacheBuilder.newBuilder()
                .expireAfterAccess(Duration.ofMinutes(5))
                .<String, Long>build();

        // regular update scheduler
        FancyHologramsPlugin.get().getHologramThread().scheduleWithFixedDelay(() -> {
            final var time = System.currentTimeMillis();

            for (final var hologram : FancyHologramsPlugin.get().getRegistry().getAll()) {
                HologramData data = hologram.getData();

                if (!data.consumeChanges()) {
                    continue;
                }

                try {
                    for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                        FoliaSchedulerHelper.playerScheduler(onlinePlayer, () -> {
                            try {
                                if (!shouldSeeHologram(hologram, onlinePlayer)) {
                                    return;
                                }

                                hologram.updateFor(onlinePlayer);
                            } catch (Throwable throwable) {
                                data.retryUpdate();
                                logTaskFailure("update:" + hologram.getData().getName(), "Failed to update hologram " + hologram.getData().getName() + " for " + onlinePlayer.getName(), throwable);
                            }
                        });
                    }
                } catch (Throwable throwable) {
                    data.retryUpdate();
                    logTaskFailure("update:" + data.getName(), "Failed to schedule update of hologram " + data.getName(), throwable);
                    continue;
                }

                if (data instanceof TextHologramData) {
                    updateTimes.put(hologram.getData().getName(), time);
                }
            }
        }, 50, 1000, TimeUnit.MILLISECONDS);

        final int hologramUpdateIntervalMs = FancyHologramsPlugin.get().getFHConfiguration().getHologramUpdateInterval();

        // scheduler for updateTextInterval
        FancyHologramsPlugin.get().getHologramThread().scheduleWithFixedDelay(() -> {
            final var time = System.currentTimeMillis();

            for (final var hologram : FancyHologramsPlugin.get().getRegistry().getAll()) {
                if (hologram.getData() instanceof TextHologramData textData) {
                    final var interval = textData.getTextUpdateInterval();
                    if (interval < 1) {
                        continue; // doesn't update
                    }

                    final var lastUpdate = updateTimes.asMap().get(textData.getName());
                    if (lastUpdate != null && time < (lastUpdate + interval)) {
                        continue;
                    }

                    if (lastUpdate == null || time > (lastUpdate + interval)) {
                        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                            FoliaSchedulerHelper.playerScheduler(onlinePlayer, () -> {
                                try {
                                    if (!shouldSeeHologram(hologram, onlinePlayer)) {
                                        return;
                                    }

                                    hologram.updateFor(onlinePlayer);
                                } catch (Throwable throwable) {
                                    logTaskFailure("text:" + hologram.getData().getName(), "Failed to refresh text of hologram " + hologram.getData().getName() + " for " + onlinePlayer.getName(), throwable);
                                }
                            });
                        }

                        updateTimes.put(textData.getName(), time);
                    }
                }
            }
        }, 50, hologramUpdateIntervalMs, TimeUnit.MILLISECONDS);
    }

    private void logTaskFailure(@NotNull final String key, @NotNull final String message, @NotNull final Throwable throwable) {
        final long now = System.currentTimeMillis();
        final Long lastLogged = this.taskFailureLogTimes.get(key);
        if (lastLogged != null && now - lastLogged < TASK_FAILURE_LOG_COOLDOWN_MS) {
            return;
        }

        this.taskFailureLogTimes.put(key, now);
        FancyHologramsPlugin.get().getFancyLogger().error(message, ThrowableProperty.of(throwable));
    }

    /**
     * Syncs a hologram with its linked NPC, if any.
     *
     * @param hologram The hologram to sync.
     */
    public void syncHologramWithNpc(@NotNull final Hologram hologram) {
        String linkedNpcName = hologram.getData().getLinkedNpcName();
        if (linkedNpcName == null) {
            return;
        }

        Npc npc = FancyNpcsPlugin.get().getNpcManager().getNpc(linkedNpcName);
        if (npc == null) {
            return;
        }

        npc.getData().setDisplayName("<empty>");
        npc.getData().setShowInTab(false);
        npc.updateForAll();

        float npcScale = npc.getData().getScale();

        if (hologram.getData() instanceof DisplayHologramData displayData) {
            displayData.setScale(new Vector3f(npcScale));
        }

        Location location = npc.getData().getLocation().clone().add(0, (npc.getEyeHeight() * npcScale) + (0.5 * npcScale), 0);
        location.setYaw(hologram.getData().getLocation().getYaw());
        location.setPitch(hologram.getData().getLocation().getPitch());

        for (Map.Entry<NpcAttribute, String> entry : npc.getData().getAttributes().entrySet()) {
            NpcAttribute attribute = entry.getKey();
            String value = entry.getValue();

            if (npc.getData().getType() == EntityType.PLAYER) {
                final var poseAttr = FancyNpcsPlugin.get().getAttributeManager().getAttributeByName(npc.getData().getType(), "pose");
                if (poseAttr != null) {
                    final var pose = npc.getData().getAttributes().get(poseAttr);
                    if (pose != null) {
                        switch (pose.toLowerCase(Locale.ROOT)) {
                            case "sitting" -> location.subtract(0, 0.7 * npcScale, 0);
                            case "sleeping" -> location.subtract(0, 0.4 * npcScale, 0);
                            case "crouching" -> location.subtract(0, 0.1 * npcScale, 0);
                        }
                    }
                }
            }
        }

        hologram.getData().setLocation(location);
    }
}
