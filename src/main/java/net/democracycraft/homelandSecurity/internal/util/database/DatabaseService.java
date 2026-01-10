package net.democracycraft.homelandSecurity.internal.util.database;

import net.democracycraft.homelandSecurity.internal.util.database.repo.load.repo.*;

/**
 * Simple access point for persistence repositories + centralized CRUD registry.
 */
public final class DatabaseService {

    private final MySQLManager mysql;
    private final DatabaseRegistry registry;

    private final MurderInvestigationRepository murderInvestigations;
    private final ItemClueRepository itemClues;
    private final PlayerCorpseClueRepository playerCorpseClues;
    private final TameableCorpseClueRepository tameableCorpseClue;
    private final FightRepository fights;
    private final DamageRepository damages;
    private final SnapshotReplaceRepository snapshotReplace;

    public DatabaseService(DatabaseRegistry registry) {
        this.registry = java.util.Objects.requireNonNull(registry, "registry");
        this.mysql = registry.mysql();

        this.murderInvestigations = new MurderInvestigationRepository(mysql, registry.murderInvestigations());
        this.itemClues = new ItemClueRepository(mysql, registry.itemClues());
        this.playerCorpseClues = new PlayerCorpseClueRepository(mysql, registry.playerCorpseClues());
        this.tameableCorpseClue = new TameableCorpseClueRepository(mysql, registry.tameableCorpseClues());
        this.fights = new FightRepository(registry.fights());
        this.damages = new DamageRepository(registry.damages());
        this.snapshotReplace = new SnapshotReplaceRepository(mysql);
    }

    /** Backwards-compatible ctor; prefer {@link #DatabaseService(DatabaseRegistry)}. */
    public DatabaseService(MySQLManager mysql) {
        this(new DatabaseRegistry(mysql, java.util.Map.of()));
    }

    public MySQLManager mysql() {
        return mysql;
    }

    public MurderInvestigationRepository murderInvestigations() {
        return murderInvestigations;
    }

    public ItemClueRepository itemClues() {
        return itemClues;
    }

    public PlayerCorpseClueRepository playerCorpseClues() {
        return playerCorpseClues;
    }

    public TameableCorpseClueRepository tameableCorpseClue() {
        return tameableCorpseClue;
    }

    public FightRepository fights() {
        return fights;
    }

    public DamageRepository damages() {
        return damages;
    }

    public SnapshotReplaceRepository snapshotReplace() {
        return snapshotReplace;
    }

    /** Centralized access to *DaoCrud singletons. */
    public DatabaseRegistry cruds() {
        return registry;
    }

    public DatabaseRegistry registry() {
        return registry;
    }
}
