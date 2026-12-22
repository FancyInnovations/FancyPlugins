package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.function.BiConsumer;

public class GiveItemAction extends PlayerNpcAction {

    public GiveItemAction() {
        super("give_item", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 2);
        Material material = material(args[0]);
        int amount = args.length == 2 ? positiveInt(args[1]) : 1;

        return (context, player) -> {
            ItemStack item = new ItemStack(material, amount);

            player.getInventory().addItem(item).values().forEach(overflow -> {
                int maxStackSize = overflow.getMaxStackSize();
                for (int left = overflow.getAmount(); left > 0; left -= maxStackSize) {
                    player.getWorld().dropItemNaturally(player.getLocation(), overflow.asQuantity(Math.min(left, maxStackSize)));
                }
            });
        };
    }
}
