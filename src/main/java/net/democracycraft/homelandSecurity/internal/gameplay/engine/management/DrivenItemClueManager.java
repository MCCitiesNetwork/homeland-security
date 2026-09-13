package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackType;
import net.democracycraft.homelandSecurity.api.driven.DrivenItemClue;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigFolder;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigManager;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.BundledYaml;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.ConfigYaml;
import net.democracycraft.homelandSecurity.internal.data.driven.DrivenItemClueDtoImp;
import net.democracycraft.homelandSecurity.internal.data.driven.DrivenItemClueSettings;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The item clues a crime scene can lay, one per file in {@code game-config/driven-clues/}.
 * <p>
 * The folder is read by listing it, so an operator adds a clue by adding a file. The clues the
 * plugin ships are copied in once each - see {@link BundledYaml#seedDirectory} - and a shipped one
 * the operator has kept is kept complete like any other config file. A file the operator wrote
 * themselves has nothing shipped to fall back to, so a value in it that cannot be read skips that
 * clue with a warning rather than guessing at it.
 */
public class DrivenItemClueManager {

    private final Map<String, DrivenItemClueSettings> loadedClues = new ConcurrentHashMap<>();
    private final List<DrivenItemClue> activeClues = Collections.synchronizedList(new ArrayList<>());

    private final HomelandSecurity plugin;

    // Completes when async loadClues() has finished (successfully or exceptionally)
    private final CompletableFuture<Void> loadedFuture = new CompletableFuture<>();

    public DrivenItemClueManager(HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    public void loadClues() {
        this.loadedClues.clear();
        this.activeClues.clear();
        String directory = ConfigFolder.DRIVEN_CLUES.getFolderName();

        CompletableFuture.runAsync(() -> {
            BundledYaml files = plugin.getBundledYaml();
            try {
                for (String copied : files.seedDirectory(directory)) {
                    StyledLog.info(plugin.getComponentLogger(), "DrivenClues", "Added the shipped clue " + directory + "/" + copied + ".");
                }
                List<String> shipped = files.shippedFiles(directory);
                File[] clueFiles = files.liveFile(directory).toFile().listFiles((_, name) -> name.endsWith(".yml"));
                if (clueFiles != null) {
                    Arrays.sort(clueFiles);
                    for (File file : clueFiles) {
                        DrivenItemClueSettings settings = read(files, directory, file, shipped.contains(file.getName()));
                        if (settings != null) {
                            loadedClues.put(file.getName().replaceFirst("\\.yml$", ""), settings);
                            activeClues.add(new DrivenItemClueDtoImp(settings).toDrivenItemClue());
                        }
                    }
                }
            } catch (Exception failure) {
                throw new IllegalStateException(failure.getMessage(), failure);
            }
        }).thenRun(() -> {
            StyledLog.debug(plugin.getComponentLogger(), "DrivenClues", "Loaded " + activeClues.size() + " driven item clues from " + directory);
            loadedFuture.complete(null);
        }).exceptionally(ex -> {
            StyledLog.error(plugin.getComponentLogger(), "DrivenClues", "Failed to load driven item clues from " + directory + ": " + ex.getMessage());
            loadedFuture.completeExceptionally(ex);
            return null;
        });
    }

    /** One clue file, or null when it cannot be used; the reason is logged. */
    private @Nullable DrivenItemClueSettings read(@NotNull BundledYaml files, @NotNull String directory, @NotNull File file, boolean shipped) {
        String resourcePath = directory + "/" + file.getName();
        try {
            if (shipped) {
                return ConfigManager.readNow(files, plugin.getComponentLogger(), resourcePath, DrivenItemClueSettings.class);
            }
            return ConfigYaml.parse(Files.readString(file.toPath(), StandardCharsets.UTF_8)).get(DrivenItemClueSettings.class);
        } catch (Exception unusable) {
            StyledLog.warn(plugin.getComponentLogger(), "DrivenClues", resourcePath + " was skipped: " + unusable.getMessage());
            return null;
        }
    }

    public @NotNull Collection<DrivenItemClue> getActiveClues() {
        return Collections.unmodifiableCollection(this.activeClues);
    }

    public Collection<DrivenItemClue> getActiveCluesByAttackType(AttackType attackType){
        List<DrivenItemClue> filtered = new ArrayList<>();
        synchronized (this.activeClues) {
            for (DrivenItemClue clue : this.activeClues) {
                if (clue.getTriggerAttackType().equals(attackType)) {
                    filtered.add(clue);
                }
            }
        }
        return Collections.unmodifiableCollection(filtered);
    }

    /** The settings a clue file was read into, by file name without its extension. */
    public @Nullable DrivenItemClueSettings getClue(String fileName) {
        return this.loadedClues.get(fileName);
    }

    /**
     * Returns a CompletableFuture that completes when the driven clues have finished loading.
     */
    public CompletableFuture<Void> getLoadedFuture() {
        return loadedFuture;
    }
}
