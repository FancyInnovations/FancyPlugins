package com.fancyinnovations.fancyholograms.commands.hologram;

import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.template.HologramTemplate;
import com.fancyinnovations.fancyholograms.template.HologramTemplateService;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

import java.io.IOException;
import java.util.Collection;
import java.util.List;

public final class TemplateCMD extends FancyContext {

    public static final TemplateCMD INSTANCE = new TemplateCMD();

    private TemplateCMD() {
    }

    @Command("hologram template list")
    @Description("Lists all hologram templates")
    @CommandPermission("fancyholograms.commands.hologram.template.list")
    public void list(
            final @NotNull BukkitCommandActor actor
    ) {
        Collection<HologramTemplate> templates = plugin.getTemplateService().getAll();

        if (templates.isEmpty()) {
            translator.translate("commands.hologram.template.list.empty")
                    .withPrefix()
                    .send(actor.sender());
            return;
        }

        translator.translate("commands.hologram.template.list.header")
                .withPrefix()
                .replace("count", String.valueOf(templates.size()))
                .send(actor.sender());

        for (HologramTemplate template : templates) {
            translator.translate("commands.hologram.template.list.entry")
                    .replace("template", template.getId())
                    .replace("type", template.getType().name())
                    .send(actor.sender());
        }
    }

    @Command("hologram template info <template>")
    @Description("Shows information about a hologram template")
    @CommandPermission("fancyholograms.commands.hologram.template.info")
    public void info(
            final @NotNull BukkitCommandActor actor,
            final @NotNull HologramTemplate template
    ) {
        translator.translate("commands.hologram.template.info.header")
                .withPrefix()
                .replace("template", template.getId())
                .send(actor.sender());

        if (!template.getDescription().isEmpty()) {
            translator.translate("commands.hologram.template.info.description")
                    .replace("description", template.getDescription())
                    .send(actor.sender());
        }

        translator.translate("commands.hologram.info.type")
                .replace("type", template.getType().name())
                .send(actor.sender());

        translator.translate("commands.hologram.template.info.visibility")
                .replace("visibility", template.getVisibility().name())
                .send(actor.sender());

        InfoCMD.INSTANCE.sendProperties(actor, template.createPreview());

        if (!template.getTraits().isEmpty()) {
            translator.translate("commands.hologram.template.info.traits")
                    .replace("traits", String.join(", ", template.getTraits()))
                    .send(actor.sender());
        }

        if (!template.getInstructions().isEmpty()) {
            translator.translate("commands.hologram.template.info.instructions_header")
                    .send(actor.sender());

            for (String instruction : template.getInstructions()) {
                translator.translate("commands.hologram.template.info.instructions_entry")
                        .replace("instruction", instruction)
                        .send(actor.sender());
            }
        }
    }

    @Command("hologram template save <hologram> <template>")
    @Description("Saves a hologram as a reusable template")
    @CommandPermission("fancyholograms.commands.hologram.template.save")
    public void save(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull String template
    ) {
        if (!HologramTemplateService.isValidId(template)) {
            translator.translate("commands.hologram.template.save.invalid_id")
                    .withPrefix()
                    .send(actor.sender());
            return;
        }

        if (plugin.getTemplateService().exists(template)) {
            translator.translate("commands.hologram.template.save.already_exists")
                    .withPrefix()
                    .replace("template", template)
                    .send(actor.sender());
            return;
        }

        try {
            plugin.getTemplateService().save(template, hologram);
        } catch (IOException | RuntimeException e) {
            logger.error("Failed to save hologram template " + template, ThrowableProperty.of(e));
            translator.translate("commands.hologram.template.save.failed")
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .replace("template", template)
                    .send(actor.sender());
            return;
        }

        translator.translate("commands.hologram.template.save.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("template", template)
                .send(actor.sender());
    }

    @Command("hologram template remove <template>")
    @Description("Removes a hologram template")
    @CommandPermission("fancyholograms.commands.hologram.template.remove")
    public void remove(
            final @NotNull BukkitCommandActor actor,
            final @NotNull HologramTemplate template
    ) {
        try {
            plugin.getTemplateService().remove(template);
        } catch (IOException e) {
            logger.error("Failed to remove hologram template " + template.getId(), ThrowableProperty.of(e));
            translator.translate("commands.hologram.template.remove.failed")
                    .withPrefix()
                    .replace("template", template.getId())
                    .send(actor.sender());
            return;
        }

        translator.translate("commands.hologram.template.remove.success")
                .withPrefix()
                .replace("template", template.getId())
                .send(actor.sender());
    }

    @Command("hologram template reload")
    @Description("Reloads all hologram templates from their files")
    @CommandPermission("fancyholograms.commands.hologram.template.reload")
    public void reload(
            final @NotNull BukkitCommandActor actor
    ) {
        List<String> failed = plugin.getTemplateService().load();

        translator.translate("commands.hologram.template.reload.success")
                .withPrefix()
                .replace("count", String.valueOf(plugin.getTemplateService().getAll().size()))
                .send(actor.sender());

        if (!failed.isEmpty()) {
            translator.translate("commands.hologram.template.reload.failed_files")
                    .withPrefix()
                    .replace("files", String.join(", ", failed))
                    .send(actor.sender());
        }
    }
}
