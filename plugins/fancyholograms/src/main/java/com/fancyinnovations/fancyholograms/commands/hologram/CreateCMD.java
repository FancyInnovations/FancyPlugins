package com.fancyinnovations.fancyholograms.commands.hologram;

import com.fancyinnovations.fancyholograms.api.data.BlockHologramData;
import com.fancyinnovations.fancyholograms.api.data.DisplayHologramData;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.events.HologramCreateEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.annotation.Flag;
import revxrsal.commands.annotation.Optional;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public class CreateCMD extends FancyContext {

    public static final CreateCMD INSTANCE = new CreateCMD(FancyHologramsPlugin.get().getRegistry());

    private final HologramRegistryImpl registry;

    public CreateCMD(HologramRegistryImpl registry) {
        this.registry = registry;
    }

    @Command("hologram create")
    @Description("Creates a new hologram at your location")
    @CommandPermission("fancyholograms.commands.hologram.create")
    public void create(
            final BukkitCommandActor actor,
            String name,
            @Flag @Optional HologramType type
    ) {
        if (registry.contains(name)) {
            translator.translate("commands.hologram.create.already_exists")
                    .replace("name", name)
                    .withPrefix()
                    .send(actor.sender());
            return;
        }

        if (name.contains(".")) {
            translator.translate("commands.hologram.create.no_dot")
                    .withPrefix()
                    .send(actor.sender());
            return;
        }

        Location loc = actor.requirePlayer().getLocation();
        loc.setYaw(0);
        loc.setPitch(0);

        DisplayHologramData displayData = null;

        if (type == null) {
            type = HologramType.TEXT;
        }

        switch (type) {
            case TEXT -> displayData = new TextHologramData(name, loc);
            case ITEM -> {
                displayData = new ItemHologramData(name, loc);
                displayData.setBillboard(Display.Billboard.FIXED);
            }
            case BLOCK -> {
                displayData = new BlockHologramData(name, loc);
                displayData.setBillboard(Display.Billboard.FIXED);
            }
        }
        displayData.setFilePath(name);

        final Hologram holo = registry.create(displayData);
        if (!new HologramCreateEvent(holo, actor.requirePlayer()).callEvent()) {
            translator.translate("commands.hologram.create.canceled")
                    .withPrefix()
                    .send(actor.sender());
            return;
        }

        if (!registry.register(holo)) {
            translator.translate("commands.hologram.create.already_exists")
                    .withPrefix()
                    .replace("name", name)
                    .send(actor.sender());
            return;
        }
        registry.saveOnChange(holo.getData());

        if (actor.isPlayer()) {
            SelectCMD.selectHologram(actor.requirePlayer(), holo);
        }

        translator.translate("commands.hologram.create.success")
                .withPrefix()
                .replace("name", name)
                .replace("type", type.name())
                .send(actor.sender());

        switch (type) {
            case TEXT -> translator.translate("commands.hologram.create.success_actions_text")
                    .withPrefix()
                    .replace("name", name)
                    .send(actor.sender());
            case ITEM -> translator.translate("commands.hologram.create.success_actions_item")
                    .withPrefix()
                    .replace("name", name)
                    .send(actor.sender());
            case BLOCK -> translator.translate("commands.hologram.create.success_actions_block")
                    .withPrefix()
                    .replace("name", name)
                    .send(actor.sender());
        }
    }

}
