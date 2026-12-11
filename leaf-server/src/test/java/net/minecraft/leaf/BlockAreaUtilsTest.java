package net.minecraft.leaf;

import net.minecraft.core.BlockPos;
import org.bukkit.support.environment.LeafTest;
import org.dreeam.leaf.util.BlockAreaUtils;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

@LeafTest
class BlockAreaUtilsTest {
    @Test
    void preservesOrderingAndIndependentPositions() {
        BlockPos[] actual = BlockAreaUtils.getBlocksBetween(new BlockPos(1, 2, 3), new BlockPos(2, 3, 4));
        assertArrayEquals(new BlockPos[]{
            new BlockPos(1, 2, 3), new BlockPos(2, 2, 3),
            new BlockPos(1, 2, 4), new BlockPos(2, 2, 4),
            new BlockPos(1, 3, 3), new BlockPos(2, 3, 3),
            new BlockPos(1, 3, 4), new BlockPos(2, 3, 4)
        }, actual);
        for (int i = 0; i < actual.length; i++) {
            for (int j = i + 1; j < actual.length; j++) {
                assertNotSame(actual[i], actual[j]);
            }
        }
        assertNotSame(actual[0], BlockAreaUtils.getBlocksBetween(new BlockPos(1, 2, 3), new BlockPos(1, 2, 3))[0]);
    }

    @Test
    void matchesPreviousImplementationAcrossRandomAndBoundaryAreas() {
        Random random = new Random(0x1EAFC0DEL);
        for (int i = 0; i < 10_000; i++) {
            int x = random.nextInt(60_000_001) - 30_000_000;
            int y = random.nextInt(1025) - 512;
            int z = random.nextInt(60_000_001) - 30_000_000;
            BlockPos a = new BlockPos(x, y, z);
            BlockPos b = new BlockPos(x + random.nextInt(11) - 5, y + random.nextInt(11) - 5, z + random.nextInt(11) - 5);
            assertArrayEquals(BlockAreaReference.getBlocksBetween(a, b), BlockAreaUtils.getBlocksBetween(a, b), "case " + i);
            assertArrayEquals(BlockAreaReference.getBlocksBetween(b, a), BlockAreaUtils.getBlocksBetween(b, a), "reversed case " + i);
        }

        BlockPos min = new BlockPos(Integer.MIN_VALUE, -64, Integer.MIN_VALUE);
        BlockPos max = new BlockPos(Integer.MIN_VALUE + 2, -62, Integer.MIN_VALUE + 2);
        assertArrayEquals(BlockAreaReference.getBlocksBetween(min, max), BlockAreaUtils.getBlocksBetween(min, max));
        min = new BlockPos(Integer.MAX_VALUE - 2, 318, Integer.MAX_VALUE - 2);
        max = new BlockPos(Integer.MAX_VALUE, 320, Integer.MAX_VALUE);
        assertArrayEquals(BlockAreaReference.getBlocksBetween(min, max), BlockAreaUtils.getBlocksBetween(min, max));
    }

    @Test
    void preservesOverflowFailure() {
        BlockPos a = new BlockPos(Integer.MIN_VALUE, 0, 0);
        BlockPos b = new BlockPos(0, 1, 0);
        assertThrows(NegativeArraySizeException.class, () -> BlockAreaReference.getBlocksBetween(a, b));
        assertThrows(NegativeArraySizeException.class, () -> BlockAreaUtils.getBlocksBetween(a, b));
    }

    @Test
    void concurrentCallsDoNotShareMutableState() throws Exception {
        try (var executor = Executors.newFixedThreadPool(4)) {
            List<Callable<Void>> tasks = new ArrayList<>();
            for (int thread = 0; thread < 8; thread++) {
                final int seed = thread;
                tasks.add(() -> {
                    Random random = new Random(seed);
                    for (int i = 0; i < 500; i++) {
                        BlockPos start = new BlockPos(random.nextInt(100) - 50, random.nextInt(100) - 50, random.nextInt(100) - 50);
                        BlockPos end = new BlockPos(start.getX() + 2, start.getY() + 2, start.getZ() + 2);
                        assertArrayEquals(BlockAreaReference.getBlocksBetween(start, end), BlockAreaUtils.getBlocksBetween(start, end));
                    }
                    return null;
                });
            }
            for (Future<Void> future : executor.invokeAll(tasks)) {
                future.get();
            }
        }
    }
}
