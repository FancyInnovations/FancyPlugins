package de.oliver.fancynpcs.utils;

import de.oliver.fancynpcs.api.NpcAttribute;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class AttributeValues {

    public static final String HAND_PLACEHOLDER = "@hand";

    private AttributeValues() {
    }

    /**
     * Replaces '@hand' with the type of the item in the sender's main hand (e.g. 'chest').
     * The input is returned unchanged if the attribute does not accept the held item type.
     */
    public static String resolveHand(@NotNull CommandSender sender, @NotNull NpcAttribute attribute, @NotNull String value) {
        if (!value.equalsIgnoreCase(HAND_PLACEHOLDER) || !(sender instanceof Player player)) {
            return value;
        }

        String heldType = player.getInventory().getItemInMainHand().getType().key().value();
        return attribute.getPossibleValues().contains(heldType) ? heldType : value;
    }

    /**
     * @return whether '@hand' can currently be used by the sender as a value for the attribute
     */
    public static boolean canUseHand(@NotNull CommandSender sender, @NotNull NpcAttribute attribute) {
        return !resolveHand(sender, attribute, HAND_PLACEHOLDER).equals(HAND_PLACEHOLDER);
    }
}
