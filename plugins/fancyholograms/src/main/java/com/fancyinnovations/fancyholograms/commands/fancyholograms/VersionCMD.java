package com.fancyinnovations.fancyholograms.commands.fancyholograms;

import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import de.oliver.fancylib.VersionConfig;
import de.oliver.fancylib.versionFetcher.VersionFetcher;
import org.apache.maven.artifact.versioning.ComparableVersion;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public class VersionCMD extends FancyContext {

    public static final VersionCMD INSTANCE = new VersionCMD(FancyHologramsPlugin.get().getVersionFetcher());

    private final VersionFetcher versionFetcher;

    public VersionCMD(VersionFetcher versionFetcher) {
        this.versionFetcher = versionFetcher;
    }

    @Command("fancyholograms version")
    @Description("Shows the current version of the plugin and whether it is up to date")
    @CommandPermission("fancyholograms.commands.fancyholograms.version")
    public void version(
            final BukkitCommandActor actor
    ) {
        VersionConfig versionConfig = plugin.getVersionConfig();

        ComparableVersion currentVersion = new ComparableVersion(versionConfig.getVersion());
        ComparableVersion newestVersion = versionFetcher.fetchNewestVersion();

        translator.translate("commands.fancyholograms.version.current_version")
                .withPrefix()
                .replace("version", versionConfig.getVersion())
                .send(actor.sender());

        if (newestVersion != null && currentVersion.compareTo(newestVersion) < 0) {
            translator.translate("commands.fancyholograms.version.version_outdated")
                    .withPrefix()
                    .replace("version", versionConfig.getVersion())
                    .replace("latestVersion", newestVersion.toString())
                    .replace("downloadURL", versionFetcher.getDownloadUrl())
                    .send(actor.sender());
        }
    }

}
