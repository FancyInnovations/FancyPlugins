package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.entity.Player;
import org.lushplugins.chatcolorhandler.common.parser.Parsers;
import org.lushplugins.chatcolorhandler.paper.PaperColor;

import java.util.List;
import java.util.function.BiConsumer;

public class NeedPlaceholderAction extends PlayerNpcAction {

    public NeedPlaceholderAction() {
        super("need_placeholder", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        require(value != null, "Expected a placeholder comparison");

        String[] args = value.trim().split("\\s+", 3);
        require(
                args.length == 3 && args[0].startsWith("%") && args[0].endsWith("%"),
                "Expected <placeholder> <operator> <expected>"
        );

        String placeholder = args[0];
        String operator = args[1];
        String expectedValue = args[2];
        require(List.of("==", "!=", ">", ">=", "<", "<=").contains(operator), "Invalid comparison operator");

        return (context, player) -> {
            String resolved = PaperColor.handler().translateRaw(placeholder, player, Parsers::placeholder);
            String expected = PaperColor.handler().translateRaw(expectedValue, player, Parsers::placeholder);

            if (resolved == null || resolved.equals(placeholder)
                    || expected == null || expected.matches("%[^%]+%")) {
                checkCondition(context, player, false);
                return;
            }

            boolean matches = switch (operator) {
                case "==" -> resolved.equals(expected);
                case "!=" -> !resolved.equals(expected);
                case ">" -> number(resolved) > number(expected);
                case ">=" -> number(resolved) >= number(expected);
                case "<" -> number(resolved) < number(expected);
                case "<=" -> number(resolved) <= number(expected);
                default -> false;
            };

            checkCondition(context, player, matches);
        };
    }
}
