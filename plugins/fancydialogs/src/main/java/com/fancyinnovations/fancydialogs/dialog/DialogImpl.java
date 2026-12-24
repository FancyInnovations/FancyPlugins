package com.fancyinnovations.fancydialogs.dialog;

import com.fancyinnovations.fancydialogs.FancyDialogsPlugin;
import com.fancyinnovations.fancydialogs.api.Dialog;
import com.fancyinnovations.fancydialogs.api.data.DialogBodyData;
import com.fancyinnovations.fancydialogs.api.data.DialogBodyItem;
import com.fancyinnovations.fancydialogs.api.data.DialogButton;
import com.fancyinnovations.fancydialogs.api.data.DialogData;
import com.fancyinnovations.fancydialogs.api.data.inputs.DialogCheckbox;
import com.fancyinnovations.fancydialogs.api.data.inputs.DialogInput;
import com.fancyinnovations.fancydialogs.api.data.inputs.DialogSelect;
import com.fancyinnovations.fancydialogs.api.data.inputs.DialogTextField;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import de.oliver.fancysitula.api.dialogs.FS_CommonDialogData;
import de.oliver.fancysitula.api.dialogs.FS_Dialog;
import de.oliver.fancysitula.api.dialogs.FS_DialogAction;
import de.oliver.fancysitula.api.dialogs.actions.*;
import de.oliver.fancysitula.api.dialogs.body.FS_DialogBody;
import de.oliver.fancysitula.api.dialogs.body.FS_DialogItemBody;
import de.oliver.fancysitula.api.dialogs.body.FS_DialogTextBody;
import de.oliver.fancysitula.api.dialogs.inputs.*;
import de.oliver.fancysitula.api.dialogs.types.FS_MultiActionDialog;
import de.oliver.fancysitula.api.dialogs.types.FS_NoticeDialog;
import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.factories.FancySitula;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lushplugins.chatcolorhandler.common.parser.Parsers;
import org.lushplugins.chatcolorhandler.paper.PaperColor;

import java.util.*;

public class DialogImpl extends Dialog {

    public static final String CLOSE_ACTION_ID = "fancydialogs_dialog_action--close";

    public DialogImpl(String id, DialogData data) {
        super(id, data);
    }

    /**
     * Replaces argument placeholders ({arg:0}, {arg:1}, etc.) in the given text.
     */
    private String replaceArgs(String text, String[] args) {
        if (args == null || args.length == 0 || text == null) {
            return text;
        }
        String result = text;
        for (int i = 0; i < args.length; i++) {
            result = result.replace("{arg:" + i + "}", args[i] != null ? args[i] : "");
        }
        return result;
    }

    private boolean checkPerm(Player player, String perm) {
        if (perm == null) {
            return true;
        }
        if (!perm.equals("") && !player.hasPermission(perm)) {
            return false;
        }
        return true;
    }

    private boolean checkRequirements(Player player, Map<String, String> requirements) {
        if (requirements == null) {
            return true;
        }
        if (requirements.get("type") == null) {
            return true;
        }
        if (requirements.get("type").equals("permission")) {
            return checkPerm(player, requirements.get("permission"));
        }
        if (requirements.get("type").equals("stringMatch")) {
            if (requirements.get("input") == null || requirements.get("output") == null) {
                return true;
            }
            return PaperColor.handler().translateRaw(requirements.get("input"), player, Parsers::placeholder).equals(PaperColor.handler().translateRaw(requirements.get("output"), player, Parsers::placeholder));
        }
        return true;
    }

    /**
     * Builds the item body for the given item.
     *
     * @return the item body, or null if the item is invalid
     */
    private @Nullable FS_DialogItemBody buildItemBody(Player player, DialogBodyItem itemData, @Nullable FS_DialogTextBody description, String[] args) {
        if (itemData.item() == null || itemData.item().isBlank()) {
            FancyDialogsPlugin.get().getFancyLogger().warn("Missing item in body of dialog " + id);
            return null;
        }

        String itemString = replaceArgs(itemData.item(), args);
        PaperColor colorHandler = PaperColor.handler();
        itemString = colorHandler.parsers().parseString(itemString, player, new Parsers(colorHandler).placeholder());

        ItemStack item;
        try {
            item = Bukkit.getItemFactory().createItemStack(itemString);
        } catch (IllegalArgumentException e) {
            FancyDialogsPlugin.get().getFancyLogger().warn("Invalid item '" + itemString + "' in body of dialog " + id, ThrowableProperty.of(e));
            return null;
        }

        // Minecraft does not allow empty items (e.g. air) in dialogs
        if (item.isEmpty()) {
            FancyDialogsPlugin.get().getFancyLogger().warn("Empty item '" + itemString + "' in body of dialog " + id);
            return null;
        }

        return new FS_DialogItemBody(
                item,
                description,
                itemData.showDecorations() == null || itemData.showDecorations(),
                itemData.showTooltip() == null || itemData.showTooltip(),
                (itemData.width() == null || itemData.width() <= 0 || itemData.width() > 256)
                        ? 16 : itemData.width(),
                (itemData.height() == null || itemData.height() <= 0 || itemData.height() > 256)
                        ? 16 : itemData.height()
        );
    }

