package com.fancyinnovations.fancyholograms.tests;

import com.fancyinnovations.fancyholograms.api.FancyHolograms;
import com.fancyinnovations.fancyholograms.api.events.HologramTraitAttachedEvent;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitClass;
import com.fancyinnovations.fancyholograms.tests.api.*;
import com.fancyinnovations.fancyholograms.tests.commands.*;
import com.fancyinnovations.fancyholograms.tests.config.ConfigurationTest;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.storage.BackupServiceTest;
import com.fancyinnovations.fancyholograms.tests.storage.StorageMigratorTest;
import com.fancyinnovations.fancyholograms.util.PluginUtils;
import de.oliver.plugintests.FPTestSuite;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public class FHTests extends FPTestSuite implements Listener {

    public FHTests() {
        addTest(HologramRegistryTest.class);
        addTest(HologramControllerTest.class);
        addTest(AnimatedTextTest.class);
        addTest(AnimationTest.class);
        addTest(HologramTemplateTest.class);
        addTest(HologramTraitTest.class);
        addTest(HologramBuilderTest.class);
        addTest(HologramDataTest.class);
        addTest(HologramStorageTest.class);
        addTest(StorageMigratorTest.class);
        addTest(BackupServiceTest.class);
        addTest(ConfigurationTest.class);
        addTest(HologramCommandTest.class);
        addTest(GeneralCommandTest.class);
        addTest(HologramEditTest.class);
        addTest(DisplayCommandTest.class);
        addTest(PositionCommandTest.class);
        addTest(NpcLinkCommandTest.class);
        addTest(TraitCommandTest.class);
        if (PluginUtils.isFancyNpcsEnabled()) {
            addTest(InteractionCommandTest.class);
        }
        addTest(AdminCommandTest.class);
        addTest(BackupCommandTest.class);
        if (FancyHolograms.get().getHologramConfiguration().isRegisterCommands()) {
            addTest(CommandDispatchTest.class);
        }
    }

    @Override
    public boolean runAllTests(Player player) {
        Bukkit.getPluginManager().registerEvents(this, FancyHolograms.get().getPlugin());
        try {
            return super.runAllTests(player);
        } finally {
            HologramTraitAttachedEvent.getHandlerList().unregister(this);
        }
    }

    // Keep third-party default traits from loading or saving test holograms.
    @EventHandler
    public void onTraitAttach(HologramTraitAttachedEvent event) {
        if (!(event.getHologram() instanceof HologramMock)) {
            return;
        }

        HologramTraitClass trait = event.getTrait().getClass().getAnnotation(HologramTraitClass.class);
        if (trait != null && trait.defaultTrait()) {
            event.setCancelled(true);
        }
    }

    @Override
    public FHTests addTest(Class<?> testClass) {
        super.addTest(testClass);
        return this;
    }
}
