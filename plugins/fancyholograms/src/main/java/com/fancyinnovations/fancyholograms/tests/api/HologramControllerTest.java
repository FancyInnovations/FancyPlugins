package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.api.FancyHolograms;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.data.property.Visibility;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.controller.HologramControllerImpl;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class HologramControllerTest {

    private final HologramControllerImpl controller = new HologramControllerImpl() {
        @Override
        protected void runForPlayer(Player player, Runnable task) {
            task.run();
        }

        @Override
        protected boolean isFoliaVisibilityFixEnabled() {
            return false;
        }
    };

    private TestPlayer viewer;
    private Hologram hologram;
    private TextHologramData data;
    private int spawns;
    private int despawns;
    private int updates;

    @FPBeforeEach
    public void setUp(Player player) {
        viewer = new TestPlayer(player);
        viewer.player().teleportAsync(new Location(player.getWorld(), 0, 64, 0));
        data = new TextHologramData(UUID.randomUUID().toString(), viewer.player().getLocation());
        data.setPersistent(false);
        data.setVisibilityDistance(10);
        hologram = new HologramMock(data, () -> spawns++, () -> despawns++, () -> updates++);
    }

    @FPAfterEach
    public void tearDown(Player player) {
        if (data != null) {
            Visibility.ManualVisibility.remove(data.getName());
        }
    }

    private void refreshAndExpectVisibility(boolean visible) {
        controller.refreshHologram(hologram, viewer.player());
        expect(hologram.isViewer(viewer.player())).toBe(visible);
    }

    @FPTest(name = "Refreshing a nearby hologram spawns it only once")
    public void testShowHologramTo(Player player) {
        refreshAndExpectVisibility(true);
        refreshAndExpectVisibility(true);
        expect(spawns).toEqual(1);
        expect(despawns).toEqual(0);
    }

    @FPTest(name = "Refreshing a hologram outside visibility distance despawns it only once")
    public void testHideHologramFrom(Player player) {
        refreshAndExpectVisibility(true);
        data.setLocation(viewer.player().getLocation().add(0, 11, 0));
        refreshAndExpectVisibility(false);
        refreshAndExpectVisibility(false);
        expect(despawns).toEqual(1);
        expect(spawns).toEqual(1);
    }

    @FPTest(name = "The visibility distance includes its exact boundary")
    public void testVisibilityDistanceBoundary(Player player) {
        // Squaring this distance must not overflow an integer.
        data.setVisibilityDistance(50_000);
        data.setLocation(viewer.player().getLocation().add(0, 50_000, 0));
        refreshAndExpectVisibility(true);

        data.setLocation(viewer.player().getLocation().add(0, 50_000.01, 0));
        refreshAndExpectVisibility(false);
    }

    @FPTest(name = "A hologram in another world is hidden even at the same coordinates")
    public void testDifferentWorld(Player player) {
        refreshAndExpectVisibility(true);
        data.setWorldName("other_" + UUID.randomUUID());
        refreshAndExpectVisibility(false);
        expect(despawns).toEqual(1);
    }

    @FPTest(name = "A hologram cannot spawn until its world is loaded")
    public void testUnloadedWorldVisibility(Player player) {
        data.setWorld(null);
        refreshAndExpectVisibility(false);

        data.setLocation(new Location(null, 0, 0, 0));
        refreshAndExpectVisibility(false);
        expect(spawns).toEqual(0);

        data.setLocation(viewer.player().getLocation());
        refreshAndExpectVisibility(true);
    }

    @FPTest(name = "Manual visibility remembers the viewer across distance changes until removed")
    public void testManualVisibility(Player player) {
        data.setVisibility(Visibility.MANUAL);
        refreshAndExpectVisibility(false);

        Visibility.ManualVisibility.addDistantViewer(hologram, viewer.player().getUniqueId());
        refreshAndExpectVisibility(true);
        data.setLocation(viewer.player().getLocation().add(0, 11, 0));
        refreshAndExpectVisibility(false);
        data.setLocation(viewer.player().getLocation());
        refreshAndExpectVisibility(true);

        data.setLocation(viewer.player().getLocation().add(0, 11, 0));
        refreshAndExpectVisibility(false);
        Visibility.ManualVisibility.removeDistantViewer(hologram, viewer.player().getUniqueId());
        data.setLocation(viewer.player().getLocation());
        refreshAndExpectVisibility(false);
    }

    @FPTest(name = "Granting and revoking the hologram permission updates visibility")
    public void testPermissionVisibility(Player player) {
        String permission = "fancyholograms.viewhologram." + data.getName();
        data.setVisibility(Visibility.PERMISSION_REQUIRED);
        refreshAndExpectVisibility(false);

        viewer.setPermission(permission, true);
        refreshAndExpectVisibility(true);
        viewer.setPermission(permission, false);
        refreshAndExpectVisibility(false);
        expect(spawns).toEqual(1);
        expect(despawns).toEqual(1);
    }

    @FPTest(name = "Changing visibility modes refreshes existing viewers")
    public void testVisibilityModeChange(Player player) {
        refreshAndExpectVisibility(true);

        data.setVisibility(Visibility.PERMISSION_REQUIRED);
        refreshAndExpectVisibility(false);
        data.setVisibility(Visibility.MANUAL);
        refreshAndExpectVisibility(false);
        Visibility.ManualVisibility.addDistantViewer(hologram, viewer.player().getUniqueId());
        refreshAndExpectVisibility(true);

        data.setVisibility(Visibility.PERMISSION_REQUIRED);
        refreshAndExpectVisibility(false);
        data.setVisibility(Visibility.ALL);
        refreshAndExpectVisibility(true);
    }

    @FPTest(name = "Only current viewers who still meet the visibility conditions receive updates")
    public void testHiddenHologramUpdate(Player player) {
        controller.updateHologramData(hologram, viewer.player());
        expect(updates).toEqual(0);

        refreshAndExpectVisibility(true);
        controller.updateHologramData(hologram, viewer.player());
        expect(updates).toEqual(1);

        data.setLocation(viewer.player().getLocation().add(0, 11, 0));
        controller.updateHologramData(hologram, viewer.player());
        expect(updates).toEqual(1);
    }

    @FPTest(name = "Holograms without a custom visibility distance use the configured default")
    public void testDefaultVisibilityDistance(Player player) {
        int distance = FancyHolograms.get().getHologramConfiguration().getDefaultVisibilityDistance();
        data.setVisibilityDistance(HologramData.DEFAULT_VISIBILITY_DISTANCE);
        expect(data.getVisibilityDistance()).toEqual(distance);

        data.setLocation(viewer.player().getLocation().add(0, distance, 0));
        refreshAndExpectVisibility(true);
        data.setLocation(viewer.player().getLocation().add(0, distance + 1, 0));
        refreshAndExpectVisibility(false);
    }
}
