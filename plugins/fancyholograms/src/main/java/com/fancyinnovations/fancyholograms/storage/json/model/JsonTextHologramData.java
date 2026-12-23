package com.fancyinnovations.fancyholograms.storage.json.model;

import org.bukkit.entity.TextDisplay;

import java.util.List;

public record JsonTextHologramData(
        List<String> text,
        Boolean text_shadow,
        Boolean see_through,
        TextDisplay.TextAlignment text_alignment,
        Integer text_update_interval,
        String background_color,
        Integer text_opacity,
        Integer line_width
) {
}
