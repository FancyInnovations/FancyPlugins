package com.fancyinnovations.fancyholograms.tests.commands;

import com.fancyinnovations.fancyholograms.commands.fancyholograms.ConfigCMD;
import com.fancyinnovations.fancyholograms.commands.fancyholograms.ConvertCMD;
import com.fancyinnovations.fancyholograms.commands.fancyholograms.StorageCMD;
import com.fancyinnovations.fancyholograms.commands.fancyholograms.VersionCMD;
import com.fancyinnovations.fancyholograms.config.FHConfiguration;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import de.oliver.fancyanalytics.logger.ExtendedFancyLogger;
import de.oliver.fancyanalytics.logger.LogLevel;
import de.oliver.fancylib.translations.message.Message;
import de.oliver.fancylib.versionFetcher.VersionFetcher;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import eu.decentsoftware.holograms.api.holograms.Hologram;
import net.kyori.adventure.text.Component;
import org.apache.maven.artifact.versioning.ComparableVersion;
import org.bukkit.entity.Player;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static de.oliver.plugintests.Expectable.expect;

public class AdminCommandTest {

    private final FancyHologramsPlugin plugin = FancyHologramsPlugin.get();
    private TestPlayer viewer;
    private BukkitCommandActor actor;

    @FPBeforeEach
    public void setUp(Player player) {
        viewer = new TestPlayer(player);
        actor = viewer.actor();
    }

    @FPTest(name = "Version shows the installed version even if the update check fails")
    public void testCurrentVersion(Player player) {
        String current = plugin.getVersionConfig().getVersion();
        Component installed = message("version.current_version").replace("version", current).buildComponent();

        new VersionCMD(new TestVersionFetcher(null)).version(actor);
        expect(viewer.messages()).toEqual(List.of(installed));

        viewer.messages().clear();
        new VersionCMD(new TestVersionFetcher(new ComparableVersion(current))).version(actor);
        expect(viewer.messages()).toEqual(List.of(installed));
    }

    @FPTest(name = "Version offers the download link when a newer release is available")
    public void testOutdatedVersion(Player player) {
        String current = plugin.getVersionConfig().getVersion();
        TestVersionFetcher fetcher = new TestVersionFetcher(new ComparableVersion("9999.0.0"));
        new VersionCMD(fetcher).version(actor);

        expect(viewer.messages().size()).toEqual(2);
        expect(viewer.messages().getLast()).toEqual(message("version.version_outdated")
                .replace("version", current)
                .replace("latestVersion", "9999.0.0")
                .replace("downloadURL", fetcher.getDownloadUrl())
                .buildComponent());
    }