    private FS_Dialog buildForPlayer(Player player, String[] args) {
        List<FS_DialogBody> body = new ArrayList<>();
        for (DialogBodyData bodyData : data.body()) {

            int textWidth = (bodyData.width() != null && bodyData.width() > 0)
                    ? bodyData.width()
                    : 200;

            FS_DialogTextBody fsDialogTextBody = null;
            if (bodyData.text() != null) {
                String bodyText = replaceArgs(bodyData.text(), args);
                fsDialogTextBody = new FS_DialogTextBody(
                        PaperColor.handler().translateRaw(bodyText, player, Parsers::placeholder),
                        textWidth
                );
            }

            if (bodyData.item() != null) {
                FS_DialogItemBody fsDialogItemBody = buildItemBody(player, bodyData.item(), fsDialogTextBody, args);
                if (fsDialogItemBody != null) {
                    body.add(fsDialogItemBody);
                    continue;
                }
            }

            // Also used as fallback if the item is invalid
            if (fsDialogTextBody != null) {
                body.add(fsDialogTextBody);
            }
        }

        List<FS_DialogInput> inputs = new ArrayList<>();
        if (data.inputs() != null) {
            for (DialogInput input : data.inputs().all()) {
                if (!checkRequirements(player, input.getRequirements())) {
                    continue;
                }
                FS_DialogInputControl control = null;
                if (input instanceof DialogTextField textField) {
                    String label = replaceArgs(textField.getLabel(), args);
                    String placeholder = replaceArgs(textField.getPlaceholder(), args);
                    control = new FS_DialogTextInput(
                            (textField.getWidth() == null || (textField.getWidth() <= 0 || textField.getWidth() >= 1024))
                                    ? 200 : textField.getWidth(),
                            PaperColor.handler().translateRaw(label, player, Parsers::placeholder),
                            !label.isEmpty(),
                            PaperColor.handler().translateRaw(placeholder, player, Parsers::placeholder),
                            textField.getMaxLength(),
                            textField.getMaxLines() > 0 ?
                                    new FS_DialogTextInput.MultilineOptions(textField.getMaxLines(), null) :
                                    null
                    );
                } else if (input instanceof DialogSelect select) {
                    List<FS_DialogSingleOptionInput.Entry> entries = new ArrayList<>();
                    for (DialogSelect.Entry entry : select.getOptions()) {
                        entries.add(
                                new FS_DialogSingleOptionInput.Entry(
                                        PaperColor.handler().translateRaw(replaceArgs(entry.value(), args), player, Parsers::placeholder),
                                        PaperColor.handler().translateRaw(replaceArgs(entry.display(), args), player, Parsers::placeholder),
                                        entry.initial()
                                )
                        );
                    }
                    String selectLabel = replaceArgs(select.getLabel(), args);
                    control = new FS_DialogSingleOptionInput(
                            (select.getWidth() == null || (select.getWidth() <= 0 || select.getWidth() >= 1024))
                                    ? 200 : select.getWidth(),
                            entries,
                            PaperColor.handler().translateRaw(selectLabel, player, Parsers::placeholder),
                            !selectLabel.isEmpty()
                    );
                } else if (input instanceof DialogCheckbox checkbox) {
                    String checkboxLabel = replaceArgs(input.getLabel(), args);
                    control = new FS_DialogBooleanInput(checkboxLabel, checkbox.isInitial(), "true", "false");
                }

                if (control == null) {
                    throw new IllegalArgumentException("Unsupported input type: " + input.getClass().getSimpleName());
                }

                FS_DialogInput fsDialogInput = new FS_DialogInput(input.getKey(), control);
                inputs.add(fsDialogInput);
            }
        }

        List<FS_DialogActionButton> actions = new ArrayList<>();
        for (DialogButton button : data.buttons()) {
            FS_DialogActionButtonAction buttonAction;
            if (!checkRequirements(player, button.requirements())) {
                continue;
            }

            if (button.actions().size() == 1 &&
                    button.actions().getFirst().name().equals("copy_to_clipboard")) {
                String clipboardData = replaceArgs(button.actions().getFirst().data(), args);
                String text = PaperColor.handler().translateRaw(
                        clipboardData,
                        player,
                        Parsers::placeholder
                );
                buttonAction = new FS_DialogCopyToClipboardAction(text);
            } else {
                // Build payload with dialog_id, button_id, and all args
                Map<String, String> payload = new HashMap<>();
                payload.put("dialog_id", id);
                payload.put("button_id", button.id());
                if (args != null) {
                    for (int i = 0; i < args.length; i++) {
                        payload.put("arg:" + i, args[i] != null ? args[i] : "");
                    }
                }
                buttonAction = new FS_DialogCustomAction(
                        "fancydialogs_dialog_action",
                        payload
                );
            }

            String buttonLabel = replaceArgs(button.label(), args);
            String buttonTooltip = replaceArgs(button.tooltip(), args);

            FS_DialogActionButton fsDialogActionButton = new FS_DialogActionButton(
                    new FS_CommonButtonData(
                            PaperColor.handler().translateRaw(buttonLabel, player, Parsers::placeholder),
                            PaperColor.handler().translateRaw(buttonTooltip, player, Parsers::placeholder),
                            (button.width() == null || (button.width() <= 0 || button.width() >= 1024))
                                    ? 150 : button.width()
                    ),
                    buttonAction
            );
            actions.add(fsDialogActionButton);
        }

        FS_DialogActionButton exitAction = null;
        if (data.exitAction() != null && checkRequirements(player, data.exitAction().requirements())) {
            FS_DialogActionButtonAction buttonAction;
            if (data.exitAction().actions().size() == 1 &&
                    data.exitAction().actions().getFirst().name().equals("copy_to_clipboard")) {
                String clipboardData = replaceArgs(data.exitAction().actions().getFirst().data(), args);
                String text = PaperColor.handler().translateRaw(
                        clipboardData,
                        player,
                        Parsers::placeholder
                );
                buttonAction = new FS_DialogCopyToClipboardAction(text);
            } else {
                // Build payload with dialog_id, button_id, and all args
                Map<String, String> payload = new HashMap<>();
                payload.put("dialog_id", id);
                payload.put("button_id", data.exitAction().id());
                if (args != null) {
                    for (int i = 0; i < args.length; i++) {
                        payload.put("arg:" + i, args[i] != null ? args[i] : "");
                    }
                }
                buttonAction = new FS_DialogCustomAction(
                        "fancydialogs_dialog_action",
                        payload
                );
            }

            String buttonLabel = replaceArgs(data.exitAction().label(), args);
            String buttonTooltip = replaceArgs(data.exitAction().tooltip(), args);
            exitAction = new FS_DialogActionButton(
                    new FS_CommonButtonData(
                            PaperColor.handler().translateRaw(buttonLabel, player, Parsers::placeholder),
                            PaperColor.handler().translateRaw(buttonTooltip, player, Parsers::placeholder),
                            (data.exitAction().width() == null || (data.exitAction().width() <= 0 || data.exitAction().width() >= 1024))
                                    ? 150 : data.exitAction().width()
                    ),
                    buttonAction
            );
        }

        String title = replaceArgs(data.title(), args);
        String translatedTitle = PaperColor.handler().translateRaw(title, player, Parsers::placeholder);

        FS_DialogAction afterAction = switch (data.afterActionOrDefault()) {
            case CLOSE -> FS_DialogAction.CLOSE;
            case NONE -> FS_DialogAction.NONE;
            case WAIT_FOR_RESPONSE -> FS_DialogAction.WAIT_FOR_RESPONSE;
        };

        if (actions.isEmpty()) {
            return new FS_NoticeDialog(
                    new FS_CommonDialogData(
                            translatedTitle,
                            translatedTitle,
                            data.canCloseWithEscape(),
                            false,
                            afterAction,
                            body,
                            inputs
                    ),
                    new FS_DialogActionButton(
                            new FS_CommonButtonData(
                                    "Close",
                                    null,
                                    150 // default button width
                            ),
                            new FS_DialogCustomAction(
                                    afterAction == FS_DialogAction.CLOSE ? "fancydialogs_dialog_action--none" : CLOSE_ACTION_ID,
                                    Map.of("dialog_id", id))
                    )
            );
        }

        return new FS_MultiActionDialog(
                new FS_CommonDialogData(
                        translatedTitle,
                        translatedTitle,
                        data.canCloseWithEscape(),
                        false,
                        afterAction,
                        body,
                        inputs
                ),
                actions, // actions
                exitAction,
                (data.columns() == null || data.columns() <= 0) ? 2 : data.columns()
        );
    }

