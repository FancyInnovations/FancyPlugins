package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.actions.NpcAction;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;
import org.lushplugins.chatcolorhandler.common.parser.Parsers;
import org.lushplugins.chatcolorhandler.paper.PaperColor;

import java.util.concurrent.CompletableFuture;

/**
 * Represents a console command action that can be executed for an NPC.
 */
public class ConsoleCommandAction extends NpcAction {

    public ConsoleCommandAction() {
        super("console_command", true);
    }

    /**
     * Executes the console command action for an NPC.
     *
     * @param value The command string to be executed. The value can contain the placeholder "{player}" which will be replaced with the player's name.
     */
    @Override
    public void execute(@NotNull ActionExecutionContext context, String value) {
        if (value == null || value.isEmpty()) {
            return;
        }

        String command = value;
        if (context.getPlayer() != null) {
            command = value.replace("{player}", context.getPlayer().getName());
        }

        String finalCommand = PaperColor.handler().translateRaw(command, context.getPlayer(), Parsers::placeholder);

        CompletableFuture<Void> future = new CompletableFuture<>();
        context.await(future);

        FancyNpcsPlugin.get().getScheduler().runTask(null, () -> {
            if (context.hasFailed()) {
                future.cancel(false);
                return;
            }

            try {
                if (!Bukkit.dispatchCommand(Bukkit.getConsoleSender(), finalCommand)) {
                    context.fail();
                }

                future.complete(null);
            } catch (Exception e) {
                future.completeExceptionally(e);
            }
        });
    }
}
