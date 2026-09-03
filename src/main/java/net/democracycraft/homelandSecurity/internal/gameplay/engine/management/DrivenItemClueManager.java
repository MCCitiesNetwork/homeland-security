package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.democracyLib.api.config.ConfigFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackType;
import net.democracycraft.homelandSecurity.api.driven.DrivenItemClue;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigFolder;
import net.democracycraft.homelandSecurity.internal.data.driven.DrivenItemClueDtoImp;
import net.democracycraft.homelandSecurity.internal.data.driven.GeneratedDrivenItemClue;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class DrivenItemClueManager {

    private final Map<String, GeneratedDrivenItemClue> loadedClues = new ConcurrentHashMap<>();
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
        File folder = ConfigFolder.DRIVEN_CLUES.getFolder(plugin);


        ConfigFactory.loadAllFromDirectoryAsync(folder, GeneratedDrivenItemClue.class).thenAccept(loaded -> {
            this.loadedClues.putAll(loaded);

            activeClues.addAll(loaded.values().stream().map(config -> new DrivenItemClueDtoImp(config).toDrivenItemClue()).toList());


            StyledLog.debug(plugin.getComponentLogger(), "DrivenClues", "Loaded " + loaded.size() + " driven item clues from " + folder.getAbsolutePath());
            loadedFuture.complete(null);
        }).exceptionally(ex ->{
            StyledLog.error(plugin.getComponentLogger(), "DrivenClues", "Failed to load driven item clues from " + folder.getAbsolutePath() + ": " + ex.getMessage());
            loadedFuture.completeExceptionally(ex);
            return null;
        });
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

    public GeneratedDrivenItemClue getClue(String fileName) {
        return this.loadedClues.get(fileName);
    }

    /**
     * Returns a CompletableFuture that completes when the driven clues have finished loading.
     */
    public CompletableFuture<Void> getLoadedFuture() {
        return loadedFuture;
    }
}

