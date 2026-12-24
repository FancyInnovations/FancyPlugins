package com.fancyinnovations.fancydialogs.api.data;

import com.fancyinnovations.fancydialogs.api.data.inputs.DialogInputs;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public record DialogData(
        @NotNull String id,
        @NotNull String title,
        boolean canCloseWithEscape,
        @NotNull List<DialogBodyData> body,
        @Nullable DialogInputs inputs,
        @NotNull List<DialogButton> buttons,
        @Nullable DialogButton exitAction,
        @Nullable Integer columns,
        @Nullable DialogAfterAction afterAction
) {

    public DialogData(
            @NotNull String id,
            @NotNull String title,
            boolean canCloseWithEscape,
            @NotNull List<DialogBodyData> body,
            @Nullable DialogInputs inputs,
            @NotNull List<DialogButton> buttons,
            @Nullable DialogButton exitAction,
            @Nullable Integer columns
    ) {
        this(id, title, canCloseWithEscape, body, inputs, buttons, exitAction, columns, null);
    }

    public @NotNull DialogAfterAction afterActionOrDefault() {
        return afterAction != null ? afterAction : DialogAfterAction.CLOSE;
    }

    public DialogButton getButtonById(@NotNull String buttonId) {
        for (DialogButton button : buttons) {
            if (button.id().equals(buttonId)) {
                return button;
            }
        }

        if (exitAction != null && exitAction.id().equals(buttonId)) {
            return exitAction;
        }

        return null;
    }

}
