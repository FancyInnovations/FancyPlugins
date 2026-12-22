package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class SetGamemodeAction extends PlayerNpcAction {

    public SetGamemodeAction() {
        super("set_gamemode", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 1);
        GameMode gameMode = enumValue(GameMode.class, args[0]);

        return (context, player) -> {
            player.setGameMode(gameMode);

            if (player.getGameMode() != gameMode) {
                context.fail();
            }
        };
    }
}
