package com.fancyinnovations.fancydialogs.api.data;
import org.jetbrains.annotations.Nullable;

/**
 * A single element in the body of a dialog.
 *
 * @param text  the text to display, or the description next to the item if an item is set
 * @param width the width of the text, or null for the default width (200)
 * @param item  the item to display, or null for a text-only element
 */
public record DialogBodyData(
        @Nullable String text,
        @Nullable Integer width,
        @Nullable DialogBodyItem item
) {
    public DialogBodyData(String text) {
        this(text, null, null);
    }

    public DialogBodyData(String text, @Nullable Integer width) {
        this(text, width, null);
    }
}
