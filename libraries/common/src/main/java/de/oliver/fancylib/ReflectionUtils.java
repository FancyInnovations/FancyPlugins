package de.oliver.fancylib;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class ReflectionUtils {

    private static Field findField(Class<?> clazz, String name) throws NoSuchFieldException {
        Class<?> current = clazz;
        while (current != null) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(clazz.getName() + "." + name);
    }

    public static Object getValue(Object instance, String name) {
        Object result = null;

        try {
            Field field = findField(instance.getClass(), name);

            field.setAccessible(true);
            result = field.get(instance);
            field.setAccessible(false);

        } catch (Exception e) {
            e.printStackTrace();
        }

        return result;
    }

    public static Object getStaticValue(Class clazz, String name) {
        Object result = null;

        try {
            Field field = findField(clazz, name);

            field.setAccessible(true);
            result = field.get(clazz);
            field.setAccessible(false);

        } catch (Exception e) {
            e.printStackTrace();
        }

        return result;
    }

    public static void setValue(Object instance, String name, Object value) {
        try {
            Field field = findField(instance.getClass(), name);

            field.setAccessible(true);
            field.set(instance, value);
            field.setAccessible(false);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Finds a no-argument method with the given name on the instance's class,
     * walking up its superclass hierarchy and falling back to public interface methods.
     *
     * @param instance   the target object
     * @param methodName the name of the method to locate
     * @return the matching {@link Method}, or {@code null} if not found
     */
    public static Method getMethod(Object instance, String methodName) {
        return getMethod(instance, methodName, new Class<?>[0]);
    }

    /**
     * Finds a method with the given name and parameter types on the instance's class,
     * walking up its superclass hierarchy and falling back to public interface methods.
     *
     * @param instance       the target object
     * @param methodName     the name of the method to locate
     * @param parameterTypes the parameter types of the method
     * @return the matching {@link Method}, or {@code null} if not found
     */
    public static Method getMethod(Object instance, String methodName, Class<?>... parameterTypes) {
        if (instance == null || methodName == null) {
            return null;
        }

        Class<?>[] resolvedParams = parameterTypes != null ? parameterTypes : new Class<?>[0];

        try {
            Class<?> current = instance.getClass();
            while (current != null) {
                try {
                    Method method = current.getDeclaredMethod(methodName, resolvedParams);
                    method.trySetAccessible();
                    return method;
                } catch (NoSuchMethodException ignored) {
                    current = current.getSuperclass();
                }
            }

            // Fall back to public methods inherited from interfaces (e.g. default methods)
            Method method = instance.getClass().getMethod(methodName, resolvedParams);
            method.trySetAccessible();
            return method;
        } catch (NoSuchMethodException ignored) {
            return null;
        } catch (Exception e) {
            e.printStackTrace();
        }

        return null;
    }

}
