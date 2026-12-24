package com.fancyinnovations.fancydialogs.actions.defaultActions;

import com.fancyinnovations.fancydialogs.api.Dialog;
import com.fancyinnovations.fancydialogs.api.DialogAction;
import org.bukkit.entity.Player;

public class CloseDialogDialogAction implements DialogAction {

    public static final CloseDialogDialogAction INSTANCE = new CloseDialogDialogAction();

    private CloseDialogDialogAction() {
    }

    @Override
    public void execute(Player player, Dialog dialog, String data) {
        dialog.close(player);
    }

}
