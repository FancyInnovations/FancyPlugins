package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;
import org.lushplugins.chatcolorhandler.paper.PaperColor;

import java.time.Duration;
import java.util.function.BiConsumer;

public class TitleAction extends PlayerNpcAction {

    public TitleAction() {
        super("title", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] fields = fields(value);
        require(
                fields.length >= 1 && fields.length <= 3 && !fields[0].isBlank(),
                "Expected a title and optional subtitle and times"
        );

        String title = fields[0];
        String subtitle = fields.length >= 2 ? fields[1] : "";

        String[] times = fields.length == 3 ? arguments(fields[2], 3, 3) : new String[]{"0.5", "3.5", "1"};
        Duration fadeIn = time(times[0]);
        Duration stay = time(times[1]);
        Duration fadeOut = time(times[2]);

        return (context, player) -> {
            Component titleText = PaperColor.handler().translate(title, player);
            Component subtitleText = PaperColor.handler().translate(subtitle, player);
            Title.Times titleTimes = Title.Times.times(fadeIn, stay, fadeOut);

            player.showTitle(Title.title(titleText, subtitleText, titleTimes));
        };
    }

    private Duration time(String value) {
        double seconds = number(value);
        require(seconds >= 0 && seconds <= Long.MAX_VALUE / 1000D, "Invalid title duration");

        return Duration.ofMillis(Math.round(seconds * 1000));
    }
}
