package com.fancyinnovations.fancyholograms.storage.json;

import com.fancyinnovations.fancyholograms.api.FancyHolograms;
import com.fancyinnovations.fancyholograms.api.data.*;
import com.fancyinnovations.fancyholograms.api.trait.HologramTrait;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitRegistry;
import com.fancyinnovations.fancyholograms.storage.json.model.*;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.inventory.ItemStack;
import org.joml.Vector3f;

import java.util.Base64;
import java.util.List;
import java.util.Locale;

public class JsonAdapter {

    public static JsonDataUnion toUnion(HologramData data) {
        return switch (data.getType()) {
            case TEXT -> toUnion((TextHologramData) data);
            case ITEM -> toUnion((ItemHologramData) data);
            case BLOCK -> toUnion((BlockHologramData) data);
        };
    }

    public static JsonHologramData hologramDataToJson(HologramData data) {
        Location location = data.getLocation();
        return new JsonHologramData(
                data.getName(),
                data.getType(),
                new JsonLocation(
                        data.getWorldName(),
                        location.getX(),
                        location.getY(),
                        location.getZ(),
                        location.getYaw(),
                        location.getPitch()
                ),
                data.getWorldName(),
                data.getVisibilityDistance(),
                data.getVisibility(),
                data.getLinkedNpcName(),
                data.getTraitTrait().getStoredTraitNames()
        );
    }

    public static JsonDisplayHologramData displayHologramDataToJson(DisplayHologramData data) {
        Vector3f scale = data.getScale();
        Vector3f translation = data.getTranslation();
        Display.Brightness brightness = data.getBrightness();

        return new JsonDisplayHologramData(
                new JsonVec3f(scale.x(), scale.y(), scale.z()),
                new JsonVec3f(translation.x(), translation.y(), translation.z()),
                data.getShadowRadius(),
                data.getShadowStrength(),
                brightness == null ? null : new JsonBrightness(brightness.getBlockLight(), brightness.getSkyLight()),
                data.getBillboard(),
                data.getGlowingColor(),
                data.getInterpolationDuration() == DisplayHologramData.DEFAULT_INTERPOLATION_DURATION
                        ? null : data.getInterpolationDuration()
        );
    }

    public static JsonTextHologramData textHologramDataToJson(TextHologramData data) {
        return new JsonTextHologramData(
                data.getText(),
                data.hasTextShadow(),
                data.isSeeThrough(),
                data.getTextAlignment(),
                data.getTextUpdateInterval(),
                data.getBackground() == null ? "" : "#" + Integer.toHexString(data.getBackground().asARGB()),
                Byte.toUnsignedInt(data.getTextOpacity()),
                data.getLineWidth()
        );
    }

    public static JsonBlockHologramData blockHologramDataToJson(BlockHologramData data) {
        return new JsonBlockHologramData(
                data.getBlockData() != null ? data.getBlockData().getAsString() : data.getBlock().name()
        );
    }

    public static JsonItemHologramData itemHologramDataToJson(ItemHologramData data) {
        return new JsonItemHologramData(
                Base64.getEncoder().encodeToString(data.getItemStack().serializeAsBytes())
        );
    }

    public static JsonDataUnion toUnion(TextHologramData data) {
        return new JsonDataUnion(
                hologramDataToJson(data),
                displayHologramDataToJson(data),
                textHologramDataToJson(data),
                null,
                null
        );
    }

    public static JsonDataUnion toUnion(ItemHologramData data) {
        return new JsonDataUnion(
                hologramDataToJson(data),
                displayHologramDataToJson(data),
                null,
                itemHologramDataToJson(data),
                null
        );
    }

    public static JsonDataUnion toUnion(BlockHologramData data) {
        return new JsonDataUnion(
                hologramDataToJson(data),
                displayHologramDataToJson(data),
                null,
                null,
                blockHologramDataToJson(data)
        );
    }

