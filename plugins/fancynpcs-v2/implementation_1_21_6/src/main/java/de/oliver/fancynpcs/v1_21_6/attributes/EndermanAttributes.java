package de.oliver.fancynpcs.v1_21_6.attributes;

import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.NpcAttribute;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.block.Block;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public class EndermanAttributes {

    private static final List<String> CARRIED_BLOCKS = Stream.concat(
            Stream.of("none"),
            Registry.MATERIAL.stream().filter(Material::isBlock).map(it -> it.key().value())
    ).toList();

    public static List<NpcAttribute> getAllAttributes() {
        List<NpcAttribute> attributes = new ArrayList<>();

        attributes.add(new NpcAttribute(
                "carried",
                CARRIED_BLOCKS,
                List.of(EntityType.ENDERMAN),
                EndermanAttributes::setCarried
        ));

        return attributes;
    }

    private static void setCarried(Npc npc, String value) {
        EnderMan enderman = npc.getNmsEntity_DO_NOT_USE();

        if (value.equalsIgnoreCase("none")) {
            enderman.setCarriedBlock(null);
            return;
        }

        Block block = BuiltInRegistries.BLOCK.getValue(ResourceLocation.parse(value.toLowerCase(Locale.ROOT)));

        enderman.setCarriedBlock(block.defaultBlockState());
    }

}
