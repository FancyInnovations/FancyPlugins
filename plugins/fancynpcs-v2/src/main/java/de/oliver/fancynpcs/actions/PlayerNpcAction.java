package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.actions.NpcAction;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.BiConsumer;

public abstract class PlayerNpcAction extends NpcAction {

    protected PlayerNpcAction(String name, boolean requiresValue) {
        super(name, requiresValue);
    }

    /**
     * Parses and validates the action value. The returned action runs on the player's owning region.
     * Keep side effects in the returned action, since parsing is also used to validate command input.
     */
    protected abstract BiConsumer<ActionExecutionContext, Player> parse(String value);

    @Override
    public void validateValue(String value) {
        parse(value);
    }

    @Override
    public void execute(@NotNull ActionExecutionContext context, String value) {
        try {
            BiConsumer<ActionExecutionContext, Player> action = parse(value);

            Player player = context.getPlayer();
            if (player == null) {
                context.fail();
                return;
            }

            // A direct call from the player's region must not wait for another scheduled task.
            if (Bukkit.isOwnedByCurrentRegion(player)) {
                action.accept(context, player);
                return;
            }

            CompletableFuture<Void> future = new CompletableFuture<>();
            context.await(future);

            ScheduledTask scheduledTask = player.getScheduler().run(FancyNpcsPlugin.get().getPlugin(), task -> {
                if (context.hasFailed() || future.isCancelled()) {
                    future.cancel(false);
                    return;
                }

                try {
                    action.accept(context, player);
                    future.complete(null);
                } catch (Throwable throwable) {
                    future.completeExceptionally(throwable);
                }
            }, () -> future.completeExceptionally(new IllegalStateException("Player disconnected")));

            if (scheduledTask == null) {
                future.completeExceptionally(new IllegalStateException("Player disconnected"));
            }

            future.join();
        } catch (RuntimeException e) {
            if (context.hasFailed()) {
                return;
            }

            Throwable cause = e instanceof CompletionException && e.getCause() != null ? e.getCause() : e;
            FancyNpcsPlugin.get().getFancyLogger().warn("Failed to execute " + getName() + " action: " + cause.getMessage());
            context.fail();

            Player player = context.getPlayer();
            if (player != null) {
                FancyNpcsPlugin.get().getTranslator().translate("action_execution_failed")
                        .replace("action", getName())
                        .send(player);
            }
        }
    }

    protected static String[] arguments(String value, int min, int max) {
        String[] args = value == null || value.isBlank() ? new String[0] : value.trim().split("\\s+");

        if (args.length < min || args.length > max) {
            throw new IllegalArgumentException("Invalid number of arguments");
        }

        return args;
    }

    protected static String[] fields(String value) {
        if (value == null) {
            return new String[0];
        }

        return Arrays.stream(value.split("(?<!\\\\)\\|", -1))
                .map(field -> field.replace("\\|", "|").trim())
                .toArray(String[]::new);
    }

    protected static int positiveInt(String value) {
        int result = Integer.parseInt(value);

        if (result <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }

        return result;
    }

    protected static double number(String value) {
        double result = Double.parseDouble(value);

        if (!Double.isFinite(result)) {
            throw new IllegalArgumentException("Expected a finite number");
        }

        return result;
    }

    protected static double positiveNumber(String value) {
        double result = number(value);

        if (result <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }

        return result;
    }

    protected static Material material(String value) {
        Material material = Material.matchMaterial(value);

        if (material == null || !material.isItem()) {
            throw new IllegalArgumentException("Invalid item: " + value);
        }

        return material;
    }

    protected static <T extends Enum<T>> T enumValue(Class<T> type, String value) {
        return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
    }

    protected static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    protected void checkCondition(ActionExecutionContext context, Player player, boolean condition) {
        if (!condition) {
            FancyNpcsPlugin.get().getTranslator().translate("action_condition_failed")
                    .replace("action", getName())
                    .send(player);
            context.fail();
        }
    }

    protected static boolean experienceLevels(String[] args) {
        if (args.length < 2) {
            return false;
        }

        require(args[1].equalsIgnoreCase("points") || args[1].equalsIgnoreCase("levels"), "Expected points or levels");

        return args[1].equalsIgnoreCase("levels");
    }

    protected static boolean allViewers(String[] args, int index) {
        if (args.length <= index) {
            return false;
        }

        require(args[index].equalsIgnoreCase("player") || args[index].equalsIgnoreCase("all"), "Expected player or all");

        return args[index].equalsIgnoreCase("all");
    }

    protected static boolean bool(String value) {
        require(value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false"), "Expected true or false");

        return Boolean.parseBoolean(value);
    }
}
