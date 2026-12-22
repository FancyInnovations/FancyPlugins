package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;
import java.util.function.BiConsumer;

public class ApplyEffectAction extends PlayerNpcAction {

    public ApplyEffectAction() {
        super("apply_effect", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 2, 3);

        NamespacedKey key = NamespacedKey.fromString(args[0].toLowerCase(Locale.ROOT));
        PotionEffectType effect = key == null ? null : Registry.EFFECT.get(key);
        require(effect != null, "Invalid potion effect: " + args[0]);

        double seconds = positiveNumber(args[1]);
        require(seconds * 20 <= Integer.MAX_VALUE, "Effect duration is too long");

        int level = args.length == 3 ? positiveInt(args[2]) : 1;
        require(level <= 256, "Effect level must be at most 256");

        int ticks = (int) Math.max(1, Math.round(seconds * 20));

        return (context, player) -> player.addPotionEffect(new PotionEffect(effect, ticks, level - 1));
    }
}
