package de.oliver.plugintests;

import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FPTestSuite {

    private static final Logger logger = Logger.getLogger(FPTestSuite.class.getName());

    private final List<FPTestClass> tests = new ArrayList<>();

    public FPTestSuite addTest(Class<?> testClass) {
        tests.add(FPTestClass.fromClass(testClass));
        return this;
    }

    public boolean runAllTests(Player player) {
        for (FPTestClass test : tests) {
            try {
                if (!test.runTests(player)) {
                    return false;
                }
            } catch (Exception | LinkageError e) {
                logger.log(Level.WARNING, "Failed to run tests for " + test.testClass().getName(), e);
                return false;
            }
        }
        return true;
    }

    public int getTestCount() {
        return tests.stream().mapToInt(test -> test.testMethods().size()).sum();
    }

    public int getEnabledTestCount() {
        int count = 0;
        for (FPTestClass test : tests) {
            for (Method method : test.testMethods()) {
                if (!method.getAnnotation(FPTest.class).skip()) {
                    count++;
                }
            }
        }
        return count;
    }
}
