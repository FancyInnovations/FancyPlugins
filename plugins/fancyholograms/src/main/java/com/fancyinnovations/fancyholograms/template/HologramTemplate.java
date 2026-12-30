package com.fancyinnovations.fancyholograms.template;

import com.fancyinnovations.fancyholograms.api.data.DisplayHologramData;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.data.property.Visibility;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import com.fancyinnovations.fancyholograms.storage.json.JsonAdapter;
import com.fancyinnovations.fancyholograms.storage.json.model.*;
import com.google.gson.JsonElement;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A reusable hologram configuration, which is not bound to a hologram name, world, position or NPC.
 */
public final class HologramTemplate {

    private final String id;
    private final JsonDataUnion data;

    private HologramTemplate(String id, JsonDataUnion data) {
        this.id = id;
        this.data = data;
    }

    /**
     * Creates a template from hologram data. Everything that is specific to a single hologram is removed
     * and missing properties are replaced with their default values.
     *
     * @throws IllegalArgumentException if the data can not be used to create a hologram
     */
    public static HologramTemplate of(@NotNull String id, @Nullable JsonDataUnion data) {
        if (data == null || data.hologram_data() == null) {
            throw new IllegalArgumentException("'hologram_data' is missing");
        }

        HologramType type = data.hologram_data().type();
        if (type == null) {
            throw new IllegalArgumentException("'hologram_data.type' must be TEXT, ITEM or BLOCK");
        }

        HologramTemplate template = new HologramTemplate(id, new JsonDataUnion(
                normalize(data.hologram_data()),
                normalize(data.display_data(), type),
                type == HologramType.TEXT ? normalize(data.text_data()) : null,
                type == HologramType.ITEM ? data.item_data() : null,
                type == HologramType.BLOCK ? data.block_data() : null,
                normalize(data.template_data())
        ));

        if (type == HologramType.ITEM && (data.item_data() == null || data.item_data().item() == null)) {
            throw new IllegalArgumentException("'item_data.item' is missing");
        }
        if (type == HologramType.BLOCK && (data.block_data() == null || data.block_data().block_material() == null)) {
            throw new IllegalArgumentException("'block_data.block_material' is missing");
        }

        template.createPreview(); // fails for invalid values, e.g. malformed colors or items
        return template;
    }

    private static JsonHologramData normalize(JsonHologramData data) {
        JsonLocation location = data.location();

        return new JsonHologramData(
                null,
                data.type(),
                new JsonLocation(
                        null,
                        null,
                        null,
                        null,
                        location == null ? 0f : orDefault(location.yaw(), 0f),
                        location == null ? 0f : orDefault(location.pitch(), 0f)
                ),
                null,
                orDefault(data.visibility_distance(), HologramData.DEFAULT_VISIBILITY_DISTANCE),
                orDefault(data.visibility(), HologramData.DEFAULT_VISIBILITY),
                null,
                withoutNulls(data.traits())
        );
    }

    private static JsonDisplayHologramData normalize(JsonDisplayHologramData data, HologramType type) {
        if (data == null) {
            data = new JsonDisplayHologramData(null, null, null, null, null, null, null, null);
        }

        JsonBrightness brightness = data.brightness();

        return new JsonDisplayHologramData(
                normalize(data.scale(), 1f),
                normalize(data.translation(), 0f),
                orDefault(data.shadow_radius(), DisplayHologramData.DEFAULT_SHADOW_RADIUS),
                orDefault(data.shadow_strength(), DisplayHologramData.DEFAULT_SHADOW_STRENGTH),
                brightness == null ? null : new JsonBrightness(
                        orDefault(brightness.block_light(), 0),
                        orDefault(brightness.sky_light(), 0)
                ),
                orDefault(data.billboard(), type == HologramType.TEXT ? DisplayHologramData.DEFAULT_BILLBOARD : Display.Billboard.FIXED),
                orDefault(data.glowing_color(), DisplayHologramData.DEFAULT_GLOWING_COLOR),
                data.interpolation_duration()
        );
    }

    private static JsonVec3f normalize(JsonVec3f vector, float defaultValue) {
        if (vector == null) {
            return new JsonVec3f(defaultValue, defaultValue, defaultValue);
        }

        return new JsonVec3f(
                orDefault(vector.x(), defaultValue),
                orDefault(vector.y(), defaultValue),
                orDefault(vector.z(), defaultValue)
        );
    }

