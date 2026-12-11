package net.minecraft.leaf;

import org.bukkit.support.environment.LeafTest;
import org.dreeam.leaf.util.KDTree2D;
import org.dreeam.leaf.util.KDTree3D;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

@LeafTest
class KDTreeRegressionTest {
    @Test
    void rebuiltTreesMatchPreviousImplementations() {
        KDTree2D current2 = new KDTree2D();
        PreviousKDTree2D previous2 = new PreviousKDTree2D();
        KDTree3D current3 = new KDTree3D();
        PreviousKDTree3D previous3 = new PreviousKDTree3D();
        Random random = new Random(0x4B4454524545L);
        // Includes empty trees, single players, duplicates, and enough points to grow the build stack.
        int[] sizes = {0, 1, 2, 3, 7, 8, 9, 16, 31, 64, 127, 256, 513, 0, 1, 64};
        double[] limits = {0.0, 1.0, 64.0, 16384.0, Double.POSITIVE_INFINITY};
        for (int repetition = 0; repetition < 20; repetition++) {
            for (int size : sizes) {
                double[] x = new double[size];
                double[] y = new double[size];
                double[] z = new double[size];
                for (int i = 0; i < size; i++) {
                    // One repetition forces all points to coincide; the rest use many ties.
                    x[i] = repetition == 0 ? 0 : random.nextInt(65) - 32;
                    y[i] = repetition == 0 ? 0 : random.nextInt(65) - 32;
                    z[i] = repetition == 0 ? 0 : random.nextInt(65) - 32;
                }
                int[] currentIndices2 = new int[size];
                int[] previousIndices2 = new int[size];
                int[] currentIndices3 = new int[size];
                int[] previousIndices3 = new int[size];
                current2.build(new double[][]{x, z}, currentIndices2);
                previous2.build(new double[][]{x, z}, previousIndices2);
                current3.build(new double[][]{x, y, z}, currentIndices3);
                previous3.build(new double[][]{x, y, z}, previousIndices3);
                assertArrayEquals(previousIndices2, currentIndices2);
                assertArrayEquals(previousIndices3, currentIndices3);
                assertEquals(previous2.isEmpty(), current2.isEmpty());
                assertEquals(previous3.isEmpty(), current3.isEmpty());
                for (int query = 0; query < 50; query++) {
                    double qx = random.nextInt(129) - 64;
                    double qy = random.nextInt(129) - 64;
                    double qz = random.nextInt(129) - 64;
                    for (double limit : limits) {
                        assertEquals(previous2.nearestSqr(qx, qz, limit), current2.nearestSqr(qx, qz, limit));
                        assertEquals(previous2.nearestIdx(qx, qz, limit), current2.nearestIdx(qx, qz, limit));
                        assertEquals(previous3.nearestSqr(qx, qy, qz, limit), current3.nearestSqr(qx, qy, qz, limit));
                        assertEquals(previous3.nearestIdx(qx, qy, qz, limit), current3.nearestIdx(qx, qy, qz, limit));
                    }
                }
            }
        }
    }

    @Test
    void invalidDimensionsClearThePreviousTree() {
        KDTree2D tree2 = new KDTree2D();
        KDTree3D tree3 = new KDTree3D();
        tree2.build(new double[][]{{1}, {2}}, new int[1]);
        tree3.build(new double[][]{{1}, {2}, {3}}, new int[1]);
        tree2.build(new double[][]{{1}}, new int[1]);
        tree3.build(new double[][]{{1}, {2}}, new int[1]);
        assertEquals(Double.POSITIVE_INFINITY, tree2.nearestSqr(1, 2, 100));
        assertEquals(-1, tree2.nearestIdx(1, 2, 100));
        assertEquals(Double.POSITIVE_INFINITY, tree3.nearestSqr(1, 2, 3, 100));
        assertEquals(-1, tree3.nearestIdx(1, 2, 3, 100));
    }
}
