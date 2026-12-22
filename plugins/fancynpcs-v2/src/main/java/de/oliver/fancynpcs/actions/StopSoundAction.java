package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class StopSoundAction extends PlayerNpcAction {

    public StopSoundAction() {
        super("stop_sound", false);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 0, 2);
        String sound = args.length == 0 ? "all" : args[0];
        SoundCategory category = args.length == 2 ? enumValue(SoundCategory.class, args[1]) : null;

        return (context, player) -> {
            if (sound.equalsIgnoreCase("all")) {
                if (category == null) {
                    player.stopAllSounds();
                } else {
                    player.stopSound(category);
                }
            } else if (category == null) {
                player.stopSound(sound);
            } else {
                player.stopSound(sound, category);
            }
        };
    }
}
