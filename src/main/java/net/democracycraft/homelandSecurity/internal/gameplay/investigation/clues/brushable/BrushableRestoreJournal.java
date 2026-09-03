package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Durable record of every brushable block currently overwriting the world, so a crash can never
 * leave suspicious sand behind.
 * <p>
 * The graceful paths already restore: dispose, timeout, disable. What they cannot survive is a
 * killed process - the original block data lives only in adapter memory, and on the next boot the
 * scene constructor would snapshot the leftover sand as the new original, poisoning the block for
 * good. This journal writes each original to disk when a brushable is applied and forgets it when
 * the block is restored; {@link #sweepOnBoot()} then puts any survivors back before scenes
 * activate and take their snapshots.
 * <p>
 * Disk writes run on a dedicated single thread rather than the Bukkit scheduler: restores run
 * inline during {@code onDisable}, when the scheduler already refuses new tasks.
 */
public class BrushableRestoreJournal {

    /**
     * Block types a leftover may legally hold: the suspicious block itself, or the plain fallout
     * of a crash inside the reveal window (vanilla converts the block before the delayed restore
     * runs). Anything else means the world was edited afterwards and must not be stomped.
     */
    private static final Set<Material> RESTORABLE_LEFTOVERS = EnumSet.of(
            Material.SUSPICIOUS_SAND,
            Material.SUSPICIOUS_GRAVEL,
            Material.SAND,
            Material.GRAVEL
    );

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull File journalFile;

    /** Live entries: {@code worldUuid:x:y:z} to the original block data string. */
    private final Map<String, String> entries = new ConcurrentHashMap<>();

    private final ExecutorService writerExecutor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "HomelandSecurity-BrushableJournal");
        thread.setDaemon(true);
        return thread;
    });

    public BrushableRestoreJournal(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.journalFile = new File(plugin.getDataFolder(), "brushable-journal.yml");
    }

    /**
     * Journals the original block before a brushable overwrites it. Idempotent: re-applying the
     * same brushable records the same original.
     */
    public void record(@NotNull Location location, @NotNull BlockData original) {
        entries.put(keyOf(location), original.getAsString());
        persistAsync();
    }

    /**
     * Forgets a location once its block is back to the original. Safe to call for locations that
     * were never recorded.
     */
    public void remove(@NotNull Location location) {
        if (entries.remove(keyOf(location)) != null) {
            persistAsync();
        }
    }

    /**
     * Whether this position currently holds a brushable overwrite awaiting restore. True from
     * apply until the restore runs - which outlives the adapter registration by a few ticks, the
     * window in which the freshly converted plain sand could otherwise still move.
     */
    public boolean isTracking(@NotNull Location location) {
        return entries.containsKey(keyOf(location));
    }

    /**
     * Restores whatever a previous run left behind. Main thread, before any crime scene activates:
     * scene constructors snapshot the current world as the original, so the world must be clean
     * first.
     * <p>
     * Entries whose world is missing are kept for a later boot; entries whose block was edited
     * after the crash are dropped without touching the world.
     */
    public void sweepOnBoot() {
        entries.clear();

        if (!journalFile.exists()) {
            return;
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(journalFile);
        int restored = 0;
        int skippedEdited = 0;

        for (String key : yaml.getKeys(false)) {
            String blockDataString = yaml.getString(key);
            if (blockDataString == null) {
                continue;
            }

            String[] parts = key.split(":");
            if (parts.length != 4) {
                StyledLog.warn(plugin.getComponentLogger(), "Brushables",
                        "Dropping malformed journal entry key: " + key);
                continue;
            }

            World world;
            int blockX;
            int blockY;
            int blockZ;
            try {
                world = Bukkit.getWorld(UUID.fromString(parts[0]));
                blockX = Integer.parseInt(parts[1]);
                blockY = Integer.parseInt(parts[2]);
                blockZ = Integer.parseInt(parts[3]);
            } catch (IllegalArgumentException malformedEntry) {
                StyledLog.warn(plugin.getComponentLogger(), "Brushables",
                        "Dropping unparseable journal entry: " + key);
                continue;
            }
            if (world == null) {
                // The world may simply not be loaded on this boot; keep the entry for the next one.
                entries.put(key, blockDataString);
                StyledLog.warn(plugin.getComponentLogger(), "Brushables",
                        "Keeping journal entry for a world that is not loaded: " + key);
                continue;
            }

            Block block = world.getBlockAt(blockX, blockY, blockZ);

            if (!RESTORABLE_LEFTOVERS.contains(block.getType())) {
                skippedEdited++;
                continue;
            }

            try {
                block.setBlockData(Bukkit.createBlockData(blockDataString), false);
                restored++;
            } catch (IllegalArgumentException badBlockData) {
                StyledLog.warn(plugin.getComponentLogger(), "Brushables",
                        "Dropping journal entry with unreadable block data at " + key + ": " + badBlockData.getMessage());
            }
        }

        if (restored > 0 || skippedEdited > 0 || !entries.isEmpty()) {
            StyledLog.info(plugin.getComponentLogger(), "Brushables",
                    "Journal sweep: restored " + restored + " leftover brushable block(s), skipped "
                            + skippedEdited + " edited since, kept " + entries.size() + " for unloaded worlds.");
        }

        persistAsync();
    }

    /**
     * Flushes the last pending write and stops the writer. Must be the final call of
     * {@code onDisable}, after every shutdown restore has run its {@link #remove}.
     */
    public void close() {
        writerExecutor.shutdown();
        try {
            if (!writerExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                StyledLog.warn(plugin.getComponentLogger(), "Brushables",
                        "Journal writer did not flush within 2s; the file may be one write behind.");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void persistAsync() {
        writerExecutor.execute(() -> {
            YamlConfiguration yaml = new YamlConfiguration();
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                yaml.set(entry.getKey(), entry.getValue());
            }
            try {
                yaml.save(journalFile);
            } catch (IOException exception) {
                StyledLog.error(plugin.getComponentLogger(), "Brushables",
                        "Failed to write the brushable journal: " + exception.getMessage());
            }
        });
    }

    private static @NotNull String keyOf(@NotNull Location location) {
        return location.getWorld().getUID() + ":" + location.getBlockX()
                + ":" + location.getBlockY() + ":" + location.getBlockZ();
    }
}
