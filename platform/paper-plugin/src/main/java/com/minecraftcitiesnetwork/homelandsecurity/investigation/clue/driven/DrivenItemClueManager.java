package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven;

import java.util.logging.Logger;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven.DrivenItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.config.ConfigFolder;
import com.minecraftcitiesnetwork.homelandsecurity.config.ConfigManager;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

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

    // One value, built in full off the main thread and swapped in whole, so no reader sees a
    // part-filled set, or the settings of one load beside the clues of another.
    private volatile @NotNull Loaded loaded = new Loaded(Map.of(), List.of());

    private final @NotNull Logger logger;
    private final @NotNull Supplier<BundledYaml> bundledYaml;

    // Completes when the clues have first been stored.
    private final @NotNull CompletableFuture<Void> loadedFuture = new CompletableFuture<>();

    public DrivenItemClueManager(@NotNull Logger logger, @NotNull Supplier<BundledYaml> bundledYaml) {
        this.logger = logger;
        this.bundledYaml = bundledYaml;
    }

    /** What one load read: the settings by file name, and the clues built from them. */
    public record Loaded(@NotNull Map<String, DrivenItemClueSettings> settingsByName, @NotNull List<DrivenItemClue> clues) {
        public Loaded {
            settingsByName = Map.copyOf(settingsByName);
            clues = List.copyOf(clues);
        }
    }

    /**
     * Reads the folder and builds every clue in it, storing nothing. It reads files, so it runs off
     * the main thread. A clue file that cannot be used is skipped with a warning.
     *
     * @throws IOException when the shipped clues could not be copied into the folder or listed
     */
    public @NotNull Loaded read() throws IOException {
        String directory = ConfigFolder.DRIVEN_CLUES.folderName();
        Map<String, DrivenItemClueSettings> settingsByName = new HashMap<>();
        List<DrivenItemClue> clues = new ArrayList<>();
        BundledYaml files = bundledYaml.get();
        for (String copied : files.seedDirectory(directory)) {
            StyledLog.info(logger, "DrivenClues", "Added the shipped clue " + directory + "/" + copied + ".");
        }
        Set<String> shipped = Set.copyOf(files.shippedFiles(directory));
        File[] clueFiles = files.liveFile(directory).toFile().listFiles((_, name) -> name.endsWith(".yml"));
        if (clueFiles != null) {
            Arrays.sort(clueFiles);
            for (File file : clueFiles) {
                Optional<DrivenItemClueSettings> read = read(files, directory, file, shipped.contains(file.getName()));
                Optional<DrivenItemClue> clue = read.flatMap(settings -> built(directory, file, settings));
                if (clue.isPresent()) {
                    settingsByName.put(file.getName().replaceFirst("\\.yml$", ""), read.orElseThrow());
                    clues.add(clue.orElseThrow());
                }
            }
        }
        return new Loaded(settingsByName, clues);
    }

    /** Swaps in what {@link #read} built. */
    public void store(@NotNull Loaded read) {
        loaded = read;
        StyledLog.debug(logger, "DrivenClues", "Loaded " + read.clues().size() + " driven item clues from "
                + ConfigFolder.DRIVEN_CLUES.folderName());
        loadedFuture.complete(null);
    }

    /** One clue file, or empty when it cannot be used; the reason is logged. */
    private @NotNull Optional<DrivenItemClueSettings> read(@NotNull BundledYaml files, @NotNull String directory, @NotNull File file, boolean shipped) {
        String resourcePath = directory + "/" + file.getName();
        try {
            if (shipped) {
                return Optional.of(ConfigManager.readNow(files, logger, resourcePath, DrivenItemClueSettings.class));
            }
            return Optional.of(ConfigManager.readOwn(files, logger, resourcePath, DrivenItemClueSettings.class));
        } catch (Exception unusable) {
            StyledLog.warn(logger, "DrivenClues", resourcePath + " was skipped", unusable);
            return Optional.empty();
        }
    }

    /** The clue a file describes, or empty when one of its values cannot be used; the reason is logged. */
    private @NotNull Optional<DrivenItemClue> built(@NotNull String directory, @NotNull File file, @NotNull DrivenItemClueSettings settings) {
        try {
            return Optional.of(DrivenItemClueDtoImp.of(settings).toDrivenItemClue());
        } catch (RuntimeException unusable) {
            StyledLog.warn(logger, "DrivenClues", directory + "/" + file.getName() + " was skipped", unusable);
            return Optional.empty();
        }
    }

    public @NotNull Collection<DrivenItemClue> activeClues() {
        return loaded.clues();
    }

    public @NotNull Collection<DrivenItemClue> getActiveCluesByAttackType(@NotNull AttackType attackType){
        return loaded.clues().stream().filter(clue -> clue.triggerAttackType().equals(attackType)).toList();
    }

    /** The settings a clue file was read into, by file name without its extension. */
    public @NotNull Optional<DrivenItemClueSettings> getClue(@NotNull String fileName) {
        return Optional.ofNullable(loaded.settingsByName().get(fileName));
    }

    /**
     * Completes when the driven clues have first been stored. A reload completes nothing again.
     */
    public @NotNull CompletableFuture<Void> loadedFuture() {
        return loadedFuture;
    }
}
