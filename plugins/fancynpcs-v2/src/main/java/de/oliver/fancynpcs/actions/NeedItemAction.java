package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class NeedItemAction extends PlayerNpcAction {

    public NeedItemAction() {
        super("need_item", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 2);
        boolean invertCheck = args[0].startsWith("!");
        Material material = material(invertCheck ? args[0].substring(1) : args[0]);
        int amount = args.length == 2 ? positiveInt(args[1]) : 1;

        return (context, player) -> {
            boolean hasItem = player.getInventory().contains(material, amount);

            if (invertCheck) {
                checkCondition(context, player, !hasItem);
                return;
            }

            if (!hasItem) {
                FancyNpcsPlugin.get().getTranslator().translate("action_missing_item")
                        .replace("item", material.name())
                        .replace("amount", String.valueOf(amount))
                        .send(player);
                context.fail();
            }
        };
    }
}
