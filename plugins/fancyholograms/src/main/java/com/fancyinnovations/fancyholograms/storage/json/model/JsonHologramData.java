package com.fancyinnovations.fancyholograms.storage.json.model;

import com.fancyinnovations.fancyholograms.api.data.property.Visibility;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import com.google.gson.annotations.SerializedName;

import java.util.List;

public record JsonHologramData(
        String name,
        HologramType type,
        JsonLocation location,
        @SerializedName(value = "world_name", alternate = "worldName") String world_name,
        @SerializedName(value = "visibility_distance", alternate = "visibilityDistance") Integer visibility_distance,
        Visibility visibility,
        @SerializedName(value = "linked_npc_name", alternate = "linkedNpcName") String linked_npc_name,
        List<String> traits
) {
}

