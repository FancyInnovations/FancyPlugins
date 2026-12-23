package com.fancyinnovations.fancydialogs.api.data;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An item displayed in the body of a dialog.
 *
 * @param item            the item in the Minecraft item format, e.g. {@code minecraft:diamond_sword[enchantments={sharpness:5}]}
 * @param showDecorations whether to show decorations like the durability bar, or null for the default (true)
 * @param showTooltip     whether to show the item tooltip on hover, or null for the default (true)
 * @param width           the width of the element (1-256), or null for the default (16)
 * @param height          the height of the element (1-256), or null for the default (16)
 */
public record DialogBodyItem(
        @NotNull String item,
        @Nullable Boolean showDecorations,
        @Nullable Boolean showTooltip,
        @Nullable Integer width,
        @Nullable Integer height
) {
    public DialogBodyItem(@NotNull String item) {
        this(item, null, null, null, null);
    }
}