    public static HologramData fromJson(JsonDataUnion data) {
        JsonHologramData hologram = data.hologram_data();
        JsonLocation position = hologram.location();
        if (!hologram.world_name().equals(position.world())) {
            throw new IllegalArgumentException("World name in hologram data does not match location world");
        }

        Location location = new Location(
                Bukkit.getWorld(hologram.world_name()),
                position.x(), position.y(), position.z(),
                position.yaw(), position.pitch()
        );

        String name = hologram.name();
        DisplayHologramData result = switch (hologram.type()) {
            case TEXT -> readTextHologram(name, location, data.text_data());
            case ITEM -> readItemHologram(name, location, data.item_data());
            case BLOCK -> readBlockHologram(name, location, data.block_data());
        };

        applyDisplayData(result, data.display_data());
        result.setWorldName(hologram.world_name());
        result.setVisibilityDistance(hologram.visibility_distance());
        result.setVisibility(hologram.visibility());
        result.setLinkedNpcName(hologram.linked_npc_name());
        loadTraits(result, hologram.traits());

        return result;
    }

    private static TextHologramData readTextHologram(String name, Location location, JsonTextHologramData text) {
        TextHologramData hologram = new TextHologramData(name, location);
        hologram.setText(text.text());
        hologram.setBackground(text.background_color());
        hologram.setTextAlignment(text.text_alignment());
        hologram.setTextShadow(text.text_shadow());
        hologram.setSeeThrough(text.see_through());
        hologram.setTextUpdateInterval(text.text_update_interval());

        if (text.line_width() != null && text.line_width() > 0) {
            hologram.setLineWidth(text.line_width());
        }
        if (text.text_opacity() != null) {
            hologram.setTextOpacity(text.text_opacity().byteValue());
        }

        return hologram;
    }

    private static ItemHologramData readItemHologram(String name, Location location, JsonItemHologramData item) {
        byte[] bytes = Base64.getDecoder().decode(item.item());
        return new ItemHologramData(name, location).setItemStack(ItemStack.deserializeBytes(bytes));
    }

    private static BlockHologramData readBlockHologram(String name, Location location, JsonBlockHologramData block) {
        BlockHologramData hologram = new BlockHologramData(name, location);
        String blockData = block.block_material();

        try {
            hologram.setBlockData(Bukkit.createBlockData(blockData));
        } catch (RuntimeException e) {
            // Older files store a material name instead of a block state.
            Material material = Material.getMaterial(blockData.toUpperCase(Locale.ROOT));
            hologram.setBlock(material != null ? material : BlockHologramData.DEFAULT_BLOCK);
        }

        return hologram;
    }

    private static void applyDisplayData(DisplayHologramData hologram, JsonDisplayHologramData display) {
        JsonVec3f scale = display.scale();
        JsonVec3f translation = display.translation();

        hologram.setBillboard(display.billboard());
        hologram.setScale(new Vector3f(scale.x(), scale.y(), scale.z()));
        hologram.setTranslation(new Vector3f(translation.x(), translation.y(), translation.z()));
        hologram.setShadowRadius(display.shadow_radius());
        hologram.setShadowStrength(display.shadow_strength());

        JsonBrightness brightness = display.brightness();
        if (brightness != null && brightness.sky_light() != null) {
            hologram.setBrightness(new Display.Brightness(brightness.block_light(), brightness.sky_light()));
        }
        if (display.glowing_color() != null) {
            hologram.setGlowingColor(display.glowing_color());
        }
        if (display.interpolation_duration() != null) {
            hologram.setInterpolationDuration(display.interpolation_duration());
        }
    }

    private static void loadTraits(HologramData hologram, List<String> traitNames) {
        FancyHolograms api = FancyHolograms.get();
        for (String name : traitNames) {
            HologramTraitRegistry.TraitInfo traitInfo = api.getTraitRegistry().getTrait(name);
            if (traitInfo == null) {
                hologram.getTraitTrait().preserveUnavailableTrait(name);
                api.getFancyLogger().warn("Trait " + name + " on hologram " + hologram.getName()
                        + " is unavailable. Its configuration will be preserved.");
                continue;
            }

            try {
                HologramTrait trait = traitInfo.clazz().getConstructor().newInstance();
                hologram.addTrait(trait);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                hologram.getTraitTrait().preserveUnavailableTrait(name);
                api.getFancyLogger().error(
                        "Failed to instantiate trait " + name + " on hologram " + hologram.getName(),
                        ThrowableProperty.of(e)
                );
            }
        }
    }
}
