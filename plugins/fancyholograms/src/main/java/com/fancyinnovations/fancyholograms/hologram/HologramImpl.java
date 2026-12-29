package com.fancyinnovations.fancyholograms.hologram;

import com.fancyinnovations.fancyholograms.animation.AnimationFrame;
import com.fancyinnovations.fancyholograms.animation.AnimationPose;
import com.fancyinnovations.fancyholograms.animation.DisplayTransformation;
import com.fancyinnovations.fancyholograms.animation.HologramAnimator;
import com.fancyinnovations.fancyholograms.api.FancyHolograms;
import com.fancyinnovations.fancyholograms.api.data.*;
import com.fancyinnovations.fancyholograms.api.data.property.CustomComponentProviderTrait;
import com.fancyinnovations.fancyholograms.api.data.property.HologramRotation;
import com.fancyinnovations.fancyholograms.api.events.HologramDespawnEvent;
import com.fancyinnovations.fancyholograms.api.events.HologramSpawnEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.storage.json.JsonAdapter;
import com.fancyinnovations.fancyholograms.util.FoliaSchedulerHelper;
import com.fancyinnovations.fancyholograms.util.PluginUtils;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.viaversion.viaversion.api.Via;
import de.oliver.fancylib.colors.GlowingColor;
import de.oliver.fancysitula.api.entities.*;
import de.oliver.fancysitula.api.packets.FS_ClientboundSetEntityDataPacket;
import de.oliver.fancysitula.api.packets.FS_ClientboundSetEntityDataPacket.EntityData;
import de.oliver.fancysitula.api.utils.entityData.FS_DisplayData;
import de.oliver.fancysitula.api.utils.entityData.FS_TextDisplayData;
import de.oliver.fancysitula.factories.FancySitula;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class HologramImpl extends Hologram {

    private final Object displayLock = new Object();
    private final Cache<UUID, Component> lastSentText = CacheBuilder.newBuilder()
            .expireAfterAccess(1, TimeUnit.MINUTES)
            .maximumSize(512)
            .build();
    private volatile FS_Display fsDisplay;
    private volatile HologramAnimator animator;

    public HologramImpl(@NotNull final HologramData data) {
        super(data);

        createFsDisplay();
    }

    private void createFsDisplay() {
        final Location location = data.getLocation();
        if (!location.isWorldLoaded()) {
            return;
        }

        switch (data.getType()) {
            case TEXT -> this.fsDisplay = new FS_TextDisplay();
            case ITEM -> this.fsDisplay = new FS_ItemDisplay();
            case BLOCK -> this.fsDisplay = new FS_BlockDisplay();
        }
    }

    @Override
    public void spawnTo(@NotNull final Player player) {
        if (!new HologramSpawnEvent(this, player).callEvent()) {
            return;
        }

        if (!data.getLocation().isWorldLoaded()) {
            return;
        }

        if (!data.getWorldName().equals(player.getWorld().getName())) {
            removeViewer(player.getUniqueId());
            return;
        }

        if (FancyHologramsPlugin.get().getFHConfiguration().isHologramsForOldClientsEnabled()) {
            final int protocolVersion = PluginUtils.isViaVersionEnabled()
                    ? Via.getAPI().getPlayerVersion(player.getUniqueId())
                    : MINIMUM_PROTOCOL_VERSION;
            if (protocolVersion < MINIMUM_PROTOCOL_VERSION) {
                FancyHolograms.get().getFancyLogger().debug("Player " + player.getName() + " is using an outdated protocol version (" + protocolVersion + "). Hologram will not be shown.");
                return;
            }
        }

        final Component text = getTextFor(player);

        synchronized (displayLock) {
            if (fsDisplay == null) {
                createFsDisplay();
                if (fsDisplay == null) {
                    return; // could not be created, nothing to show
                }
            }

            syncWithData(text, true);

            FS_RealPlayer fsPlayer = new FS_RealPlayer(player);
            FancySitula.ENTITY_FACTORY.spawnEntityFor(fsPlayer, fsDisplay);

            this.viewers.add(player.getUniqueId());
            sendUpdate(fsPlayer);

            if (text != null && hasTextAnimations()) {
                lastSentText.put(player.getUniqueId(), text);
            }

            if (animator != null) {
                animator.onSpawn(player);
            }
        }
    }

    @Override
    public void despawnFrom(@NotNull final Player player) {
        if (fsDisplay == null) {
            return; // doesn't exist, nothing to hide
        }

        if (!new HologramDespawnEvent(this, player).callEvent()) {
            return;
        }

        synchronized (displayLock) {
            FS_RealPlayer fsPlayer = new FS_RealPlayer(player);
            FancySitula.ENTITY_FACTORY.despawnEntityFor(fsPlayer, fsDisplay);

            removeViewer(player.getUniqueId());
        }
    }

    @Override
    public void updateFor(@NotNull final Player player) {
        if (fsDisplay == null) {
            return; // doesn't exist, nothing to refresh
        }

        if (!data.getWorldName().equals(player.getWorld().getName())) {
            removeViewer(player.getUniqueId());
            return;
        }

        if (!isViewer(player)) {
            return;
        }

        final Component text = getTextFor(player);

        synchronized (displayLock) {
            if (fsDisplay == null || !isViewer(player)) {
                return; // doesn't exist or is no longer visible, nothing to refresh
            }

            syncWithData(text, false);
            sendUpdate(new FS_RealPlayer(player));

            if (text != null && hasTextAnimations()) {
                lastSentText.put(player.getUniqueId(), text);
            } else {
                lastSentText.invalidate(player.getUniqueId());
            }
        }
    }

    @Override
    public void removeViewer(@NotNull UUID viewer) {
        super.removeViewer(viewer);
        lastSentText.invalidate(viewer);
    }

    public boolean hasTextAnimations() {
        if (!(data instanceof TextHologramData textData)) {
            return false;
        }

        return hasAnimations(textData) && data.getTraitTrait().getTrait(CustomComponentProviderTrait.class) == null;
    }

    public void updateAnimatedTextFor(@NotNull Player player) {
        if (!isViewer(player) || !hasTextAnimations()) {
            return;
        }

        Component text = getShownText(player);

        synchronized (displayLock) {
            if (fsDisplay == null || !isViewer(player) || !hasTextAnimations()) {
                return;
            }

            if (text.equals(lastSentText.getIfPresent(player.getUniqueId()))) {
                return;
            }

            FancySitula.PACKET_FACTORY.createSetEntityDataPacket(
                    fsDisplay.getId(),
                    List.of(new FS_ClientboundSetEntityDataPacket.EntityData(FS_TextDisplayData.TEXT, text))
            ).send(new FS_RealPlayer(player));

            lastSentText.put(player.getUniqueId(), text);
        }
    }

    /**
     * Updates the hologram for all current viewers.
     */
    public void updateForViewers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isViewer(player)) {
                FoliaSchedulerHelper.playerScheduler(player, () -> updateFor(player));
            }
        }
    }

    /**
     * Sets the animator that controls the transformation shown to the viewers, or null to show the configured one.
     */
    public void setAnimator(@Nullable final HologramAnimator animator) {
        synchronized (displayLock) {
            this.animator = animator;
        }
    }

    /**
     * Lets the client interpolate from the currently shown transformation to the given one.
     *
     * @param animator the animator that sends the frame, which is ignored if the animator is no longer in use
     * @param previous the transformation the client already knows, unchanged parts will not be sent again
     */
    public void sendAnimationFrame(
            @NotNull final Player player,
            @NotNull final HologramAnimator animator,
            @NotNull final DisplayTransformation target,
            final int durationTicks,
            @Nullable final DisplayTransformation previous
    ) {
        final List<EntityData> entityData = new ArrayList<>(5);
        entityData.add(new EntityData(FS_DisplayData.TRANSFORMATION_INTERPOLATION_START_DELTA_TICKS, 0));
        entityData.add(new EntityData(FS_DisplayData.TRANSFORMATION_INTERPOLATION_DURATION, durationTicks));
        if (previous == null || !target.translation().equals(previous.translation())) {
            entityData.add(new EntityData(FS_DisplayData.TRANSLATION, target.translation()));
        }
        if (previous == null || !target.leftRotation().equals(previous.leftRotation())) {
            entityData.add(new EntityData(FS_DisplayData.LEFT_ROTATION, target.leftRotation()));
        }
        if (previous == null || !target.scale().equals(previous.scale())) {
            entityData.add(new EntityData(FS_DisplayData.SCALE, target.scale()));
        }

        synchronized (displayLock) {
            if (fsDisplay == null || this.animator != animator || !isViewer(player)) {
                return;
            }

            FancySitula.PACKET_FACTORY.createSetEntityDataPacket(fsDisplay.getId(), entityData).send(new FS_RealPlayer(player));
        }
    }

    /**
     * @return the configured transformation with the given pose applied to it
     */
    public DisplayTransformation getAnimatedTransformation(@NotNull final AnimationPose pose) {
        final DisplayHologramData displayData = (DisplayHologramData) data;
        return getTransformation(displayData).apply(pose, getUpDirection(displayData), getModelCenter());
    }

    private DisplayTransformation getTransformation(@NotNull final DisplayHologramData displayData) {
        final Quaternionf leftRotation;
        if (isRotationAppliedToDisplay()) {
            final Location location = displayData.getLocation();
            leftRotation = new HologramRotation(location.getYaw() + 180, location.getPitch(), 0).getQuaternion();
        } else {
            leftRotation = new Quaternionf();
        }

        return new DisplayTransformation(
                new Vector3f(displayData.getTranslation()),
                leftRotation,
                new Vector3f(displayData.getScale())
        );
    }

    private boolean isRotationAppliedToDisplay() {
        return FancyHologramsPlugin.get().getFHConfiguration().isHologramRotationImprovementEnabled();
    }

    /**
     * Translations are relative to the orientation of the display entity. The client uses the pitch of the entity for
     * the fixed and vertical billboards, which has to be reverted to move the hologram straight upwards.
     * The other billboards use the pitch of the camera, so upwards is always the upwards direction of the viewer.
     */
    private Vector3f getUpDirection(@NotNull final DisplayHologramData displayData) {
        final Vector3f up = new Vector3f(0, 1, 0);
        return switch (displayData.getBillboard()) {
            case FIXED, VERTICAL -> up.rotateX((float) Math.toRadians(-displayData.getLocation().getPitch()));
            case HORIZONTAL, CENTER -> up;
        };
    }

    /**
     * Text is rendered above its origin (0.25 blocks per line), blocks start at their corner and items are centered.
     */
    private Vector3f getModelCenter() {
        return switch (data) {
            case TextHologramData textData -> new Vector3f(0, textData.getText().size() * 0.125f, 0);
            case BlockHologramData _ -> new Vector3f(0.5f);
            default -> new Vector3f();
        };
    }

    private Component getTextFor(@NotNull final Player player) {
        if (!(data instanceof TextHologramData)) {
            return null;
        }

        CustomComponentProviderTrait customComponentProvider = data.getTraitTrait().getTrait(CustomComponentProviderTrait.class);
        if (customComponentProvider != null) {
            return customComponentProvider.getComponentForPlayer(player);
        }

        return getShownText(player);
    }

    private void sendUpdate(FS_RealPlayer fsPlayer) {
        FancySitula.PACKET_FACTORY.createTeleportEntityPacket(
                        fsDisplay.getId(),
                        data.getLocation().x(),
                        data.getLocation().y(),
                        data.getLocation().z(),
                        data.getLocation().getYaw(),
                        data.getLocation().getPitch(),
                        true)
                .send(fsPlayer);
        FancySitula.ENTITY_FACTORY.setEntityDataFor(fsPlayer, fsDisplay);
    }

    @Override
    public Object toJson() {
        return switch (data.getType()) {
            case TEXT -> JsonAdapter.toUnion((TextHologramData) data);
            case ITEM -> JsonAdapter.toUnion((ItemHologramData) data);
            case BLOCK -> JsonAdapter.toUnion((BlockHologramData) data);
        };
    }

    private void syncWithData(Component text, boolean spawning) {
        if (fsDisplay == null) {
            return;
        }

        // location data
        final Location location = data.getLocation();
        if (isRotationAppliedToDisplay()) {
            fsDisplay.setLocation(location.clone().setRotation(0, 0));
        } else {
            fsDisplay.setLocation(location);
        }


        if (fsDisplay instanceof FS_TextDisplay textDisplay && data instanceof TextHologramData textData) {
            textDisplay.setText(text);

            // line width
            textDisplay.setLineWidth(textData.getLineWidth());

            // opacity
            textDisplay.setTextOpacity(textData.getTextOpacity());

            // background
            final Color background = textData.getBackground();
            if (background == null) {
                textDisplay.setBackground(1073741824); // default background
            } else if (background == Hologram.TRANSPARENT) {
                textDisplay.setBackground(0);
            } else {
                textDisplay.setBackground(background.asARGB());
            }

            textDisplay.setStyleFlags((byte) 0);
            textDisplay.setShadow(textData.hasTextShadow());
            textDisplay.setSeeThrough(textData.isSeeThrough());

            switch (textData.getTextAlignment()) {
                case LEFT -> textDisplay.setAlignLeft(true);
                case RIGHT -> textDisplay.setAlignRight(true);
                case CENTER -> {
                    textDisplay.setAlignLeft(false);
                    textDisplay.setAlignRight(false);
                }
            }
        } else if (fsDisplay instanceof FS_ItemDisplay itemDisplay && data instanceof ItemHologramData itemData) {
            // item
            itemDisplay.setItem(itemData.getItemStack());
        } else if (fsDisplay instanceof FS_BlockDisplay blockDisplay && data instanceof BlockHologramData blockData) {
            // block

//            BlockType blockType = RegistryAccess.registryAccess().getRegistry(RegistryKey.BLOCK).get(blockData.getBlock().getKey());
            if (blockData.getBlockData() != null) {
                blockDisplay.setBlock(blockData.getBlockData().createBlockState());
            }
        }

        if (data instanceof DisplayHologramData displayData) {
            // entity transformation and interpolation
            DisplayTransformation transformation = getTransformation(displayData);
            int interpolationDuration = displayData.getInterpolationDuration();
            if (animator != null) {
                // continue the animation instead of resetting the hologram to its configured transformation
                AnimationFrame frame = spawning ? animator.getPlayback().getCurrentFrame() : animator.getPlayback().getNextFrame();
                transformation = getAnimatedTransformation(frame.pose());
                if (!animator.getPlayback().isPaused()) {
                    interpolationDuration = frame.durationTicks();
                }
            }
            fsDisplay.setTranslation(transformation.translation());
            fsDisplay.setLeftRotation(transformation.leftRotation());
            fsDisplay.setRightRotation(new Quaternionf());
            fsDisplay.setScale(transformation.scale());
            fsDisplay.setTransformationInterpolationDuration(interpolationDuration);
            fsDisplay.setTransformationInterpolationStartDeltaTicks(0);

            // billboard data
            fsDisplay.setBillboard(FS_Display.Billboard.valueOf(displayData.getBillboard().name()));

            // brightness
            if (displayData.getBrightness() != null) {
                fsDisplay.setBrightnessOverride(displayData.getBrightness().getBlockLight() << 4 | displayData.getBrightness().getSkyLight() << 20);
            }

            // entity shadow
            fsDisplay.setShadowRadius(displayData.getShadowRadius());
            fsDisplay.setShadowStrength(displayData.getShadowStrength());

            // glowing
            if (displayData.getGlowingColor() != null && displayData.getGlowingColor() != GlowingColor.DISABLED && displayData.getGlowingColor().getColor() != null) {
                byte currentFlags = 0;
                try {
                    currentFlags = fsDisplay.getSharedFlags();
                } catch (NullPointerException _) {

                }
                fsDisplay.setSharedFlags((byte) (currentFlags | 0x40));

                fsDisplay.setGlowColorOverride(displayData.getGlowingColor().getColor().value());
            } else {
                try {
                    byte currentFlags = fsDisplay.getSharedFlags();
                    fsDisplay.setSharedFlags((byte) (currentFlags & ~0x40));
                } catch (NullPointerException _) {

                }

                fsDisplay.setGlowColorOverride(-1);
            }

            fsDisplay.setViewRange(displayData.getVisibilityDistance());
        }
    }

}
