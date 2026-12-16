package de.oliver.fancynpcs.v1_21_11.attributes;

import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.NpcAttribute;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ArmadilloAttributes {

    public static List<NpcAttribute> getAllAttributes() {
        List<NpcAttribute> attributes = new ArrayList<>();

        attributes.add(new NpcAttribute(
                "pose",
                List.of("idle", "rolling", "unrolling", "scared"),
                List.of(EntityType.ARMADILLO),
                ArmadilloAttributes::setPose
        ));

        return attributes;
    }

    private static void setPose(Npc npc, String value) {
        Armadillo armadillo = npc.getNmsEntity_DO_NOT_USE();

        Armadillo.ArmadilloState state = Armadillo.ArmadilloState.valueOf(value.toUpperCase(Locale.ROOT));

        armadillo.switchToState(state);
    }

}
