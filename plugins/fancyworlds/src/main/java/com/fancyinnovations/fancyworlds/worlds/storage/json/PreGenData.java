package com.fancyinnovations.fancyworlds.worlds.storage.json;

import com.google.gson.annotations.SerializedName;

import java.util.UUID;

public record PreGenData(
        @SerializedName("world_id") UUID worldId,
        @SerializedName("world_name") String worldName,
        @SerializedName("radius") int radius,
        @SerializedName("center_x") int centerX,
        @SerializedName("center_z") int centerZ,
        @SerializedName("current_chunk_x") int currentChunkX,
        @SerializedName("current_chunk_z") int currentChunkZ,
        @SerializedName("completed_chunks") long completedChunks,
        @SerializedName("failed_chunks") int failedChunks,
        @SerializedName("total_chunks") long totalChunks,
        @SerializedName("paused") boolean paused
) {

}
