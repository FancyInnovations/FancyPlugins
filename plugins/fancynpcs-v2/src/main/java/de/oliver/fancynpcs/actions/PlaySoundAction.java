package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.lushplugins.chatcolorhandler.common.parser.Parsers;
import org.lushplugins.chatcolorhandler.paper.PaperColor;

import java.util.function.BiConsumer;

public class PlaySoundAction extends PlayerNpcAction {

    public PlaySoundAction() {
        super("play_sound", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 4);
        float volume = args.length >= 2 ? (float) number(args[1]) : 1.0F;
        float pitch = args.length >= 3 ? (float) number(args[2]) : 1.0F;
        require(Float.isFinite(volume) && volume >= 0, "Invalid sound volume");
        require(Float.isFinite(pitch) && pitch >= 0, "Invalid sound pitch");

        SoundCategory category = args.length == 4 ? enumValue(SoundCategory.class, args[3]) : SoundCategory.MASTER;

        return (context, player) -> {
            String sound = PaperColor.handler().translateRaw(args[0], player, Parsers::placeholder);

            player.playSound(player.getLocation(), sound, category, volume, pitch);
        };
    }
}
