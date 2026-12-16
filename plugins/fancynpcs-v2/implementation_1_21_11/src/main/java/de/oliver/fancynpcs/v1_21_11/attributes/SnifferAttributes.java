package de.oliver.fancynpcs.v1_21_11.attributes;

import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.NpcAttribute;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class SnifferAttributes {

    public static List<NpcAttribute> getAllAttributes() {
        List<NpcAttribute> attributes = new ArrayList<>();

        attributes.add(new NpcAttribute(
                "state",
                Arrays.stream(Sniffer.State.values())
                        .map(Enum::name)
                        .toList(),
                List.of(EntityType.SNIFFER),
                SnifferAttributes::setState
        ));

        return attributes;
    }

    private static void setState(Npc npc, String value) {
        final Sniffer sniffer = npc.getNmsEntity_DO_NOT_USE();

        Sniffer.State state = Sniffer.State.valueOf(value.toUpperCase(Locale.ROOT));
        sniffer.transitionTo(state);
    }
}
