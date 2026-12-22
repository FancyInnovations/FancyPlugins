package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.function.BiConsumer;

public class TakeItemAction extends PlayerNpcAction {

    public TakeItemAction() {
        super("take_item", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 2);
        Material material = material(args[0]);
        int amount = args.length == 2 ? positiveInt(args[1]) : 1;

        return (context, player) -> {
            ItemStack[] contents = player.getInventory().getStorageContents();

            // Check the full amount before removing any items.
            long available = 0;
            for (ItemStack item : contents) {
                if (item != null && item.getType() == material) {
                    available += item.getAmount();
                }
            }

            if (available < amount) {
                FancyNpcsPlugin.get().getTranslator().translate("action_missing_item")
                        .replace("item", material.name())
                        .replace("amount", String.valueOf(amount))
                        .send(player);

                context.fail();
                return;
            }

            int remaining = amount;
            for (int i = 0; i < contents.length && remaining > 0; i++) {
                ItemStack item = contents[i];
                if (item == null || item.getType() != material) {
                    continue;
                }

                int taken = Math.min(remaining, item.getAmount());
                remaining -= taken;

                if (taken == item.getAmount()) {
                    contents[i] = null;
                } else {
                    item.setAmount(item.getAmount() - taken);
                }
            }

            player.getInventory().setStorageContents(contents);
        };
    }
}
