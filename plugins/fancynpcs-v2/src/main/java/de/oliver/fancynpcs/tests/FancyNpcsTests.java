package de.oliver.fancynpcs.tests;

import de.oliver.fancynpcs.tests.api.ChatColorHandlerTest;
import de.oliver.fancynpcs.tests.api.CreateNpcTest;
import de.oliver.fancynpcs.tests.commands.*;
import de.oliver.fancynpcs.tests.skins.SkinManagerTest;
import de.oliver.plugintests.FPTestSuite;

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
    }

    @Override
    public FancyNpcsTests addTest(Class<?> testClass) {
        super.addTest(testClass);
        return this;
    }
}
