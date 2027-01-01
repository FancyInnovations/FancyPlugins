package com.fancyinnovations.fancynpcsmodel.fancynpcshook;

import org.bukkit.entity.Entity;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.*;

public class CustomModelAttributeTest {

    private static Entity createDummyBukkitEntity() {
        return (Entity) Proxy.newProxyInstance(
                Entity.class.getClassLoader(),
                new Class<?>[]{Entity.class},
                (proxy, method, args) -> {
                    if ("toString".equals(method.getName())) {
                        return "DummyBukkitEntity";
                    }
                    if ("hashCode".equals(method.getName())) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(method.getName())) {
                        return proxy == args[0];
                    }
                    return null;
                }
        );
    }

    static class FakeNmsEntity {
        private final Entity bukkitEntity;

        FakeNmsEntity(Entity bukkitEntity) {
            this.bukkitEntity = bukkitEntity;
        }

        public Entity getBukkitEntity() {
            return bukkitEntity;
        }
    }

    static class FakeNmsMob extends FakeNmsEntity {
        FakeNmsMob(Entity bukkitEntity) {
            super(bukkitEntity);
        }
    }

    static class FakeNmsPig extends FakeNmsMob {
        FakeNmsPig(Entity bukkitEntity) {
            super(bukkitEntity);
        }
    }

    static class FakeNmsServerPlayer extends FakeNmsEntity {
        private final Entity playerBukkitEntity;

        FakeNmsServerPlayer(Entity baseEntity, Entity playerBukkitEntity) {
            super(baseEntity);
            this.playerBukkitEntity = playerBukkitEntity;
        }

        @Override
        public Entity getBukkitEntity() {
            return playerBukkitEntity;
        }
    }

    static class FakeBrokenNmsObject {
        // Intentionally has no getBukkitEntity() method
    }

    static class FakeWrongReturnTypeNmsObject {
        public String getBukkitEntity() {
            return "not-a-bukkit-entity";
        }
    }

    static class FakeThrowingNmsObject {
        public Entity getBukkitEntity() {
            throw new IllegalStateException("boom");
        }
    }

    @Test
    public void testGetBukkitEntityWithInheritedMethodOnPigSubclass() {
        Entity expected = createDummyBukkitEntity();
        FakeNmsPig fakePig = new FakeNmsPig(expected);

        Entity actual = CustomModelAttribute.getBukkitEntity(fakePig, "shop_b");

        assertSame(expected, actual);
    }

    @Test
    public void testGetBukkitEntityWithOverriddenMethodOnPlayerSubclass() {
        Entity base = createDummyBukkitEntity();
        Entity playerEntity = createDummyBukkitEntity();
        FakeNmsServerPlayer fakePlayer = new FakeNmsServerPlayer(base, playerEntity);

        Entity actual = CustomModelAttribute.getBukkitEntity(fakePlayer, "player_npc");

        assertSame(playerEntity, actual);
    }

    @Test
    public void testGetBukkitEntityWithMissingMethodReturnsNullWithoutNpe() {
        FakeBrokenNmsObject broken = new FakeBrokenNmsObject();

        Entity actual = assertDoesNotThrow(() -> CustomModelAttribute.getBukkitEntity(broken, "shop_b"));

        assertNull(actual);
    }

    @Test
    public void testGetBukkitEntityWithNullNmsEntityReturnsNull() {
        Entity actual = assertDoesNotThrow(() -> CustomModelAttribute.getBukkitEntity(null, "shop_b"));

        assertNull(actual);
    }

    @Test
    public void testGetBukkitEntityWithNonEntityReturnValueReturnsNull() {
        FakeWrongReturnTypeNmsObject wrongType = new FakeWrongReturnTypeNmsObject();

        Entity actual = assertDoesNotThrow(() -> CustomModelAttribute.getBukkitEntity(wrongType, "shop_b"));

        assertNull(actual);
    }

    @Test
    public void testGetBukkitEntityWhenInvocationThrowsReturnsNull() {
        FakeThrowingNmsObject throwing = new FakeThrowingNmsObject();

        Entity actual = assertDoesNotThrow(() -> CustomModelAttribute.getBukkitEntity(throwing, "shop_b"));

        assertNull(actual);
    }
}
