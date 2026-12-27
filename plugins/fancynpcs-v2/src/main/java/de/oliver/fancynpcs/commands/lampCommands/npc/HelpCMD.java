package de.oliver.fancynpcs.commands.lampCommands.npc;

import de.oliver.fancylib.translations.message.MultiMessage;
import de.oliver.fancynpcs.commands.lampCommands.FancyContext;
import de.oliver.fancynpcs.commands.lampCommands.suggestions.HelpPageSuggestion;
import org.bukkit.command.CommandSender;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Default;
import revxrsal.commands.annotation.SuggestWith;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public final class HelpCMD extends FancyContext {
    public static final HelpCMD INSTANCE = new HelpCMD();
    private static final int PAGE_SIZE = 6;

    private HelpCMD() {
    }

    private MultiMessage contents() {
        return (MultiMessage) translator.translate("lamp_npc_help_contents");
    }

    public int pageCount() {
        return contents().getPages(PAGE_SIZE);
    }

    @Command("npc help")
    @CommandPermission("fancynpcs.command.npc")
    public void onHelp(
            final BukkitCommandActor actor,
            final @SuggestWith(HelpPageSuggestion.class) @Default("1") int page
    ) {
        final CommandSender sender = actor.sender();
        final MultiMessage contents = contents();
        final int maxPage = contents.getPages(PAGE_SIZE);
        final int finalPage = Math.clamp(page, 1, maxPage);

        translator.translate("npc_help_page_header").replace("page", String.valueOf(finalPage)).replace("max_page", String.valueOf(maxPage)).send(sender);
        contents.page(finalPage, PAGE_SIZE).send(sender);
        translator.translate("lamp_npc_help_page_footer").replace("page", String.valueOf(finalPage)).replace("max_page", String.valueOf(maxPage)).send(sender);
    }
}
