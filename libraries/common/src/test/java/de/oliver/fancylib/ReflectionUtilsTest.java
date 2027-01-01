package de.oliver.fancylib;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

public class ReflectionUtilsTest {

    interface BaseTrait {
        default String defaultTraitMethod() {
            return "base-trait";
        }
    }

    interface ExtendedTrait extends BaseTrait {
        default String extendedTraitMethod(int count) {
            return "extended-" + count;
        }
    }

    static class FakeEntity implements ExtendedTrait {
        private static final String STATIC_TAG = "entity-static";
        private String inheritedField = "initial";

        public Object getBukkitEntity() {
            return "base-bukkit-entity";
        }

        protected String protectedHelper() {
            return "protected-from-base";
        }

        String packagePrivateHelper() {
            return "package-private-from-base";
        }

        private String privateHelper() {
            return "private-from-base";
        }

        public String describe() {
            return "describe-0";
        }

        public String describe(String label) {
            return "describe-1:" + label;
        }

        public String describe(String label, int id) {
            return "describe-2:" + label + "#" + id;
        }
    }

    static class FakeMob extends FakeEntity {
        public String mobOnly() {
            return "mob-only";
        }
    }

    static class FakePig extends FakeMob {
        private String pigSecret() {
            return "oink";
        }
    }

    static class FakeServerPlayer extends FakeEntity {
        @Override
        public String getBukkitEntity() {
            return "player-bukkit-entity";
        }

        @Override
        public String describe(String label) {
            return "player-describe:" + label;
        }
    }

    @Test
    public void testGetMethodDirectDeclaredPublic() throws Exception {
        FakeServerPlayer player = new FakeServerPlayer();

        Method method = ReflectionUtils.getMethod(player, "getBukkitEntity");

        assertNotNull(method);
        assertEquals(FakeServerPlayer.class, method.getDeclaringClass());
        assertEquals("player-bukkit-entity", method.invoke(player));
    }

    @Test
    public void testGetMethodDirectDeclaredPrivate() throws Exception {
        FakePig pig = new FakePig();

        Method method = ReflectionUtils.getMethod(pig, "pigSecret");

        assertNotNull(method);
        assertEquals(FakePig.class, method.getDeclaringClass());
        assertEquals("oink", method.invoke(pig));
    }

    @Test
    public void testGetMethodInheritedPublic() throws Exception {
        FakePig pig = new FakePig();

        Method method = ReflectionUtils.getMethod(pig, "getBukkitEntity");

        assertNotNull(method);
        assertEquals(FakeEntity.class, method.getDeclaringClass());
        assertEquals("base-bukkit-entity", method.invoke(pig));
    }

    @Test
    public void testGetMethodInheritedProtectedPackagePrivateAndPrivate() throws Exception {
        FakePig pig = new FakePig();

        Method protectedMethod = ReflectionUtils.getMethod(pig, "protectedHelper");
        assertNotNull(protectedMethod);
        assertEquals(FakeEntity.class, protectedMethod.getDeclaringClass());
        assertEquals("protected-from-base", protectedMethod.invoke(pig));

        Method packagePrivateMethod = ReflectionUtils.getMethod(pig, "packagePrivateHelper");
        assertNotNull(packagePrivateMethod);
        assertEquals(FakeEntity.class, packagePrivateMethod.getDeclaringClass());
        assertEquals("package-private-from-base", packagePrivateMethod.invoke(pig));

        Method privateMethod = ReflectionUtils.getMethod(pig, "privateHelper");
        assertNotNull(privateMethod);
        assertEquals(FakeEntity.class, privateMethod.getDeclaringClass());
        assertEquals("private-from-base", privateMethod.invoke(pig));
    }

    @Test
    public void testGetMethodOverriddenSubclassWins() throws Exception {
        FakeServerPlayer player = new FakeServerPlayer();

        Method method = ReflectionUtils.getMethod(player, "describe", String.class);

        assertNotNull(method);
        assertEquals(FakeServerPlayer.class, method.getDeclaringClass());
        assertEquals("player-describe:hero", method.invoke(player, "hero"));
    }

    @Test
    public void testGetMethodInheritedInterfaceDefault() throws Exception {
        FakePig pig = new FakePig();

        Method baseDefault = ReflectionUtils.getMethod(pig, "defaultTraitMethod");
        assertNotNull(baseDefault);
        assertEquals("base-trait", baseDefault.invoke(pig));

        Method extendedDefault = ReflectionUtils.getMethod(pig, "extendedTraitMethod", int.class);
        assertNotNull(extendedDefault);
        assertEquals("extended-7", extendedDefault.invoke(pig, 7));
    }

    @Test
    public void testGetMethodParameterizedOverloads() throws Exception {
        FakePig pig = new FakePig();

        Method zeroArg = ReflectionUtils.getMethod(pig, "describe");
        assertNotNull(zeroArg);
        assertEquals("describe-0", zeroArg.invoke(pig));

        Method oneArg = ReflectionUtils.getMethod(pig, "describe", String.class);
        assertNotNull(oneArg);
        assertEquals("describe-1:pig", oneArg.invoke(pig, "pig"));

        Method twoArg = ReflectionUtils.getMethod(pig, "describe", String.class, int.class);
        assertNotNull(twoArg);
        assertEquals("describe-2:pig#42", twoArg.invoke(pig, "pig", 42));

        Method wrongParamType = ReflectionUtils.getMethod(pig, "describe", double.class);
        assertNull(wrongParamType);
    }

    @Test
    public void testGetMethodMissingAndNullInputsReturnNull() throws Exception {
        FakePig pig = new FakePig();

        assertNull(ReflectionUtils.getMethod(pig, "doesNotExist"));
        assertNull(ReflectionUtils.getMethod(pig, "doesNotExist", String.class));
        assertNull(ReflectionUtils.getMethod(null, "getBukkitEntity"));
        assertNull(ReflectionUtils.getMethod(pig, null));

        Method nullVarargs = ReflectionUtils.getMethod(pig, "getBukkitEntity", (Class<?>[]) null);
        assertNotNull(nullVarargs);
        assertEquals("base-bukkit-entity", nullVarargs.invoke(pig));
    }

    @Test
    public void testGetMethodInheritedPrivateFromNonNestmateIsMadeAccessible() throws Exception {
        NonNestmateChild child = new NonNestmateChild();

        Method privateMethod = ReflectionUtils.getMethod(child, "secretFromBase");

        assertNotNull(privateMethod);
        assertEquals(NonNestmateBase.class, privateMethod.getDeclaringClass());
        assertEquals("non-nestmate-secret", privateMethod.invoke(child));
    }

    @Test
    public void testFieldHelpersResolveInheritedFields() {
        FakePig pig = new FakePig();

        assertEquals("initial", ReflectionUtils.getValue(pig, "inheritedField"));

        ReflectionUtils.setValue(pig, "inheritedField", "updated");
        assertEquals("updated", ReflectionUtils.getValue(pig, "inheritedField"));

        assertEquals("entity-static", ReflectionUtils.getStaticValue(FakePig.class, "STATIC_TAG"));
    }
}

class NonNestmateBase {
    private String secretFromBase() {
        return "non-nestmate-secret";
    }
}

class NonNestmateChild extends NonNestmateBase {
}
