package de.oliver.plugintests.utils;

public class Delay {

    public static void delay(Runnable runnable) {
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting to run the test", e);
        }

        runnable.run();
    }

}
