package com.fancyinnovations.fancyholograms.storage.json.model;

public record JsonDataUnion(
        JsonHologramData hologram_data,
        JsonDisplayHologramData display_data,

        JsonTextHologramData text_data,
        JsonItemHologramData item_data,
        JsonBlockHologramData block_data,

        JsonTemplateData template_data // only present in hologram templates
) {

    public JsonDataUnion(
            JsonHologramData hologram_data,
            JsonDisplayHologramData display_data,
            JsonTextHologramData text_data,
            JsonItemHologramData item_data,
            JsonBlockHologramData block_data
    ) {
        this(hologram_data, display_data, text_data, item_data, block_data, null);
    }
}
