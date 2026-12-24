package com.fancyinnovations.fancydialogs.listener;

import com.fancyinnovations.fancydialogs.FancyDialogsPlugin;
import com.fancyinnovations.fancydialogs.api.Dialog;
import com.fancyinnovations.fancydialogs.api.DialogAction;
import com.fancyinnovations.fancydialogs.api.data.DialogAfterAction;
import com.fancyinnovations.fancydialogs.api.data.DialogButton;
import com.fancyinnovations.fancydialogs.api.events.DialogButtonClickedEvent;
import com.fancyinnovations.fancydialogs.config.FDFeatureFlags;
import com.fancyinnovations.fancydialogs.dialog.DialogImpl;
import com.fancyinnovations.fancydialogs.quickactions.QuickActionsLauncher;
import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ServerboundCustomClickActionPacket;
import de.oliver.fancysitula.api.packets.FS_ServerboundPacket;
import de.oliver.fancysitula.api.utils.FS_PacketListener;
import de.oliver.fancysitula.factories.FancySitula;
import org.bukkit.entity.Player;

import java.util.Map;

public class CustomClickActionPacketListener {

    private static CustomClickActionPacketListener INSTANCE;

    private final FS_PacketListener packetListener;

    public CustomClickActionPacketListener() {
        packetListener = FancySitula.PACKET_LISTENER_FACTORY.createPacketListener(FS_ServerboundPacket.Type.CUSTOM_CLICK_ACTION);
        packetListener.addListener(this::onPacketReceived);
    }

    public static CustomClickActionPacketListener get() {
        if (INSTANCE == null) {
            INSTANCE = new CustomClickActionPacketListener();
        }
        return INSTANCE;
    }

    private void onPacketReceived(FS_PacketListener.PacketReceivedEvent event) {
        if (!(event.packet() instanceof FS_ServerboundCustomClickActionPacket packet)) {
            return; // Ignore if the packet is not of the expected type
        }

        if (packet.getId().equals(QuickActionsLauncher.OPEN_MENU_ACTION)) {
            if (!FDFeatureFlags.DISABLE_QUICK_ACTIONS_DIALOG.isEnabled()) {
                event.player().getScheduler().run(FancyDialogsPlugin.get(), task ->
                        QuickActionsLauncher.openMenu(event.player()), null);
            }
            return;
        }

        if (!packet.getId().namespace().equals("fancysitula") && !packet.getId().namespace().equals("fancydialogs_dialog_action")) {
            return; // Ignore packets not related to FancyDialogs
        }

        packet.getPayload().forEach((key, value) -> {
            FancyDialogsPlugin.get().getFancyLogger().debug("Click action data Key: " + key + " value: " + value.toString());
        });

        String dialogId = packet.getPayload().get("dialog_id");
        String buttonId = packet.getPayload().get("button_id");

        if (packet.getId().value().equals(DialogImpl.CLOSE_ACTION_ID)) {
            closeDialog(event.player(), dialogId);
            return;
        }

        if (dialogId == null || buttonId == null) {
            return; // Missing necessary information
        }

        Dialog dialog = FancyDialogsPlugin.get().getDialogRegistry().get(dialogId);
        boolean keepsOpen = dialog != null && dialog.getData().afterActionOrDefault() != DialogAfterAction.CLOSE;
        if (keepsOpen && !dialog.isOpenedFor(event.player())) {
            dialog.close(event.player());
        }

        new DialogButtonClickedEvent(event.player(), dialogId, buttonId, packet.getPayload()).callEvent();

        if (dialogId.startsWith("confirmation_dialog_")) {
            return; // Ignore confirmation dialog actions, handled separately
        }

        if (dialog == null) {
            FancyDialogsPlugin.get().getFancyLogger().warn("Received action for unknown dialog: " + dialogId);
            return;
        }

        if (!dialog.isOpenedFor(event.player())) {
            FancyDialogsPlugin.get().getFancyLogger().warn("Received action for dialog: " + dialogId + " but it is not opened for player: " + event.player().getName());
            return;
        }

        DialogButton btn = dialog.getData().getButtonById(buttonId);
        if (btn == null) {
            FancyDialogsPlugin.get().getFancyLogger().warn("Received action for unknown button: " + buttonId + " in dialog: " + dialogId);
            return;
        }

        if (keepsOpen) {
            dialog.addViewer(event.player());
        }

        for (DialogButton.DialogAction btnAction : btn.actions()) {
            DialogAction action = FancyDialogsPlugin.get().getActionRegistry().getAction(btnAction.name());
            if (action == null) {
                FancyDialogsPlugin.get().getFancyLogger().warn("Received action for unknown action: " + btnAction.name() + " in button: " + buttonId);
                continue;
            }

            String data = btnAction.data() != null ? btnAction.data() : "";
            for (Map.Entry<String, String> entry : packet.getPayload().entrySet()) {
                data = data.replace("{" + entry.getKey() + "}", entry.getValue());
            }

            action.execute(event.player(), dialog, data);
        }
    }

    private void closeDialog(Player player, String dialogId) {
        Dialog dialog = dialogId != null ? FancyDialogsPlugin.get().getDialogRegistry().get(dialogId) : null;
        if (dialog != null) {
            dialog.close(player);
            return;
        }

        FancySitula.PACKET_FACTORY
                .createClearDialogPacket()
                .send(new FS_RealPlayer(player));
    }

    public FS_PacketListener getPacketListener() {
        return packetListener;
    }
}
