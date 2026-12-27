package com.fancyinnovations.fancyholograms.trait.builtin;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.trait.HologramTrait;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitClass;
import com.fancyinnovations.fancyholograms.util.PluginUtils;
import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.NpcAttribute;
import de.oliver.fancynpcs.api.NpcData;
import de.oliver.fancynpcs.api.actions.ActionTrigger;
import de.oliver.fancynpcs.api.actions.NpcAction;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@ApiStatus.Experimental
@HologramTraitClass(traitName = "interaction_trait")
public class InteractionTrait extends HologramTrait {

    private static final Configuration DEFAULT_CONFIG = new Configuration(List.of(
            new ActionConfig("message", "Hi, you just clicked a hologram!")
    ));

    private final FancyNpcsPlugin fancyNpcs;
    private volatile Configuration config = DEFAULT_CONFIG;
    private volatile Npc hitbox;

    public InteractionTrait() {
        if (!PluginUtils.isFancyNpcsEnabled()) {
            throw new IllegalStateException("FancyNpcs is not enabled. Please enable it to use InteractionTrait.");
        }
        this.fancyNpcs = FancyNpcsPlugin.get();
    }

    @Override
    public void onAttach() {
        if (!(hologram.getData() instanceof TextHologramData)) {
            throw new IllegalStateException("Hologram must be a text hologram to use InteractionTrait");
        }
    }

    @Override
    public synchronized void onRegister() {
        String name = "hologram_hitbox_for_" + hologram.getData().getName();
        if (fancyNpcs.getNpcManager().getNpc(name) != null) {
            throw new IllegalStateException("An NPC named " + name + " already exists");
        }

        hitbox = fancyNpcs.getNpcAdapter().apply(new NpcData(name, UUID.randomUUID(), hologram.getData().getLocation()));
        hitbox.setSaveToFile(false);
        hitbox.getData().setType(EntityType.INTERACTION);
        hitbox.getData().setDisplayName("<empty>");
        hitbox.create();
        fancyNpcs.getNpcManager().registerNpc(hitbox);
        updateHitbox();
    }

    @Override
    public void onSpawn(Player player) {
        this.updateHitbox();
    }

    @Override
    public void onDespawn(Player player) {
        this.updateHitbox();
    }

    @Override
    public void onModify() {
        this.updateHitbox();
    }

    @Override
    public synchronized void onUnregister() {
        if (hitbox == null) {
            return;
        }

        Npc previous = hitbox;
        hitbox = null;
        try {
            previous.removeForAll();
        } finally {
            fancyNpcs.getNpcManager().removeNpc(previous);
        }
    }

    @Override
    public synchronized void save() {
        save(config);
    }

    private void save(Configuration config) {
        if (hologram == null || !hologram.getData().isPersistent()) {
            return;
        }

        try {
            storage.set(hologram.getData().getName(), config);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to save configuration for InteractionTrait", e);
        }
    }

    @Override
    public synchronized void load() {
        if (!hologram.getData().isPersistent()) {
            return;
        }

        try {
            Configuration stored = storage.get(hologram.getData().getName(), Configuration.class);
            if (stored == null) {
                stored = DEFAULT_CONFIG;
                save(stored);
            }
            config = stored;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load configuration for InteractionTrait", e);
        }
    }

    public synchronized void updateHitbox() {
        if (hitbox == null || !PluginUtils.isFancyNpcsEnabled()) {
            return;
        }

        NpcData data = hitbox.getData();
        if (fancyNpcs.getNpcManager().getNpc(data.getName()) == null) {
            fancyNpcs.getNpcManager().registerNpc(hitbox);
        }

        List<NpcAction.NpcActionData> actions = new ArrayList<>();
        for (ActionConfig actionConfig : config.actions()) {
            NpcAction action = fancyNpcs.getActionManager().getActionByName(actionConfig.action());
            if (action == null) {
                logger.warn("Action " + actionConfig.action() + " is not registered");
                continue;
            }

            actions.add(new NpcAction.NpcActionData(actions.size(), action, actionConfig.value()));
        }
        data.getActions().put(ActionTrigger.ANY_CLICK, actions);
        data.setLocation(hologram.getData().getLocation());

        NpcAttribute widthAttr = fancyNpcs.getAttributeManager().getAttributeByName(EntityType.INTERACTION, "width");
        data.addAttribute(widthAttr, String.valueOf(calcWidth()));

        NpcAttribute heightAttr = fancyNpcs.getAttributeManager().getAttributeByName(EntityType.INTERACTION, "height");
        data.addAttribute(heightAttr, String.valueOf(calcHeight()));

        hitbox.removeForAll();
        hitbox.spawnForAll();
        hitbox.updateForAll();
    }

    private double calcHeight() {
        int lines = ((TextHologramData) hologram.getData()).getText().size();
        double heightPerLine = 0.25;
        double scale = ((TextHologramData) hologram.getData()).getScale().y;
        return lines * heightPerLine * scale;
    }

    private double calcWidth() {
        List<String> lines = ((TextHologramData) hologram.getData()).getText();
        double maxCharacters = 0;
        for (String line : lines) {
            if (line.length() > maxCharacters) {
                maxCharacters = line.length();
            }
        }

        double widthPerCharacter = 0.12;
        double scale = ((TextHologramData) hologram.getData()).getScale().x;
        return maxCharacters * widthPerCharacter * scale;
    }

    public Configuration getConfig() {
        return config;
    }

    public synchronized void setConfig(Configuration config) {
        save(config);
        this.config = config;
        updateHitbox();
    }

    public Npc getHitbox() {
        return hitbox;
    }

    public record ActionConfig(
            String action,
            String value
    ) {

    }

    public record Configuration(
            List<ActionConfig> actions
    ) {

        public Configuration {
            actions = List.copyOf(actions);
        }
    }
}
