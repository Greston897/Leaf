package net.minecraft.leaf;

import net.minecraft.core.BlockPos;

/** The row-copy implementation used before the direct-write optimization. */
final class BlockAreaReference {
    private BlockAreaReference() {
    }

    static BlockPos[] getBlocksBetween(BlockPos start, BlockPos end) {
        int minX = Math.min(start.getX(), end.getX());
        int minY = Math.min(start.getY(), end.getY());
        int minZ = Math.min(start.getZ(), end.getZ());
        int maxX = Math.max(start.getX(), end.getX());
        int maxY = Math.max(start.getY(), end.getY());
        int maxZ = Math.max(start.getZ(), end.getZ());
        int width = maxX - minX + 1;
        int height = maxY - minY + 1;
        int depth = maxZ - minZ + 1;
        BlockPos[] result = new BlockPos[width * height * depth];
        int index = 0;
        for (int y = 0; y < height; y++) {
            for (int z = 0; z < depth; z++) {
                BlockPos[] row = new BlockPos[width];
                for (int x = 0; x < width; x++) {
                    row[x] = new BlockPos(minX + x, minY + y, minZ + z);
                }
                System.arraycopy(row, 0, result, index, width);
                index += width;
            }
        }
        return result;
    }
}
