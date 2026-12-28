package com.fancyinnovations.fancyholograms.tests.config;

import com.fancyinnovations.fancyholograms.api.FancyHolograms;
import com.fancyinnovations.fancyholograms.api.HologramRegistry;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.config.FHConfiguration;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestScheduler;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static de.oliver.plugintests.Expectable.expect;

public class ConfigurationTest {

    private final TestScheduler scheduler = new TestScheduler();
    private int saves;

    @FPTest(name = "The first and subsequent autosaves use the configured number of minutes")
    public void testAutosaveInterval(Player player) throws IOException {
        scheduleAutosave(true, 7);

        expect(scheduler.pendingTasks()).toEqual(1);
        expect(scheduler.initialDelay(TimeUnit.SECONDS)).toEqual(420L);
        expect(scheduler.interval(TimeUnit.SECONDS)).toEqual(420L);
        expect(saves).toEqual(0);
        scheduler.runNext();
        expect(saves).toEqual(1);
        scheduler.runNext();
        expect(saves).toEqual(2);
    }

    @FPTest(name = "Disabled autosave and nonpositive intervals schedule no saves")
    public void testDisabledAutosave(Player player) throws IOException {
        scheduleAutosave(false, 7);
        scheduleAutosave(true, 0);
        scheduleAutosave(true, -1);

        expect(scheduler.pendingTasks()).toEqual(0);
        expect(saves).toEqual(0);
    }

    private void scheduleAutosave(boolean enabled, int interval) throws IOException {
        Path file = Files.createTempFile("fh-autosave-", ".yml");
        try {
            Files.writeString(file, """
                    settings:
                      saving:
                        autosave:
                          enabled: %s
                          interval: %d
                    """.formatted(enabled, interval));
            FHConfiguration config = new FHConfiguration();
            config.init(file.toString());
            FancyHologramsPlugin.get().startAutosave(config, scheduler, () -> saves++);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @FPTest(name = "Text animations have their own interval and fall back to 100 ms below the minimum")
    public void testTextAnimationInterval(Player player) throws IOException {
        Path file = Files.createTempFile("fh-text-animation-", ".yml");
        try {
            FHConfiguration config = new FHConfiguration();
            config.init(file.toString());
            expect(config.getTextAnimationInterval()).toEqual(100);

            Files.writeString(file, """
                    settings:
                      performance:
                        hologram_update_interval_ms: 500
                        text_animation_interval_ms: 10
                    """);
            config.reload();
            expect(config.getTextAnimationInterval()).toEqual(10);
            expect(config.getHologramUpdateInterval()).toEqual(500);

            Files.writeString(file, "settings:\n  performance:\n    text_animation_interval_ms: 9\n");
            config.reload();
            expect(config.getTextAnimationInterval()).toEqual(100);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @FPTest(name = "Debug mode is disabled by default and can be enabled in the config")
    public void testDebugMode(Player player) throws IOException {
        Path file = Files.createTempFile("fh-debug-", ".yml");
        try {
            FHConfiguration config = new FHConfiguration();
            config.init(file.toString());
            expect(config.isDebugModeEnabled()).toBe(false);

            Files.writeString(file, "experimental_features:\n  enable_debug_mode: true\n");
            config.reload();
            expect(config.isDebugModeEnabled()).toBe(true);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @FPTest(name = "Command registration follows the startup setting and leaves the API usable")
    public void testDisabledCommands(Player player) {
        FancyHolograms api = FancyHolograms.get();
        boolean enabled = api.getHologramConfiguration().isRegisterCommands();
        expect(Bukkit.getCommandMap().getCommand("fancyholograms:hologram") != null).toBe(enabled);
        expect(Bukkit.getCommandMap().getCommand("fancyholograms:hologramtrait") != null).toBe(enabled);
        expect(Bukkit.getCommandMap().getCommand("fancyholograms:fancyholograms") != null).toBe(enabled);

        String name = UUID.randomUUID().toString();
        HologramRegistry registry = api.getRegistry();
        Hologram hologram = new HologramMock(new TextHologramData(name, player.getLocation()).setPersistent(false));
        try {
            expect(registry.register(hologram)).toBe(true);
            expect(registry.mustGet(name)).toBe(hologram);
        } finally {
            registry.unregister(hologram);
        }
    }
}
