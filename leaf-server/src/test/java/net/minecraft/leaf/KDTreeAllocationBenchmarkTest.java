package net.minecraft.leaf;

import org.bukkit.support.environment.LeafTest;
import org.dreeam.leaf.util.KDTree2D;
import org.dreeam.leaf.util.KDTree3D;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.lang.management.ManagementFactory;
import java.util.Random;

/** Diagnostic comparison, not a measurement of server MSPT. */
@LeafTest
@EnabledIfEnvironmentVariable(named = "LEAF_RUN_MICROBENCHMARK", matches = "true")
class KDTreeAllocationBenchmarkTest {
    private static volatile double sink;

    @Test
    void compareRebuildsAndQueries() {
        java.lang.management.ThreadMXBean standard = ManagementFactory.getThreadMXBean();
        com.sun.management.ThreadMXBean bean = standard instanceof com.sun.management.ThreadMXBean allocation ? allocation : null;
        if (bean != null) {
            if (!bean.isThreadAllocatedMemorySupported()) {
                bean = null;
            } else if (!bean.isThreadAllocatedMemoryEnabled()) {
                bean.setThreadAllocatedMemoryEnabled(true);
            }
        }
        System.out.println("KD-tree rebuild and query microbenchmark: diagnostic only; ns/op is not MSPT");
        System.out.println("dimension,points,round,implementation,iterations,ns_per_operation,bytes_per_operation");
        int[] sizes = {1, 8, 32, 128, 512};
        int[] counts = {10000, 5000, 2000, 500, 100};
        Random random = new Random(0x5EEDL);
        for (int s = 0; s < sizes.length; s++) {
            int size = sizes[s];
            int count = counts[s];
            double[] x = new double[size];
            double[] y = new double[size];
            double[] z = new double[size];
            for (int i = 0; i < size; i++) {
                x[i] = random.nextInt(2000) - 1000;
                y[i] = random.nextInt(320) - 64;
                z[i] = random.nextInt(2000) - 1000;
            }
            double[][] coords2 = {x, z};
            double[][] coords3 = {x, y, z};
            KDTree2D current2 = new KDTree2D();
            PreviousKDTree2D previous2 = new PreviousKDTree2D();
            KDTree3D current3 = new KDTree3D();
            PreviousKDTree3D previous3 = new PreviousKDTree3D();
            int[] ci2 = new int[size];
            int[] pi2 = new int[size];
            int[] ci3 = new int[size];
            int[] pi3 = new int[size];
            Runnable current2Work = () -> { current2.build(coords2, ci2); sink = current2.nearestSqr(10, 20, Double.POSITIVE_INFINITY); };
            Runnable previous2Work = () -> { previous2.build(coords2, pi2); sink = previous2.nearestSqr(10, 20, Double.POSITIVE_INFINITY); };
            Runnable current3Work = () -> { current3.build(coords3, ci3); sink = current3.nearestSqr(10, 64, 20, Double.POSITIVE_INFINITY); };
            Runnable previous3Work = () -> { previous3.build(coords3, pi3); sink = previous3.nearestSqr(10, 64, 20, Double.POSITIVE_INFINITY); };
            for (int round = -3; round < 8; round++) {
                if ((round & 1) == 0) {
                    measure(2, size, round, "current", count, current2Work, bean);
                    measure(2, size, round, "previous", count, previous2Work, bean);
                    measure(3, size, round, "current", count, current3Work, bean);
                    measure(3, size, round, "previous", count, previous3Work, bean);
                } else {
                    measure(3, size, round, "previous", count, previous3Work, bean);
                    measure(3, size, round, "current", count, current3Work, bean);
                    measure(2, size, round, "previous", count, previous2Work, bean);
                    measure(2, size, round, "current", count, current2Work, bean);
                }
            }
        }
    }

    private static void measure(int dimension, int size, int round, String name, int count, Runnable work, com.sun.management.ThreadMXBean bean) {
        long id = Thread.currentThread().threadId();
        long before = bean == null ? -1 : bean.getThreadAllocatedBytes(id);
        long start = System.nanoTime();
        for (int i = 0; i < count; i++) {
            work.run();
        }
        long elapsed = System.nanoTime() - start;
        long after = bean == null ? -1 : bean.getThreadAllocatedBytes(id);
        if (round >= 0) {
            String bytes = before < 0 || after < 0 ? "unavailable" : Double.toString((double) (after - before) / count);
            System.out.println(dimension + "," + size + "," + round + "," + name + "," + count + "," + ((double) elapsed / count) + "," + bytes);
        }
    }
}
