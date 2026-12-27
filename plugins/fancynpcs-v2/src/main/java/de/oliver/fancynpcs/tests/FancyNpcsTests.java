package de.oliver.fancynpcs.tests;

import de.oliver.fancynpcs.FancyNpcs;
import de.oliver.fancynpcs.commands.lampCommands.npc.SelectCMD;
import de.oliver.fancynpcs.tests.api.ChatColorHandlerTest;
import de.oliver.fancynpcs.tests.api.CreateNpcTest;
import de.oliver.fancynpcs.tests.commands.*;
import de.oliver.fancynpcs.tests.skins.SkinManagerTest;
import de.oliver.plugintests.FPTestSuite;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * FancyNpcsTests is a class responsible for managing and running test classes associated with NPC behavior.
 * It maintains a list of test classes and provides methods to add new test classes and run all registered tests.
 */
public class FancyNpcsTests extends FPTestSuite {

    public FancyNpcsTests() {
        // api tests
        addTest(CreateNpcTest.class);
        addTest(ChatColorHandlerTest.class);

        // skin tests
        addTest(SkinManagerTest.class);

        // command tests
        addTest(CreateCMDTest.class);
        addTest(TypeCMDTest.class);
        addTest(DisplayNameCMDTest.class);
        addTest(TurnToPlayerCMDTest.class);
        addTest(ActionCMDTest.class);
        if (FancyNpcs.USE_LAMP_COMMANDS_FEATURE_FLAG.isEnabled()) {
            addTest(LampCommandTest.class);
        }
    }

    @Override
    public boolean runAllTests(Player player) {
        if (!FancyNpcs.USE_LAMP_COMMANDS_FEATURE_FLAG.isEnabled()) {
            return super.runAllTests(player);
        }

        // Creating test NPCs changes the selection of the player running /fancynpcs run_tests.
        PersistentDataContainer data = player.getPersistentDataContainer();
        String previous = data.get(SelectCMD.SELECTED_NPC_KEY, PersistentDataType.STRING);
        try {
            return super.runAllTests(player);
        } finally {
            if (previous == null) {
                data.remove(SelectCMD.SELECTED_NPC_KEY);
            } else {
                data.set(SelectCMD.SELECTED_NPC_KEY, PersistentDataType.STRING, previous);
            }
        }
    }

    @Override
    public FancyNpcsTests addTest(Class<?> testClass) {
        super.addTest(testClass);
        return this;
    }
}
