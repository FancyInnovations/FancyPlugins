package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.actions.NpcAction;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.jetbrains.annotations.NotNull;

public class WaitAction extends NpcAction {

    public WaitAction() {
        super("wait", true);
    }

    /**
     * Executes the "wait" action for an NPC.
     *
     * @param value The value representing the time to wait in seconds.
     */
    @Override
    public void execute(@NotNull ActionExecutionContext context, String value) {
        if (value == null || value.isEmpty()) {
            return;
        }

        int time;
        try {
            time = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            FancyNpcsPlugin.get().getFancyLogger().warn("Invalid time value for wait action: " + value);
            context.fail();
            return;
        }

        try {
            Thread.sleep(time * 1000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            context.fail();
        }
    }
}
