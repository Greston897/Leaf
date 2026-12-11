package net.minecraft.leaf;

import net.minecraft.core.BlockPos;
import org.bukkit.support.environment.LeafTest;
import org.dreeam.leaf.util.BlockAreaUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.lang.management.ManagementFactory;

/** Diagnostic microbenchmark, not a measurement of server MSPT. */
@LeafTest
@EnabledIfEnvironmentVariable(named = "LEAF_RUN_MICROBENCHMARK", matches = "true")
class BlockAreaAllocationBenchmarkTest {
    private static volatile BlockPos[] sink;
    private static final int WARMUP_ROUNDS = 4;
    private static final int MEASUREMENT_ROUNDS = 8;

    @Test
    void comparePreviousAndCurrentImplementations() {
        java.lang.management.ThreadMXBean standardBean = ManagementFactory.getThreadMXBean();
        com.sun.management.ThreadMXBean allocationBean = standardBean instanceof com.sun.management.ThreadMXBean bean ? bean : null;
        if (allocationBean != null) {
            if (!allocationBean.isThreadAllocatedMemorySupported()) {
                allocationBean = null;
            } else if (!allocationBean.isThreadAllocatedMemoryEnabled()) {
                allocationBean.setThreadAllocatedMemoryEnabled(true);
            }
        }

        System.out.println("Block area microbenchmark: diagnostic only; ns/op is not MSPT");
        System.out.println("side,round,implementation,iterations,ns_per_operation,bytes_per_operation");
        int[] sizes = {1, 3, 5, 9};
        int[] iterations = {30000, 10000, 3000, 500};
        for (int scenario = 0; scenario < sizes.length; scenario++) {
            int side = sizes[scenario];
            int count = iterations[scenario];
            BlockPos start = new BlockPos(-side / 2, 64, -side / 2);
            BlockPos end = new BlockPos(start.getX() + side - 1, start.getY() + side - 1, start.getZ() + side - 1);
            for (int round = -WARMUP_ROUNDS; round < MEASUREMENT_ROUNDS; round++) {
                // Alternate order to reduce systematic first-run and thermal bias.
                boolean currentFirst = (round & 1) == 0;
                measure(start, end, side, count, round, currentFirst, allocationBean);
                measure(start, end, side, count, round, !currentFirst, allocationBean);
            }
        }
    }

    private static void measure(BlockPos start, BlockPos end, int side, int count, int round, boolean current, com.sun.management.ThreadMXBean bean) {
        long threadId = Thread.currentThread().threadId();
        long bytesBefore = bean == null ? -1 : bean.getThreadAllocatedBytes(threadId);
        long started = System.nanoTime();
        for (int i = 0; i < count; i++) {
            sink = current ? BlockAreaUtils.getBlocksBetween(start, end) : BlockAreaReference.getBlocksBetween(start, end);
        }
        long elapsed = System.nanoTime() - started;
        long bytesAfter = bean == null ? -1 : bean.getThreadAllocatedBytes(threadId);
        if (round >= 0) {
            String bytes = bytesBefore < 0 || bytesAfter < 0 ? "unavailable" : Double.toString((double) (bytesAfter - bytesBefore) / count);
            System.out.println(side + "," + round + "," + (current ? "current" : "previous") + "," + count + "," + ((double) elapsed / count) + "," + bytes);
        }
    }
}
