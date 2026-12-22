package de.oliver.fancynpcs.api.actions.executor;

import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.actions.ActionTrigger;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ActionExecutor {

    private static final Map<String, Set<ActionExecutionContext>> runningContexts = new HashMap<>();

    public static void execute(ActionTrigger trigger, Npc npc, Player player) {
        String key = getKey(trigger, npc, player);
        ActionExecutionContext context = new ActionExecutionContext(trigger, npc, player.getUniqueId());

        if (!register(key, context)) {
            return;
        }

        try {
            FancyNpcsPlugin.get().newThread("FancyNpcs-ActionExecutor", () -> run(key, context)).start();
        } catch (RuntimeException e) {
            unregister(key, context);
            throw e;
        }
    }

    private static synchronized boolean register(String key, ActionExecutionContext context) {
        Set<ActionExecutionContext> running = runningContexts.computeIfAbsent(key, ignored -> new HashSet<>());

        if (running.stream().anyMatch(ActionExecutionContext::shouldBlockUntilDone)) {
            return false;
        }

        running.add(context);
        return true;
    }

    private static synchronized void unregister(String key, ActionExecutionContext context) {
        Set<ActionExecutionContext> running = runningContexts.get(key);

        if (running != null) {
            running.remove(context);

            if (running.isEmpty()) {
                runningContexts.remove(key);
            }
        }
    }

    public static synchronized void cancelForPlayer(UUID player) {
        runningContexts.values().stream()
                .flatMap(Set::stream)
                .filter(context -> player.equals(context.getPlayerUUID()))
                .forEach(ActionExecutionContext::cancel);
    }

    public static synchronized void cancelForNpc(Npc npc) {
        runningContexts.values().stream()
                .flatMap(Set::stream)
                .filter(context -> context.getNpc() == npc)
                .forEach(ActionExecutionContext::cancel);
    }

    public static synchronized void cancelAll() {
        runningContexts.values().stream()
                .flatMap(Set::stream)
                .forEach(ActionExecutionContext::cancel);
    }

    private static void run(String key, ActionExecutionContext context) {
        context.setExecutionThread(Thread.currentThread());

        try {
            while (context.hasNext()) {
                if (context.getPlayer() == null) {
                    context.fail();
                    break;
                }

                context.runNext();
            }
        } finally {
            context.terminate();
            context.setExecutionThread(null);
            unregister(key, context);
        }
    }

    private static String getKey(ActionTrigger trigger, Npc npc, Player player) {
        return trigger.name() + "_" + npc.getData().getId() + "_" + player.getUniqueId();
    }
}
