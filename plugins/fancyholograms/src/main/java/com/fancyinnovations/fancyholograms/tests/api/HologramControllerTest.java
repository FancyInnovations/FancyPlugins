package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.controller.HologramControllerImpl;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.entity.Player;

import static de.oliver.plugintests.Expectable.expect;

public class HologramControllerTest {

    private HologramControllerImpl controller;
    private Hologram hologram;

    private int spawnTo;
    private int despawnFrom;

    @FPBeforeEach
    public void setUp(Player player) {
        this.controller = new HologramControllerImpl();

        this.hologram = new HologramMock(
                new TextHologramData("Test", player.getLocation()).setVisibilityDistance(10),
                () -> spawnTo++,
                () -> despawnFrom++,
                () -> {
                }
        );

        this.spawnTo = 0;
        this.despawnFrom = 0;
    }

    @FPTest(name = "Refreshing a nearby hologram spawns it only once")
    public void testShowHologramTo(Player player) {
        controller.refreshHologramNow(hologram, player);
        expect(hologram.isViewer(player)).toBe(true);

        controller.refreshHologramNow(hologram, player);
        expect(spawnTo).toEqual(1);
        expect(despawnFrom).toEqual(0);
    }

    @FPTest(name = "Refreshing a hologram outside visibility distance despawns it only once")
    public void testHideHologramFrom(Player player) {
        controller.refreshHologramNow(hologram, player);
        expect(hologram.isViewer(player)).toBe(true);

        hologram.getData().setLocation(hologram.getData().getLocation().add(0, 11, 0));
        controller.refreshHologramNow(hologram, player);
        expect(hologram.isViewer(player)).toBe(false);

        controller.refreshHologramNow(hologram, player);
        expect(despawnFrom).toEqual(1);
        expect(spawnTo).toEqual(1);
    }

}
