package de.oliver.plugintests;

import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * FPTestClass is a record that encapsulates information about a test class and its associated test methods.
 * This class supports running tests annotated with {@link FPTest}.
 *
 * @param testClass   the test class to run tests for (must be annotated with {@link FPTest})
 * @param beforeEach  the method annotated with {@link FPBeforeEach} to run before each test
 * @param afterEach   the method annotated with {@link FPAfterEach} to run after each test
 * @param testMethods the list of test methods annotated with {@link FPTest}
 */
public record FPTestClass(
        Class<?> testClass,
        Method beforeEach,
        Method afterEach,
        List<Method> testMethods
) {

    private static final Logger logger = Logger.getLogger(FPTestClass.class.getName());

    /**
     * Creates an instance of FPTestClass by inspecting the provided test class for methods annotated
     * with FPTest, FPBeforeEach, and FPAfterEach annotations.
     * These methods are used to define the setup, teardown, and test methods for the class.
     *
     * @param testClass the class to be inspected for annotated methods
     * @return an instance of FPTestClass containing the test class and its annotated methods
     */
    public static FPTestClass fromClass(Class<?> testClass) {
        Method beforeEach = null;
        Method afterEach = null;
        List<Method> testMethods = new ArrayList<>();

        for (Method method : testClass.getDeclaredMethods()) {
            if (method.isAnnotationPresent(FPTest.class)) {
                if (method.getParameterCount() != 1) continue;
                if (method.getParameterTypes()[0] != Player.class) continue;

                testMethods.add(method);
                continue;
            }

            if (method.isAnnotationPresent(FPBeforeEach.class)) {
                if (method.getParameterCount() != 1) continue;
                if (method.getParameterTypes()[0] != Player.class) continue;

                beforeEach = method;
                continue;
            }

            if (method.isAnnotationPresent(FPAfterEach.class)) {
                if (method.getParameterCount() != 1) continue;
                if (method.getParameterTypes()[0] != Player.class) continue;

                afterEach = method;
            }
        }

        return new FPTestClass(testClass, beforeEach, afterEach, testMethods);
    }

    /**
     * Runs the test methods belonging to the test class, performing any necessary setup and teardown operations.
     *
     * @param player The player context to pass to the test methods.
     * @return true if all tests completed successfully, false if any test failed or an unexpected exception occurred.
     */
    public boolean runTests(Player player) {
        logger.info("Running tests for " + testClass.getSimpleName());
        player.sendMessage(MiniMessage.miniMessage().deserialize("<green>Running tests for " + testClass.getSimpleName()));

        for (Method testMethod : testMethods) {
            Object testClassObj;
            try {
                testClassObj = testClass.getDeclaredConstructor().newInstance();
            } catch (Exception e) {
                logger.warning("Failed to create test class instance: " + e.getMessage());
                return false;
            }

            FPTest fpTest = testMethod.getAnnotation(FPTest.class);
            if (fpTest.skip()) {
                logger.info("Skipping test " + displayName(testMethod));
                player.sendMessage(MiniMessage.miniMessage().deserialize("<gold>Skipping test " + displayName(testMethod)));
                continue;
            }

            long testStart = System.currentTimeMillis();

            Throwable failure = runTest(testClassObj, testMethod, player);
            if (failure != null) {
                String message = "Test " + displayName(testMethod) + " failed: " + failure.getMessage();
                logger.log(Level.WARNING, message, failure);
                player.sendMessage(MiniMessage.miniMessage().deserialize("<red>" + message));
                return false;
            }

            long testEnd = System.currentTimeMillis();
            logger.info("Test " + displayName(testMethod) + " took " + (testEnd - testStart) + "ms");
            player.sendMessage(MiniMessage.miniMessage().deserialize("<green>Test " + displayName(testMethod) + " took " + (testEnd - testStart) + "ms"));
        }

        return true;
    }

    private Throwable runTest(Object instance, Method method, Player player) {
        Throwable failure = invoke(beforeEach, instance, player);
        if (failure == null) {
            failure = invoke(method, instance, player);
        }

        Throwable cleanupFailure = invoke(afterEach, instance, player);
        if (failure == null) {
            return cleanupFailure;
        }
        if (cleanupFailure != null && cleanupFailure != failure) {
            failure.addSuppressed(cleanupFailure);
        }
        return failure;
    }

    private Throwable invoke(Method method, Object instance, Player player) {
        if (method == null) {
            return null;
        }
        try {
            method.invoke(instance, player);
            return null;
        } catch (InvocationTargetException e) {
            return e.getCause();
        } catch (ReflectiveOperationException | IllegalArgumentException e) {
            return e;
        }
    }

    /**
     * Generates a display name for a given test method, incorporating annotation details if present.
     *
     * @param m the method for which to generate the display name
     * @return a display name that includes the test class and method name, and optionally the value of the FPTest annotation's name attribute if the annotation is present
     */
    public String displayName(Method m) {
        if (!m.isAnnotationPresent(FPTest.class)) {
            return testClass.getSimpleName() + "#" + m.getName();
        }

        FPTest fpTest = m.getAnnotation(FPTest.class);
        return testClass.getSimpleName() + "#" + m.getName() + " (" + fpTest.name() + ")";
    }

}
