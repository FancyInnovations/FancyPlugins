package com.fancyinnovations.fancyworlds.pregen;

public class ChunkIterator {

    private final long centerX;
    private final long centerZ;
    private final long radiusSquared;
    private final int minimumChunkX;
    private final int maximumChunkX;
    private final int maximumChunkZ;
    private int currentChunkX;
    private int currentChunkZ;
    private boolean exhausted;

    public ChunkIterator(int centerX, int centerZ, int radius, int startChunkX, int startChunkZ) {
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.radiusSquared = (long) radius * radius;
        this.minimumChunkX = toChunkCoordinate(centerX - (long) radius);
        this.maximumChunkX = toChunkCoordinate(centerX + (long) radius);
        this.maximumChunkZ = toChunkCoordinate(centerZ + (long) radius);
        this.currentChunkX = startChunkX;
        this.currentChunkZ = startChunkZ;
        if (this.currentChunkZ > this.maximumChunkZ) {
            this.exhausted = true;
        }
    }

    public static long distanceToRange(long value, long minimum, long maximum) {
        if (value < minimum) {
            return minimum - value;
        }
        if (value > maximum) {
            return value - maximum;
        }
        return 0;
    }

    public static int toChunkCoordinate(long blockCoordinate) {
        return (int) Math.floorDiv(blockCoordinate, WorldPreGenerator.CHUNK_SIZE);
    }

    public static long countTotalChunks(int centerX, int centerZ, int radius) {
        long radiusSquared = (long) radius * radius;
        int minChunkX = toChunkCoordinate(centerX - (long) radius);
        int maxChunkX = toChunkCoordinate(centerX + (long) radius);
        int minChunkZ = toChunkCoordinate(centerZ - (long) radius);
        int maxChunkZ = toChunkCoordinate(centerZ + (long) radius);

        long count = 0;
        for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
            long minZ = (long) cz * WorldPreGenerator.CHUNK_SIZE;
            long maxZ = minZ + WorldPreGenerator.CHUNK_SIZE - 1;
            long distZ = distanceToRange(centerZ, minZ, maxZ);
            long distZ2 = distZ * distZ;
            if (distZ2 > radiusSquared) {
                continue;
            }

            long maxDistX = (long) Math.sqrt(radiusSquared - distZ2);
            int rowMinChunkX = Math.max(minChunkX, toChunkCoordinate(centerX - maxDistX));
            int rowMaxChunkX = Math.min(maxChunkX, toChunkCoordinate(centerX + maxDistX));
            if (rowMaxChunkX >= rowMinChunkX) {
                count += (rowMaxChunkX - rowMinChunkX + 1);
            }
        }
        return count;
    }

    public synchronized WorldPreGenerator.ChunkCoordinate next() {
        while (!exhausted) {
            int chunkX = currentChunkX;
            int chunkZ = currentChunkZ;
            advance();

            if (intersectsRadius(chunkX, chunkZ)) {
                return new WorldPreGenerator.ChunkCoordinate(chunkX, chunkZ);
            }
        }
        return null;
    }

    public synchronized boolean hasNext() {
        return !exhausted;
    }

    public synchronized int getCurrentChunkX() {
        return currentChunkX;
    }

    public synchronized int getCurrentChunkZ() {
        return currentChunkZ;
    }

    private void advance() {
        if (currentChunkX >= maximumChunkX) {
            currentChunkX = minimumChunkX;
            currentChunkZ++;
            if (currentChunkZ > maximumChunkZ) {
                exhausted = true;
            }
            return;
        }
        currentChunkX++;
    }

    public boolean intersectsRadius(int chunkX, int chunkZ) {
        long minimumX = (long) chunkX * WorldPreGenerator.CHUNK_SIZE;
        long maximumX = minimumX + WorldPreGenerator.CHUNK_SIZE - 1;
        long minimumZ = (long) chunkZ * WorldPreGenerator.CHUNK_SIZE;
        long maximumZ = minimumZ + WorldPreGenerator.CHUNK_SIZE - 1;
        long distanceX = distanceToRange(centerX, minimumX, maximumX);
        long distanceZ = distanceToRange(centerZ, minimumZ, maximumZ);

        return distanceX * distanceX + distanceZ * distanceZ <= radiusSquared;
    }
}
