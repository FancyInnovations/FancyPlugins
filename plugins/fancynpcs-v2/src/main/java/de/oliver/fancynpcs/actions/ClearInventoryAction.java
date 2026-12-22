package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.function.BiConsumer;

public class ClearInventoryAction extends PlayerNpcAction {

    public ClearInventoryAction() {
        super("clear_inventory", false);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 0, 1);
        Portion portion = args.length == 0 ? Portion.ALL : enumValue(Portion.class, args[0]);

        return (context, player) -> {
            PlayerInventory inventory = player.getInventory();

            switch (portion) {
                case ALL -> inventory.clear();
                case STORAGE -> inventory.setStorageContents(new ItemStack[inventory.getStorageContents().length]);
                case ARMOR -> inventory.setArmorContents(new ItemStack[4]);
                case OFFHAND -> inventory.setItemInOffHand(null);
            }
        };
    }

    private enum Portion {
        ALL,
        STORAGE,
        ARMOR,
        OFFHAND
    }
}
