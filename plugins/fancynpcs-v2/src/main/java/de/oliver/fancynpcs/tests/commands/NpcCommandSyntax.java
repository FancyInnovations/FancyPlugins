package de.oliver.fancynpcs.tests.commands;

import de.oliver.fancynpcs.FancyNpcs;

final class NpcCommandSyntax {

    private NpcCommandSyntax() {
    }

    // Both command frameworks expose the same in-game test suite.
    static String edit(String npc, String property) {
        return FancyNpcs.USE_LAMP_COMMANDS_FEATURE_FLAG.isEnabled()
                ? "npc edit " + npc + " " + property
                : "npc " + property + " " + npc;
    }
}