    @FPTest(name = "Config show separates current settings and experimental features from their defaults")
    public void testConfigShow(Player player) throws IOException {
        Path file = Files.createTempFile("fh-config-show-", ".yml");
        try {
            Files.writeString(file, """
                    settings:
                      logging:
                        level: WARN
                    experimental_features:
                      disable_holograms_for_bedrock_players: true
                    """);
            FHConfiguration config = new FHConfiguration();
            config.init(file.toString());
            TestLogger logger = new TestLogger();
            new ConfigCMD(config, logger).show(actor);

            List<Component> messages = viewer.messages();
            expect(messages.getFirst()).toEqual(message("config.show.settings_header").buildComponent());
            int header = messages.indexOf(message("config.show.experimental_header").buildComponent());
            int logging = messages.indexOf(configEntry("logging.level", "WARN", "INFO"));
            int feature = messages.indexOf(configEntry("disable_holograms_for_bedrock_players", "true", "false"));
            expect(logging > 0 && logging < header).toBe(true);
            expect(feature > header).toBe(true);
            expect(logger.levels.isEmpty()).toBe(true);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @FPTest(name = "Config reload reads the changed file and applies the new log level")
    public void testConfigReload(Player player) throws IOException {
        Path file = Files.createTempFile("fh-config-reload-", ".yml");
        try {
            FHConfiguration config = new FHConfiguration();
            config.init(file.toString());
            TestLogger logger = new TestLogger();
            ConfigCMD command = new ConfigCMD(config, logger);
            expect(config.getLogLevel()).toEqual("INFO");
            Files.writeString(file, """
                    settings:
                      logging:
                        level: DEBUG
                    """);

            command.reload(actor);

            expect(config.getLogLevel()).toEqual("DEBUG");
            expect(logger.levels).toEqual(List.of(LogLevel.DEBUG));
            expect(viewer.messages()).toEqual(List.of(message("config.reload.success").buildComponent()));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @FPTest(name = "Storage save reports the save result without reloading holograms")
    public void testStorageSave(Player player) {
        TestStorageCMD command = new TestStorageCMD();
        command.save(actor);
        command.save(actor);

        expect(command.operations).toEqual(List.of("save", "save"));
        expect(viewer.messages()).toEqual(List.of(
                message("storage.save.success").buildComponent(),
                message("storage.save.failed").buildComponent()
        ));
    }

    @FPTest(name = "Storage load reports the reload result without saving holograms")
    public void testStorageLoad(Player player) {
        TestStorageCMD command = new TestStorageCMD();
        command.load(actor);
        command.load(actor);

        expect(command.operations).toEqual(List.of("load", "load"));
        expect(viewer.messages()).toEqual(List.of(
                message("storage.load.success").buildComponent(),
                message("storage.load.failed").buildComponent()
        ));
    }

    @FPTest(name = "Convert distinguishes a missing DecentHolograms plugin from an empty source")
    public void testConvertDecentHolograms(Player player) {
        ConvertCMD missing = new TestConvertCMD(null);
        ConvertCMD empty = new TestConvertCMD(List.of());
        missing.onDecentHolograms(actor);
        empty.onDecentHolograms(actor);

        expect(viewer.messages()).toEqual(List.of(
                message("convert.plugin_not_found").replace("source_plugin", "DecentHolograms").buildComponent(),
                message("convert.no_holograms_found").replace("source_plugin", "DecentHolograms").buildComponent()
        ));
    }

    private Message message(String key) {
        return plugin.getTranslator().translate("commands.fancyholograms." + key).withPrefix();
    }

    private Component configEntry(String path, String value, String defaultValue) {
        return plugin.getTranslator().translate("commands.fancyholograms.config.show.entry")
                .replace("path", path)
                .replace("value", value)
                .replace("default", defaultValue)
                .buildComponent();
    }

    private static class TestLogger extends ExtendedFancyLogger {

        private final List<LogLevel> levels = new ArrayList<>();

        TestLogger() {
            super("ConfigCMD", LogLevel.INFO, List.of(), List.of());
        }

        @Override
        public void setCurrentLevel(LogLevel level) {
            super.setCurrentLevel(level);
            levels.add(level);
        }
    }

    private static class TestStorageCMD extends StorageCMD {

        private final List<String> operations = new ArrayList<>();

        @Override
        protected boolean saveHolograms() {
            operations.add("save");
            return operations.size() == 1;
        }

        @Override
        protected boolean reloadHolograms() {
            operations.add("load");
            return operations.size() == 1;
        }
    }

    private static class TestConvertCMD extends ConvertCMD {

        private final Iterable<Hologram> holograms;

        TestConvertCMD(Iterable<Hologram> holograms) {
            this.holograms = holograms;
        }

        @Override
        protected Iterable<Hologram> getDecentHolograms() {
            return holograms;
        }
    }

    private record TestVersionFetcher(ComparableVersion newestVersion) implements VersionFetcher {

        @Override
        public ComparableVersion fetchNewestVersion() {
            return newestVersion;
        }

        @Override
        public String getDownloadUrl() {
            return "https://example.com/download";
        }
    }
}
