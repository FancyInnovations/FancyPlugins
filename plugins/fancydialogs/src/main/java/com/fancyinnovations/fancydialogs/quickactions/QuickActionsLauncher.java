package com.fancyinnovations.fancydialogs.quickactions;

import com.fancyinnovations.fancydialogs.FancyDialogsPlugin;
import com.fancyinnovations.fancydialogs.api.Dialog;
import com.fancyinnovations.fancydialogs.config.FDFeatureFlags;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.DialogRegistryEntry;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.event.RegistryComposeEvent;
import io.papermc.paper.registry.event.RegistryEvents;
import io.papermc.paper.registry.keys.DialogKeys;
import io.papermc.paper.registry.keys.tags.DialogTagKeys;
import io.papermc.paper.tag.TagEntry;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.List;


public final class QuickActionsLauncher {

    public static final Key OPEN_MENU_ACTION = Key.key("fancydialogs", "open_quick_actions");

    private static final TypedKey<io.papermc.paper.dialog.Dialog> LAUNCHER_KEY = DialogKeys.create(Key.key("fancydialogs", "quick_actions_launcher"));

    private QuickActionsLauncher() {
    }

    public static void register(BootstrapContext context) {
        if (isDisabled(context)) {
            return;
        }

        context.getLifecycleManager().registerEventHandler(composeEvent().newHandler(event ->
                event.registry().register(LAUNCHER_KEY, QuickActionsLauncher::buildLauncher)
        ));

        context.getLifecycleManager().registerEventHandler(LifecycleEvents.TAGS.preFlatten(RegistryKey.DIALOG).newHandler(event ->
                event.registrar().addToTag(DialogTagKeys.QUICK_ACTIONS, List.of(TagEntry.valueEntry(LAUNCHER_KEY)))
        ));
    }

    public static void openMenu(Player player) {
        FancyDialogsPlugin plugin = FancyDialogsPlugin.get();
        if (FDFeatureFlags.DISABLE_QUICK_ACTIONS_DIALOG.isEnabled() || !player.hasPermission("fancydialogs.commands.quickactions")) {
            return;
        }

        String dialogID = plugin.getFancyDialogsConfig().getQuickActionsDialogID();
        Dialog dialog = plugin.getDialogRegistry().get(dialogID);
        if (dialog == null) {
            plugin.getFancyLogger().error("Quick Actions dialog with ID '" + dialogID + "' not found.");
            plugin.getTranslator().translate("dialog.not_found")
                    .withPrefix()
                    .replace("id", dialogID)
                    .send(player);
            return;
        }

        dialog.open(player);
    }

    private static void buildLauncher(DialogRegistryEntry.Builder builder) {
        ActionButton openMenuButton = ActionButton.builder(Component.text("Open menu"))
                .width(150)
                .action(DialogAction.customClick(OPEN_MENU_ACTION, null))
                .build();

        builder
                .base(DialogBase.builder(Component.translatable("menu.quick_actions.title"))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .build())
                .type(DialogType.multiAction(List.of(openMenuButton), null, 1));
    }

    @SuppressWarnings("removal")
    private static LifecycleEventType.Prioritizable<BootstrapContext, RegistryComposeEvent<io.papermc.paper.dialog.Dialog, DialogRegistryEntry.Builder>> composeEvent() {
        try {
            return RegistryEvents.compose(RegistryKey.DIALOG);
        } catch (NoSuchMethodError e) {
            return RegistryEvents.DIALOG.compose(); // Paper versions before 26.4
        }
    }

    private static boolean isDisabled(BootstrapContext context) {
        // The feature flags are loaded by the plugin instance, so the flag has to be read from the file here
        File file = context.getDataDirectory().resolve("featureFlags.yml").toFile();
        return YamlConfiguration.loadConfiguration(file)
                .getBoolean("feature-flags." + FDFeatureFlags.DISABLE_QUICK_ACTIONS_DIALOG.getName(), false);
    }
}
