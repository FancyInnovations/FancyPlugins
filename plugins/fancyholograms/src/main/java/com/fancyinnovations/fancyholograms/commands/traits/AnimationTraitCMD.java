package com.fancyinnovations.fancyholograms.commands.traits;

import com.fancyinnovations.fancyholograms.animation.*;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.commands.conditions.HasHologramTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.AnimationTrait;
import de.oliver.fancylib.duration.FancyDuration;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.annotation.Suggest;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

import java.util.Locale;
import java.util.stream.Collectors;

public final class AnimationTraitCMD extends FancyContext {

    public static final AnimationTraitCMD INSTANCE = new AnimationTraitCMD();

    private AnimationTraitCMD() {
    }

    @Command("hologramtrait animation <hologram> info")
    @Description("Displays information about the animation trait for the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.animation.info")
    @HasHologramTrait(AnimationTrait.class)
    public void info(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram
    ) {
        final AnimationTrait trait = getTrait(hologram);

        translator.translate("commands.hologramtrait.animation.info.header")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .send(actor.sender());

        translator.translate("commands.hologramtrait.animation.info.preset")
                .replace("preset", trait.getPreset().getName())
                .send(actor.sender());

        translator.translate("commands.hologramtrait.animation.info.status_" + (trait.isPaused() ? "paused" : "playing"))
                .send(actor.sender());

        for (AnimationSetting setting : trait.getPreset().getSupportedSettings()) {
            translator.translate("commands.hologramtrait.animation.info.setting")
                    .replace("setting", setting.getName())
                    .replace("value", formatValue(setting, trait.getSettings()))
                    .send(actor.sender());
        }
    }

    @Command("hologramtrait animation <hologram> preset <preset>")
    @Description("Sets the animation preset of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.animation.preset")
    @HasHologramTrait(AnimationTrait.class)
    public void preset(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull AnimationPreset preset
    ) {
        getTrait(hologram).setPreset(preset);

        translator.translate("commands.hologramtrait.animation.preset.updated")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("preset", preset.getName())
                .send(actor.sender());
    }

    @Command("hologramtrait animation <hologram> duration <duration>")
    @Description("Sets the duration of one animation cycle for the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.animation.duration")
    @HasHologramTrait(AnimationTrait.class)
    public void duration(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull @Suggest({"500ms", "1s", "2s", "3s", "4s", "5s", "10s", "30s", "1m"}) FancyDuration duration
    ) {
        final AnimationTrait trait = getTrait(hologram);
        if (!checkSupported(actor, trait, AnimationSetting.DURATION)) {
            return;
        }

        if (!AnimationSettings.isValidDuration(duration.millis())) {
            sendInvalidDuration(actor, duration.millis(), AnimationSettings.MIN_DURATION);
            return;
        }

        update(actor, hologram, trait, AnimationSetting.DURATION, trait.getSettings().withDuration(duration.millis()));
    }

    @Command("hologramtrait animation <hologram> axis <axis>")
    @Description("Sets the axis the hologram rotates around")
    @CommandPermission("fancyholograms.commands.hologramtrait.animation.axis")
    @HasHologramTrait(AnimationTrait.class)
    public void axis(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull AnimationAxis axis
    ) {
        final AnimationTrait trait = getTrait(hologram);
        if (!checkSupported(actor, trait, AnimationSetting.AXIS)) {
            return;
        }

        update(actor, hologram, trait, AnimationSetting.AXIS, trait.getSettings().withAxis(axis));
    }

    @Command("hologramtrait animation <hologram> direction <direction>")
    @Description("Sets the direction the hologram rotates in")
    @CommandPermission("fancyholograms.commands.hologramtrait.animation.direction")
    @HasHologramTrait(AnimationTrait.class)
    public void direction(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull AnimationDirection direction
    ) {
        final AnimationTrait trait = getTrait(hologram);
        if (!checkSupported(actor, trait, AnimationSetting.DIRECTION)) {
            return;
        }

        update(actor, hologram, trait, AnimationSetting.DIRECTION, trait.getSettings().withDirection(direction));
    }

    @Command("hologramtrait animation <hologram> height <height>")
    @Description("Sets how many blocks the hologram moves upwards")
    @CommandPermission("fancyholograms.commands.hologramtrait.animation.height")
    @HasHologramTrait(AnimationTrait.class)
    public void height(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @Suggest({"0.1", "0.25", "0.5", "1", "2"}) double height
    ) {
        final AnimationTrait trait = getTrait(hologram);
        if (!checkSupported(actor, trait, AnimationSetting.HEIGHT)) {
            return;
        }

        if (!AnimationSettings.isValidHeight(height)) {
            sendInvalidNumber(actor, height, AnimationSettings.MIN_HEIGHT, AnimationSettings.MAX_HEIGHT);
            return;
        }

        update(actor, hologram, trait, AnimationSetting.HEIGHT, trait.getSettings().withHeight(height));
    }

    @Command("hologramtrait animation <hologram> min_scale <scale>")
    @Description("Sets the smallest scale multiplier of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.animation.min_scale")
    @HasHologramTrait(AnimationTrait.class)
    public void minScale(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @Suggest({"0.5", "0.75", "0.9", "1"}) double scale
    ) {
        final AnimationTrait trait = getTrait(hologram);
        if (!checkSupported(actor, trait, AnimationSetting.MIN_SCALE)) {
            return;
        }

        if (!AnimationSettings.isValidScale(scale)) {
            sendInvalidNumber(actor, scale, AnimationSettings.MIN_SCALE, AnimationSettings.MAX_SCALE);
            return;
        }

        if (scale > trait.getSettings().maxScale()) {
            translator.translate("commands.hologramtrait.animation.min_scale.too_large")
                    .withPrefix()
                    .replace("max_scale", String.valueOf(trait.getSettings().maxScale()))
                    .send(actor.sender());
            return;
        }

        update(actor, hologram, trait, AnimationSetting.MIN_SCALE, trait.getSettings().withMinScale(scale));
    }

