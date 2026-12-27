package com.fancyinnovations.fancyholograms.commands.fancyholograms;

import com.fancyinnovations.fancyholograms.api.data.DisplayHologramData;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.data.property.Visibility;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import de.oliver.fancyanalytics.sdk.events.Event;
import eu.decentsoftware.holograms.api.DecentHologramsAPI;
import eu.decentsoftware.holograms.api.holograms.Hologram;
import eu.decentsoftware.holograms.api.holograms.HologramLine;
import eu.decentsoftware.holograms.api.holograms.enums.HologramLineType;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.joml.Vector3f;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class ConvertCMD extends FancyContext {

    public static final ConvertCMD INSTANCE = new ConvertCMD();

    protected ConvertCMD() {
    }

    protected Iterable<Hologram> getDecentHolograms() {
        if (!Bukkit.getPluginManager().isPluginEnabled("DecentHolograms")) {
            return null;
        }
        return DecentHologramsAPI.get().getHologramManager().getHolograms();
    }

    @Command("fancyholograms convert decentholograms")
    @Description("Converts all holograms from DecentHolograms to FancyHolograms")
    @CommandPermission("fancyholograms.commands.fancyholograms.convert.decentholograms")
    public void onDecentHolograms(final BukkitCommandActor actor) {
        final CommandSender sender = actor.sender();
        Iterable<Hologram> holograms = getDecentHolograms();
        if (holograms == null) {
            translator.translate("commands.fancyholograms.convert.plugin_not_found")
                    .withPrefix()
                    .replace("source_plugin", "DecentHolograms")
                    .send(sender);
            return;
        }

        int convertedCount = 0;
        int failedCount = 0;
        for (Hologram hologram : holograms) {
            if (!hologram.isSaveToFile()) continue; // temporary hologram of another plugin

            try {
                convertHologram(hologram);
                convertedCount++;
            } catch (Exception e) {
                failedCount++;
                logger.error("Could not convert DecentHolograms hologram '" + hologram.getName() + "'", ThrowableProperty.of(e));
                translator.translate("commands.fancyholograms.convert.hologram_failed")
                        .withPrefix()
                        .replaceStripped("name", hologram.getName())
                        .replaceStripped("reason", e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName())
                        .send(sender);
            }
        }

        if (convertedCount == 0 && failedCount == 0) {
            translator.translate("commands.fancyholograms.convert.no_holograms_found")
                    .withPrefix()
                    .replace("source_plugin", "DecentHolograms")
                    .send(sender);
            return;
        }

        if (convertedCount > 0) {
            Event event = new Event("HologramsConverted", new HashMap<>())
                    .withProperty("source_plugin", "DecentHolograms")
                    .withProperty("count", String.valueOf(convertedCount));
            plugin.getMetrics().getFancyAnalytics().sendEvent(event);

            translator.translate("commands.fancyholograms.convert.success")
                    .withPrefix()
                    .replace("source_plugin", "DecentHolograms")
                    .replace("converted_count", String.valueOf(convertedCount))
                    .send(sender);
        }

        if (failedCount > 0) {
            translator.translate("commands.fancyholograms.convert.failed_summary")
                    .withPrefix()
                    .replace("source_plugin", "DecentHolograms")
                    .replace("failed_count", String.valueOf(failedCount))
                    .send(sender);
        }
    }

    // The parameter must not be a DecentHolograms type: the command framework reads the signatures of all methods in this class,
    // which would fail on servers without DecentHolograms and prevent the plugin from being enabled.
    private void convertHologram(final Object decentHologram) {
        final Hologram source = (Hologram) decentHologram;

        // A FancyHolograms hologram is either a text or an item, so mixed holograms are split up
        List<DisplayHologramData> results = new ArrayList<>();
        TextHologramData text = null;
        for (HologramLine line : source.getPage(0).getLines()) {
            String name = results.isEmpty() ? source.getName() : source.getName() + "_part_" + (results.size() + 1);

            // DecentHolograms places lines below their location, FancyHolograms places texts above it
            Location loc = line.getLocation().clone().subtract(0, line.getHeight(), 0);
            loc.setRotation(0, 0);

            switch (line.getType()) {
                case TEXT -> {
                    if (text == null) {
                        text = new TextHologramData(name, loc);
                        text.setText(new ArrayList<>());
                        text.setTextUpdateInterval(source.getUpdateInterval() * 50); // ticks to milliseconds
                        results.add(text);
                    } else {
                        text.setLocation(text.getLocation().subtract(0, line.getHeight(), 0));
                    }
                    text.addLine(line.getContent()
                            .replaceAll("\\{(/?#\\w{6})}", "<$1>")
                            .replaceAll("<(#\\w{6})>([^<]*)</(#\\w{6})>", "<gradient:$1:$3>$2</gradient>")
                            .replace("{player}", "%player_name%"));
                }
                case ICON, HEAD, SMALLHEAD -> {
                    text = null;
                    if (line.getItem().getMaterial().isAir()) continue; // empty items can't be saved

                    boolean isIcon = line.getType() == HologramLineType.ICON;
                    loc.add(0, line.getHeight() / 2, 0);
                    loc.setYaw(line.getFacing());

                    ItemHologramData item = new ItemHologramData(name, loc);
                    item.setItemStack(line.getItem().parse(null));
                    item.setScale(new Vector3f(isIcon ? 0.5f : 1f));
                    item.setBillboard(isIcon ? Display.Billboard.VERTICAL : Display.Billboard.FIXED);
                    results.add(item);
                }
                default -> {
                    text = null; // entities are not supported
                    continue;
                }
            }

            DisplayHologramData data = results.getLast();
            data.setVisibilityDistance(source.getDisplayRange());
            if (!source.isEnabled()) {
                data.setVisibility(Visibility.MANUAL);
            } else if (source.getPermission() != null || line.getPermission() != null) {
                data.setVisibility(Visibility.PERMISSION_REQUIRED);
            }
        }

        if (results.isEmpty()) {
            throw new IllegalStateException("Hologram has no text or items");
        }

        // Register FancyHolograms holograms
        for (DisplayHologramData data : results) {
            if (!plugin.getRegistry().register(plugin.getHologramFactory().apply(data))) {
                throw new IllegalStateException("A hologram with the name " + data.getName() + " already exists");
            }
        }
    }
}