    @Override
    public void open(Player player) {
        open(player, new String[0]);
    }

    @Override
    public void open(Player player, String... args) {
        FancySitula.PACKET_FACTORY
                .createShowDialogPacket(buildForPlayer(player, args))
                .send(new FS_RealPlayer(player));

        addViewer(player);

        FancyDialogsPlugin.get().getFancyLogger().debug("Opened dialog " + id + " for player " + player.getName());
    }

    @Override
    public void close(Player player) {
        FancySitula.PACKET_FACTORY
                .createClearDialogPacket()
                .send(new FS_RealPlayer(player));

        removeViewer(player);

        FancyDialogsPlugin.get().getFancyLogger().debug("Closed dialog " + id + " for player " + player.getName());
    }

    @Override
    public boolean isOpenedFor(UUID uuid) {
        if (uuid == null) {
            return false;
        }

        if (!viewers.containsKey(uuid)) {
            return false;
        }

        int closeTimeout = FancyDialogsPlugin.get().getFancyDialogsConfig().getCloseTimeout();
        if (closeTimeout <= 0) {
            return true; // no timeout
        }

        long openedAt = viewers.get(uuid);
        long now = System.currentTimeMillis();
        if (now - openedAt > closeTimeout) {
            viewers.remove(uuid);
            return false;
        }

        return true;
    }

}
