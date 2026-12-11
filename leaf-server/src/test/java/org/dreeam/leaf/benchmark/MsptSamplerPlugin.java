package org.dreeam.leaf.benchmark;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Standalone test plugin, packaged separately by the performance workflow. */
public final class MsptSamplerPlugin extends JavaPlugin {
    private BufferedWriter output;
    private long window;

    @Override
    public void onEnable() {
        try {
            Path directory = getDataFolder().toPath();
            Files.createDirectories(directory);
            // Refuse to overwrite an earlier run; move or rename it before restarting.
            output = Files.newBufferedWriter(directory.resolve("ticks.csv"), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            output.write("window,tick_ns\n");
            output.flush();
        } catch (IOException exception) {
            getLogger().severe("Cannot create ticks.csv; preserve or move any previous recording before starting.");
            throw new IllegalStateException("Cannot start MSPT sampler", exception);
        }
        // The API returns the last five seconds, not a single tick. Windows may have gaps or overlap.
        Bukkit.getScheduler().runTaskTimer(this, this::recordWindow, 100L, 100L);
    }

    private void recordWindow() {
        long[] tickTimes = Bukkit.getServer().getTickTimes();
        try {
            long currentWindow = window++;
            for (long nanos : tickTimes) {
                if (nanos > 0) {
                    output.write(Long.toString(currentWindow));
                    output.write(',');
                    output.write(Long.toString(nanos));
                    output.write('\n');
                }
            }
            output.flush();
        } catch (IOException exception) {
            getLogger().severe("MSPT recording failed: " + exception.getMessage());
            Bukkit.getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        if (output != null) {
            try {
                output.close();
            } catch (IOException exception) {
                getLogger().severe("Could not close MSPT recording: " + exception.getMessage());
            }
            output = null;
        }
    }
}
