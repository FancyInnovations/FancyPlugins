package com.fancyinnovations.fancyholograms.commands.fancyholograms;

import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.tests.FHTests;
import org.bukkit.entity.Player;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

import java.util.concurrent.atomic.AtomicBoolean;

public final class RunTestsCMD extends FancyContext {

    public static final RunTestsCMD INSTANCE = new RunTestsCMD();

    private final AtomicBoolean running = new AtomicBoolean();

    private RunTestsCMD() {
    }

    @Command("fancyholograms run_tests")
    @Description("Runs the FancyHolograms plugin tests")
    @CommandPermission("fancyholograms.commands.fancyholograms.run_tests")
    public void runTests(final BukkitCommandActor actor) {
        Player player = actor.requirePlayer();
        if (!config.isDebugModeEnabled() || !config.isRegisterCommands()) {
            translator.translate("commands.fancyholograms.run_tests.disabled")
                    .withPrefix()
                    .send(player);
            return;
        }

        if (!running.compareAndSet(false, true)) {
            translator.translate("commands.fancyholograms.run_tests.already_running")
                    .withPrefix()
                    .send(player);
            return;
        }

        try {
            FHTests tests = new FHTests();
            boolean passed = tests.runAllTests(player);
            String message = passed
                    ? "commands.fancyholograms.run_tests.success"
                    : "commands.fancyholograms.run_tests.failed";
            translator.translate(message)
                    .withPrefix()
                    .replace("count", String.valueOf(tests.getEnabledTestCount()))
                    .send(player);
        } finally {
            running.set(false);
        }
    }
}
