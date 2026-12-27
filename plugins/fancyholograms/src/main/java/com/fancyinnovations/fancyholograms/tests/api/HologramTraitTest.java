package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.trait.HologramTrait;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitClass;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import com.fancyinnovations.fancyholograms.storage.json.JsonAdapter;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

import static de.oliver.plugintests.Expectable.expect;

public class HologramTraitTest {

    @FPTest(name = "Dynamic trait attachment loads and registers once, then detaches during an update")
    public void testDynamicTrait(Player player) {
        HologramRegistryImpl registry = new HologramRegistryImpl();
        HologramData data = new TextHologramData("TraitTest", player.getLocation()).setPersistent(false);
        registry.register(new HologramMock(data, () -> {}, () -> {}, () -> {}));
        RecordingTrait trait = new RecordingTrait();
        try {
            data.addTrait(trait);
            expect(trait.calls).toEqual(List.of("attach", "load", "register"));
            data.getTraitTrait().onModify();
            expect(data.getTraitTrait().isTraitAttached(RecordingTrait.class)).toBe(false);
        } finally {
            registry.clear();
        }
        expect(trait.calls).toEqual(List.of("attach", "load", "register", "unregister"));
    }

    @FPTest(name = "Failed dynamic registration releases resources and does not persist the trait")
    public void testRegistrationFailure(Player player) {
        HologramRegistryImpl registry = new HologramRegistryImpl();
        HologramData data = new TextHologramData("TraitTest", player.getLocation()).setPersistent(false);
        registry.register(new HologramMock(data, () -> {}, () -> {}, () -> {}));
        RecordingTrait trait = new RecordingTrait();
        trait.failRegistration = true;
        try {
            data.addTrait(trait);
            throw new AssertionError("Expected failed trait registration");
        } catch (IllegalStateException e) {
            expect(e.getMessage()).toEqual("Registration failed");
        } finally {
            registry.clear();
        }
        expect(trait.calls).toEqual(List.of("attach", "load", "register", "unregister"));
        expect(trait.getHologram()).toBeNull();
        expect(JsonAdapter.hologramDataToJson(data).traits().contains(trait.getName())).toBe(false);
    }

    @FPTest(name = "Saving with a missing trait retains its name without activating it")
    public void testUnavailableTrait(Player player) {
        TextHologramData data = new TextHologramData("TraitTest", player.getLocation());
        RecordingTrait trait = new RecordingTrait();
        data.addTrait(trait);
        HologramData restored = JsonAdapter.fromJson(JsonAdapter.toUnion(data));
        expect(restored.getTraitTrait().getTraits().isEmpty()).toBe(true);
        expect(JsonAdapter.hologramDataToJson(restored).traits()).toEqual(List.of(trait.getName()));
    }

    @HologramTraitClass(traitName = "fh_test_recording_trait")
    private static class RecordingTrait extends HologramTrait {
        private final List<String> calls = new ArrayList<>();
        private boolean failRegistration;

        @Override
        public void onAttach() {
            calls.add("attach");
        }

        @Override
        public void load() {
            calls.add("load");
        }

        @Override
        public void onRegister() {
            calls.add("register");
            if (failRegistration) {
                throw new IllegalStateException("Registration failed");
            }
        }

        @Override
        public void onModify() {
            hologram.getData().getTraitTrait().removeTrait(this);
        }

        @Override
        public void onUnregister() {
            calls.add("unregister");
        }
    }
}