    @Command("hologramtrait animation <hologram> max_scale <scale>")
    @Description("Sets the largest scale multiplier of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.animation.max_scale")
    @HasHologramTrait(AnimationTrait.class)
    public void maxScale(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @Suggest({"1.1", "1.15", "1.25", "1.5", "2"}) double scale
    ) {
        final AnimationTrait trait = getTrait(hologram);
        if (!checkSupported(actor, trait, AnimationSetting.MAX_SCALE)) {
            return;
        }

        if (!AnimationSettings.isValidScale(scale)) {
            sendInvalidNumber(actor, scale, AnimationSettings.MIN_SCALE, AnimationSettings.MAX_SCALE);
            return;
        }

        if (scale < trait.getSettings().minScale()) {
            translator.translate("commands.hologramtrait.animation.max_scale.too_small")
                    .withPrefix()
                    .replace("min_scale", String.valueOf(trait.getSettings().minScale()))
                    .send(actor.sender());
            return;
        }

        update(actor, hologram, trait, AnimationSetting.MAX_SCALE, trait.getSettings().withMaxScale(scale));
    }

    @Command("hologramtrait animation <hologram> delay <duration>")
    @Description("Sets the delay between two jumps of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.animation.delay")
    @HasHologramTrait(AnimationTrait.class)
    public void delay(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull @Suggest({"off", "250ms", "500ms", "1s", "2s", "5s", "10s"}) FancyDuration duration
    ) {
        final AnimationTrait trait = getTrait(hologram);
        if (!checkSupported(actor, trait, AnimationSetting.DELAY)) {
            return;
        }

        final long delay = duration.isNever() ? 0 : duration.millis();
        if (!AnimationSettings.isValidDelay(delay)) {
            sendInvalidDuration(actor, delay, 0);
            return;
        }

        update(actor, hologram, trait, AnimationSetting.DELAY, trait.getSettings().withDelay(delay));
    }

    @Command("hologramtrait animation <hologram> pause")
    @Description("Pauses the animation of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.animation.pause")
    @HasHologramTrait(AnimationTrait.class)
    public void pause(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram
    ) {
        final AnimationTrait trait = getTrait(hologram);
        if (trait.isPaused()) {
            translator.translate("commands.hologramtrait.animation.pause.already_paused")
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .send(actor.sender());
            return;
        }

        trait.setPaused(true);

        translator.translate("commands.hologramtrait.animation.pause.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .send(actor.sender());
    }

    @Command("hologramtrait animation <hologram> resume")
    @Description("Resumes the animation of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.animation.resume")
    @HasHologramTrait(AnimationTrait.class)
    public void resume(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram
    ) {
        final AnimationTrait trait = getTrait(hologram);
        if (!trait.isPaused()) {
            translator.translate("commands.hologramtrait.animation.resume.not_paused")
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .send(actor.sender());
            return;
        }

        trait.setPaused(false);

        translator.translate("commands.hologramtrait.animation.resume.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .send(actor.sender());
    }

    private AnimationTrait getTrait(Hologram hologram) {
        final AnimationTrait trait = hologram.getData().getTraitTrait().getTrait(AnimationTrait.class);
        assert trait != null;
        return trait;
    }

    private boolean checkSupported(BukkitCommandActor actor, AnimationTrait trait, AnimationSetting setting) {
        if (trait.getPreset().supports(setting)) {
            return true;
        }

        translator.translate("commands.hologramtrait.animation.setting_not_supported")
                .withPrefix()
                .replace("setting", setting.getName())
                .replace("preset", trait.getPreset().getName())
                .replace("settings", trait.getPreset().getSupportedSettings().stream()
                        .map(AnimationSetting::getName)
                        .collect(Collectors.joining(", ")))
                .send(actor.sender());
        return false;
    }

    private void update(BukkitCommandActor actor, Hologram hologram, AnimationTrait trait, AnimationSetting setting, AnimationSettings settings) {
        trait.setSettings(settings);

        translator.translate("commands.hologramtrait.animation.setting.updated")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("setting", setting.getName())
                .replace("value", formatValue(setting, settings))
                .send(actor.sender());
    }

    private void sendInvalidDuration(BukkitCommandActor actor, long millis, long min) {
        translator.translate("commands.hologramtrait.animation.invalid_duration")
                .withPrefix()
                .replace("duration", formatDuration(millis))
                .replace("min", formatDuration(min))
                .replace("max", formatDuration(AnimationSettings.MAX_DURATION))
                .send(actor.sender());
    }

    private void sendInvalidNumber(BukkitCommandActor actor, double value, double min, double max) {
        translator.translate("commands.hologramtrait.animation.invalid_number")
                .withPrefix()
                .replace("value", String.valueOf(value))
                .replace("min", String.valueOf(min))
                .replace("max", String.valueOf(max))
                .send(actor.sender());
    }

    private String formatValue(AnimationSetting setting, AnimationSettings settings) {
        return switch (setting) {
            case DURATION -> formatDuration(settings.duration());
            case DELAY -> formatDuration(settings.delay());
            default -> setting.get(settings).toString().toLowerCase(Locale.ROOT);
        };
    }

    private String formatDuration(long millis) {
        return millis <= 0 ? "0s" : new FancyDuration(millis).toString();
    }
}
