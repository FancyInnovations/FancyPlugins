package de.oliver.fancynpcs.v1_21_11.attributes;

import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.NpcAttribute;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.List;

public class SnowGolemAttributes {

    public static List<NpcAttribute> getAllAttributes() {
        List<NpcAttribute> attributes = new ArrayList<>();

        attributes.add(new NpcAttribute(
                "pumpkin",
                List.of("true", "false"),
                List.of(EntityType.SNOW_GOLEM),
                SnowGolemAttributes::setPumpkin
        ));

        return attributes;
    }

    private static void setPumpkin(Npc npc, String value) {
        SnowGolem snowGolem = npc.getNmsEntity_DO_NOT_USE();

        snowGolem.setPumpkin(Boolean.parseBoolean(value));
    }

}
