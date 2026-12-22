package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.entity.Player;
import org.lushplugins.chatcolorhandler.paper.PaperColor;

import java.util.function.BiConsumer;

public class ActionBarAction extends PlayerNpcAction {

    public ActionBarAction() {
        super("action_bar", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        require(value != null && !value.isBlank(), "Expected a message");

        return (context, player) -> player.sendActionBar(PaperColor.handler().translate(value, player));
    }
}