    private static JsonTextHologramData normalize(JsonTextHologramData data) {
        if (data == null || data.text() == null) {
            throw new IllegalArgumentException("'text_data.text' is missing");
        }

        return new JsonTextHologramData(
                withoutNulls(data.text()),
                orDefault(data.text_shadow(), TextHologramData.DEFAULT_TEXT_SHADOW_STATE),
                orDefault(data.see_through(), TextHologramData.DEFAULT_SEE_THROUGH),
                orDefault(data.text_alignment(), TextHologramData.DEFAULT_TEXT_ALIGNMENT),
                orDefault(data.text_update_interval(), TextHologramData.DEFAULT_TEXT_UPDATE_INTERVAL),
                data.background_color(),
                orDefault(data.text_opacity(), Byte.toUnsignedInt(TextHologramData.DEFAULT_TEXT_OPACITY)),
                data.line_width() != null && data.line_width() > 0 ? data.line_width() : TextHologramData.DEFAULT_LINE_WIDTH
        );
    }

    private static @Nullable JsonTemplateData normalize(JsonTemplateData data) {
        if (data == null) {
            return null;
        }

        return new JsonTemplateData(
                data.description(),
                withoutNulls(data.instructions()),
                data.trait_data() == null ? Map.of() : Map.copyOf(data.trait_data())
        );
    }

    /**
     * Copies the list. Trailing commas in manually edited files are read as {@code null} elements.
     */
    private static List<String> withoutNulls(List<String> list) {
        return list == null ? List.of() : list.stream().filter(Objects::nonNull).toList();
    }

    private static <T> T orDefault(T value, T defaultValue) {
        return value != null ? value : defaultValue;
    }

    /**
     * Creates the data for a new hologram. The data is independent of this template.
     * Traits are not included, use {@link HologramTemplateService#attachTraits} once the hologram exists.
     *
     * @param name     the name of the new hologram
     * @param location the position of the new hologram, the rotation is determined by the template
     */
    public HologramData createHologramData(@NotNull String name, @NotNull Location location) {
        return createHologramData(name, location, data.hologram_data().visibility());
    }

    /**
     * Creates data that can be used to inspect the template, but not to create a hologram.
     */
    public HologramData createPreview() {
        return createHologramData(id, new Location(null, 0, 0, 0), getVisibility());
    }

    private HologramData createHologramData(String name, Location location, Visibility visibility) {
        JsonHologramData hologramData = data.hologram_data();
        JsonTextHologramData textData = data.text_data();
        String world = location.getWorld() == null ? "" : location.getWorld().getName();

        return JsonAdapter.fromJson(new JsonDataUnion(
                new JsonHologramData(
                        name,
                        hologramData.type(),
                        new JsonLocation(
                                world,
                                location.getX(),
                                location.getY(),
                                location.getZ(),
                                hologramData.location().yaw(),
                                hologramData.location().pitch()
                        ),
                        world,
                        hologramData.visibility_distance(),
                        visibility,
                        null,
                        List.of()
                ),
                data.display_data(),
                textData == null ? null : new JsonTextHologramData(
                        new ArrayList<>(textData.text()), // the lines of a hologram are modified in place
                        textData.text_shadow(),
                        textData.see_through(),
                        textData.text_alignment(),
                        textData.text_update_interval(),
                        textData.background_color(),
                        textData.text_opacity(),
                        textData.line_width()
                ),
                data.item_data(),
                data.block_data()
        ));
    }

    public @NotNull String getId() {
        return id;
    }

    public @NotNull HologramType getType() {
        return data.hologram_data().type();
    }

    public @NotNull Visibility getVisibility() {
        return data.hologram_data().visibility();
    }

    public @NotNull String getDescription() {
        JsonTemplateData templateData = data.template_data();
        return templateData == null || templateData.description() == null ? "" : templateData.description();
    }

    /**
     * @return what has to be configured after creating a hologram from this template
     */
    public @NotNull List<String> getInstructions() {
        return data.template_data() == null ? List.of() : data.template_data().instructions();
    }

    public @NotNull List<String> getTraits() {
        return data.hologram_data().traits();
    }

    /**
     * @return the preconfigured configuration of a trait, or null if the trait should use its default configuration
     */
    public @Nullable JsonElement getTraitConfiguration(@NotNull String traitName) {
        return data.template_data() == null ? null : data.template_data().trait_data().get(traitName);
    }

    JsonDataUnion toJson() {
        return data;
    }
}
