package com.fancyinnovations.fancyholograms.commands.hologram;

import com.fancyinnovations.fancyholograms.api.data.BlockHologramData;
import com.fancyinnovations.fancyholograms.api.data.DisplayHologramData;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.events.HologramCreateEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import com.fancyinnovations.fancyholograms.template.HologramTemplate;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.annotation.Flag;
import revxrsal.commands.annotation.Optional;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

import java.util.List;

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
            @Flag @Optional HologramType type,
            @Flag(shorthand = 'T') @Optional HologramTemplate template // -t is already used by the type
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

        if (template != null && type != null && type != template.getType()) {
            translator.translate("commands.hologram.create.template_type_mismatch")
                    .withPrefix()
                    .replace("template", template.getId())
                    .replace("type", template.getType().name())
                    .send(actor.sender());
            return;
        }

        Location loc = actor.requirePlayer().getLocation();
        loc.setYaw(0);
        loc.setPitch(0);

        final HologramData data;
        if (template != null) {
            data = template.createHologramData(name, loc);
        } else {
            data = createDefaultData(name, loc, type == null ? HologramType.TEXT : type);
        }
        data.setFilePath(name);

        final Hologram holo = registry.create(data);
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

        final List<String> failedTraits = template != null
                ? plugin.getTemplateService().attachTraits(template, holo)
                : List.of();
        registry.saveOnChange(holo.getData());

        if (actor.isPlayer()) {
            SelectCMD.selectHologram(actor.requirePlayer(), holo);
        }

        translator.translate("commands.hologram.create.success")
                .withPrefix()
                .replace("name", name)
                .replace("type", data.getType().name())
                .send(actor.sender());

        if (!failedTraits.isEmpty()) {
            translator.translate("commands.hologram.create.template_traits_failed")
                    .withPrefix()
                    .replace("template", template.getId())
                    .replace("traits", String.join(", ", failedTraits))
                    .send(actor.sender());
        }

        if (template != null && !template.getInstructions().isEmpty()) {
            translator.translate("commands.hologram.create.template_instructions")
                    .withPrefix()
                    .replace("template", template.getId())
                    .send(actor.sender());
        }

        switch (data.getType()) {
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

    private DisplayHologramData createDefaultData(String name, Location loc, HologramType type) {
        return switch (type) {
            case TEXT -> new TextHologramData(name, loc);
            case ITEM -> new ItemHologramData(name, loc).setBillboard(Display.Billboard.FIXED);
            case BLOCK -> new BlockHologramData(name, loc).setBillboard(Display.Billboard.FIXED);
        };
    }

}
