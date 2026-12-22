package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.NpcAction;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;

public class StopAction extends NpcAction {

    public StopAction() {
        super("stop", false);
    }

    @Override
    public void execute(ActionExecutionContext context, String value) {
        context.terminate();
    }
}
