package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class NeedPermissionAction extends PlayerNpcAction {

    public NeedPermissionAction() {
        super("need_permission", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 1);
        boolean invertCheck = args[0].startsWith("!");
        String permission = invertCheck ? args[0].substring(1) : args[0];
        require(!permission.isEmpty(), "Expected a permission");

        return (context, player) -> {
            boolean hasPermission = player.hasPermission(permission);

            if (invertCheck) {
                checkCondition(context, player, !hasPermission);
                return;
            }

            if (!hasPermission) {
                FancyNpcsPlugin.get().getTranslator().translate("action_missing_permissions").send(player);
                context.fail();
            }
        };
    }
}
