package de.oliver.plugintests.runner;

import de.oliver.plugintests.FPTestSuite;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;

public final class PluginTestRunner extends JavaPlugin {

    @Override
    public void onEnable() {
        String suiteName = System.getProperty("pluginTests.suite");
        if (suiteName == null) {
            getLogger().warning("No test suite specified. Skipping plugin tests.");
            return;
        }

        // Run after the target plugin enables, before Paper wraps Bukkit commands for vanilla players.
        runTests(suiteName);
    }

    private void runTests(String suiteName) {
        try {
            for (String plugin : getPluginMeta().getPluginDependencies()) {
                requireEnabled(plugin);
            }
            String dependency = System.getProperty("pluginTests.requiredPlugin");
            if (dependency != null) {
                requireEnabled(dependency);
            }

            Class<? extends FPTestSuite> suiteClass = Class.forName(suiteName).asSubclass(FPTestSuite.class);
            FPTestSuite suite = suiteClass.getConstructor().newInstance();
            int count = suite.getEnabledTestCount();
            if (count == 0) {
                throw new IllegalStateException("No enabled tests in " + suiteName);
            }

            getLogger().info("Running " + count + " tests in " + suiteName);
            if (!suite.runAllTests(SimulatedPlayer.create())) {
                getLogger().severe("Plugin tests failed in " + suiteName);
                return;
            }

            String result = "Passed " + count + " tests in " + suiteName;
            Files.writeString(Path.of("tests-passed.txt"), result);
            getLogger().info(result);
        } catch (Exception | LinkageError | AssertionError e) {
            getLogger().log(Level.SEVERE, "Could not run " + suiteName, e);
        } finally {
            // Let the server finish startup before requesting a clean shutdown.
            Bukkit.getGlobalRegionScheduler().run(this, task -> Bukkit.shutdown());
        }
    }

    private void requireEnabled(String plugin) {
        if (!Bukkit.getPluginManager().isPluginEnabled(plugin)) {
            throw new IllegalStateException(plugin + " is not enabled");
        }
    }
}
