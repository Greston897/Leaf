# Leaf performance checks

These checks address the `BlockAreaUtils` and KD-tree build changes. They do not
establish a global MSPT improvement without a controlled server experiment.

## CI correctness and microbenchmark

The **Leaf performance regression checks** workflow applies the patches, runs the
Leaf JUnit suite (including randomized, boundary and concurrent block-area
checks), and uploads its XML results and `LeafMsptSampler.jar` as an artifact.
It explicitly checks that the new test class was discovered. A manual workflow
dispatch can also enable `run_microbenchmark`. The benchmark output is in the
JUnit XML / Gradle log: eight paired samples per scenario, in ns/op and allocated
bytes/op when the JVM exposes thread allocation counters. The previous row-copy
and KD-tree implementations are included as references. KD-tree measurements
cover repeated construction and a nearest-neighbour query at several sizes.

This is a small in-process diagnostic, **not JMH and not MSPT**. It includes a
volatile sink, runs both variants in one JVM, and is sensitive to GC, JIT, and
other runner activity. It must not fail CI on a timing threshold or be presented
as proof of a server-wide speedup. Repeat on a stable machine and use a proper
profiler or JMH for a serious microbenchmark.

## Record actual server tick samples

1. Build both the baseline and candidate server jars for the same Minecraft
   version. Download `LeafMsptSampler.jar` from a successful workflow artifact.
   The plugin uses Paper's `Server.getTickTimes()` API; both servers must expose
   that API and accept plugins with API version 26.3.
2. Use isolated copies of the **same pre-generated world** and matching JVM,
   hardware, configuration, and plugins. Back up the world. Install the exact
   same sampler jar on both. The plugin writes
   `plugins/LeafMsptSampler/ticks.csv` and refuses to overwrite an existing file;
   move the file before each new run. Do not install it on a production server
   without accepting the extra periodic sampling and file writes.
3. Apply the same repeatable workload to each server. For the current change,
   include villagers exercising `InsideBrownianWalk`; confirm with a profiler that
   this code actually runs. For the KD-tree change, separately profile workloads
   with the relevant experimental optimized entity activation, mob despawn or
   mob spawning feature enabled in **both** builds; these features are disabled
   by default. Test several player counts. A quiet world or inactive villagers
   cannot measure these optimizations. Include a normal workload as well as a
   dense one. Use identical player simulation / chunk-loading conditions in both
   runs.
4. Warm the JVM and world first, then capture several minutes per run. Repeat
   multiple independent runs, alternating baseline and candidate order. Avoid
   changing workload or hardware between runs. Shared CI runners are unsuitable
   for strong claims about small MSPT changes. Record server versions, config,
   workload and relevant GC/JVM settings with each file.
5. Compare one pair of files with Python 3.9+:

   ```sh
   python3 scripts/compare_mspt.py baseline.csv candidate.csv --discard-windows 12
   ```

   The example discards the first 12 recorded windows from each file. Adjust this
   to the actual warmup; each window is requested every 100 server ticks, which
   is about five seconds at 20 TPS. The output provides sample and window counts,
   mean, median, p95, p99 and maximum, plus relative changes. Negative change is
   lower tick time. Compare repeated runs, not just one pair.

The sampler records positive values from Paper's most recent **five-second**
`getTickTimes()` snapshot in nanoseconds. Since snapshots are taken on a
100-tick schedule while the API window is time-based, windows can overlap or
have gaps, especially under lag. Samples are therefore not guaranteed to be
unique or independent; the percentiles describe the collected snapshots, not a
statistically independent series of every tick. The sampling and file output
also have overhead. This tool performs no significance test and does not claim
a causal improvement. Keep each raw CSV and inspect distributions, GC pauses,
TPS and profiles alongside the summary.
