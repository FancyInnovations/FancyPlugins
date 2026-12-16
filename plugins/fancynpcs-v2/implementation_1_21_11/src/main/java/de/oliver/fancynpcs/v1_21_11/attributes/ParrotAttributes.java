package de.oliver.fancynpcs.v1_21_11.attributes;

import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.NpcAttribute;
import net.minecraft.world.entity.animal.parrot.Parrot;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class ParrotAttributes {

    public static List<NpcAttribute> getAllAttributes() {
        List<NpcAttribute> attributes = new ArrayList<>();

        attributes.add(new NpcAttribute(
                "variant",
                Arrays.stream(Parrot.Variant.values())
                        .map(Enum::name)
                        .toList(),
                List.of(EntityType.PARROT),
                ParrotAttributes::setVariant
        ));

        attributes.add(new NpcAttribute(
                "pose",
                List.of("standing", "sitting"),
                List.of(EntityType.PARROT),
                ParrotAttributes::setPose
        ));

        return attributes;
    }

    private static void setVariant(Npc npc, String value) {
        Parrot parrot = npc.getNmsEntity_DO_NOT_USE();

        Parrot.Variant variant = Parrot.Variant.valueOf(value.toUpperCase(Locale.ROOT));
        parrot.setVariant(variant);
    }

    private static void setPose(Npc npc, String value) {
        Parrot parrot = npc.getNmsEntity_DO_NOT_USE();

        switch (value.toLowerCase(Locale.ROOT)) {
            case "standing" -> {
                parrot.setOrderedToSit(false);
                parrot.setInSittingPose(false, false);
            }
            case "sitting" -> {
                parrot.setOrderedToSit(true);
                parrot.setInSittingPose(true, false);
            }
        }
    }

}
