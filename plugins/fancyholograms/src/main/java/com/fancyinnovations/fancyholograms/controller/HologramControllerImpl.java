package com.fancyinnovations.fancyholograms.controller;

import com.fancyinnovations.fancyholograms.api.HologramController;
import com.fancyinnovations.fancyholograms.api.data.DisplayHologramData;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.hologram.HologramImpl;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.util.FoliaSchedulerHelper;
import com.google.common.cache.Cache;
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
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public class HologramControllerImpl implements HologramController {

    protected void runForPlayer(Player player, Runnable task) {
        FoliaSchedulerHelper.playerScheduler(player, task);
    }

    protected boolean isFoliaVisibilityFixEnabled() {
        return ServerSoftware.isFolia() && FancyHologramsPlugin.get().getFHConfiguration().isFoliaVisibilityFixEnabled();
    }

    private void showHologramTo(@NotNull final Hologram hologram, @NotNull final Player player) {
        boolean isVisible = hologram.isViewer(player);
        boolean shouldSee = shouldSeeHologram(hologram, player);

        if (isVisible || !shouldSee) {
            return;
        }

        hologram.spawnTo(player);

        if (isFoliaVisibilityFixEnabled()) {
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
        runForPlayer(player, () -> {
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
        runForPlayer(player, () -> refreshHologramNow(hologram, player));
    }

    @ApiStatus.Internal
    public void refreshHologramNow(@NotNull final Hologram hologram, @NotNull final Player player) {
        hideHologramFrom(hologram, player);
        showHologramTo(hologram, player);
    }

    private boolean meetsVisibilityConditions(@NotNull final Hologram hologram, @NotNull final Player player) {
        return hologram.getData().getVisibility().canSee(player, hologram);
    }

    private boolean isWithinVisibilityDistance(@NotNull final Hologram hologram, @NotNull final Player player) {
        if (!player.getWorld().getName().equals(hologram.getData().getWorldName())) {
            return false;
        }

        final Location location = hologram.getData().getLocation();
        if (!location.isWorldLoaded() || location.getWorld() == null) {
            return false;
        }

        double visibilityDistance = hologram.getData().getVisibilityDistance();
        double distanceSquared = location.distanceSquared(player.getLocation());

        return distanceSquared <= visibilityDistance * visibilityDistance;
    }

    public void initRefreshTask() {
        FancyHologramsPlugin.get().getHologramThread().scheduleWithFixedDelay(() -> {
            for (Hologram hologram : FancyHologramsPlugin.get().getRegistry().getAll()) {
                refreshHologram(hologram, Bukkit.getOnlinePlayers());
            }
        }, 0, 1, TimeUnit.SECONDS);
    }

    public void initUpdateTask() {
        final Cache<String, Long> updateTimes = CacheBuilder.newBuilder()
                .expireAfterAccess(Duration.ofMinutes(5))
                .build();

        // regular update scheduler
        FancyHologramsPlugin.get().getHologramThread().scheduleWithFixedDelay(() -> {
            final long time = System.currentTimeMillis();

            for (final Hologram hologram : FancyHologramsPlugin.get().getRegistry().getAll()) {
                HologramData data = hologram.getData();

                if (!data.consumeChanges()) {
                    continue;
                }

                updateForOnlinePlayers(hologram);
                if (data instanceof TextHologramData) {
                    updateTimes.put(data.getName(), time);
                }
            }
        }, 50, 1000, TimeUnit.MILLISECONDS);

        final int hologramUpdateIntervalMs = FancyHologramsPlugin.get().getFHConfiguration().getHologramUpdateInterval();

        // scheduler for updateTextInterval
        FancyHologramsPlugin.get().getHologramThread().scheduleWithFixedDelay(() -> {
            final long time = System.currentTimeMillis();

            for (final Hologram hologram : FancyHologramsPlugin.get().getRegistry().getAll()) {
                try {
                    if (!(hologram.getData() instanceof TextHologramData textData)) {
                        continue;
                    }

                    final int interval = textData.getTextUpdateInterval();
                    if (interval < 1) {
                        continue;
                    }

                    final Long lastUpdate = updateTimes.getIfPresent(textData.getName());
                    if (lastUpdate != null && time <= lastUpdate + interval) {
                        continue;
                    }

                    if (hologram instanceof HologramImpl impl && impl.hasTextAnimations()) {
                        continue;
                    }

                    updateForOnlinePlayers(hologram);
                    updateTimes.put(textData.getName(), time);
                } catch (RuntimeException | LinkageError e) {
                    FancyHologramsPlugin.get().getFancyLogger().error("Failed to update text for hologram " + hologram.getData().getName(), ThrowableProperty.of(e));
                }
            }
        }, 50, hologramUpdateIntervalMs, TimeUnit.MILLISECONDS);

        int textAnimationIntervalMs = FancyHologramsPlugin.get().getFHConfiguration().getTextAnimationInterval();

        // scheduler for text animations
        FancyHologramsPlugin.get().getHologramThread().scheduleWithFixedDelay(() -> {
            for (Hologram hologram : FancyHologramsPlugin.get().getRegistry().getAll()) {
                try {
                    if (!(hologram instanceof HologramImpl impl) || !impl.hasTextAnimations()) {
                        continue;
                    }

                    for (UUID viewer : hologram.getViewers()) {
                        Player player = Bukkit.getPlayer(viewer);
                        if (player == null) {
                            continue;
                        }

                        runForPlayer(player, () -> {
                            try {
                                if (player.isOnline() && shouldSeeHologram(hologram, player)) {
                                    impl.updateAnimatedTextFor(player);
                                }
                            } catch (RuntimeException | LinkageError e) {
                                FancyHologramsPlugin.get().getFancyLogger().error("Failed to animate hologram " + hologram.getData().getName() + " for " + player.getName(), ThrowableProperty.of(e));
                            }
                        });
                    }
                } catch (RuntimeException | LinkageError e) {
                    FancyHologramsPlugin.get().getFancyLogger().error("Failed to animate hologram " + hologram.getData().getName(), ThrowableProperty.of(e));
                }
            }
        }, 50, textAnimationIntervalMs, TimeUnit.MILLISECONDS);
    }

    private void updateForOnlinePlayers(@NotNull final Hologram hologram) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            runForPlayer(player, () -> {
                if (shouldSeeHologram(hologram, player)) {
                    hologram.updateFor(player);
                }
            });
        }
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
                final NpcAttribute poseAttr = FancyNpcsPlugin.get().getAttributeManager()
                        .getAttributeByName(npc.getData().getType(), "pose");
                if (poseAttr != null) {
                    final String pose = npc.getData().getAttributes().get(poseAttr);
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
