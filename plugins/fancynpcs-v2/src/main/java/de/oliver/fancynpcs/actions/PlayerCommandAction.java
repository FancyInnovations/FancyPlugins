package de.oliver.fancynpcs.actions;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.entity.Player;
import org.lushplugins.chatcolorhandler.common.parser.Parsers;
import org.lushplugins.chatcolorhandler.paper.PaperColor;

import java.util.function.BiConsumer;

/**
 * Represents a player command action that can be executed when triggered by an NPC interaction.
 */
public class PlayerCommandAction extends PlayerNpcAction {

    public PlayerCommandAction() {
        super("player_command", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        require(value != null && !value.isBlank(), "Expected a command");

        return (context, player) -> {
            String command = PaperColor.handler().translateRaw(value, player, Parsers::placeholder);

            if (command.split(" ", 2)[0].equalsIgnoreCase("server")) {
                String[] args = command.split(" ");
                require(args.length >= 2, "Expected a server name");

                ByteArrayDataOutput out = ByteStreams.newDataOutput();
                out.writeUTF("Connect");
                out.writeUTF(args[1]);

                player.sendPluginMessage(FancyNpcsPlugin.get().getPlugin(), "BungeeCord", out.toByteArray());
                return;
            }

            player.chat("/" + command);
        };
    }
}
