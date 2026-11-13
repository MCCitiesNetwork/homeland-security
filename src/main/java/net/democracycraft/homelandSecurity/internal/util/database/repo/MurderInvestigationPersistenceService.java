package net.democracycraft.homelandSecurity.internal.util.database.repo;

import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAttribution;
import java.util.function.Supplier;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import com.destroystokyo.paper.profile.ProfileProperty;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.LethalAttacks;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.TameableCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.AttributionRules;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.MurderPerpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.ItemClueImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.PlayerCorpseImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.TameableCorpseImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.perpetrator.MurderPerpetratorImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.SelfDefenceResolver;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.victim.MurderVictimImp;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaseScope;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * MySQL-backed persistence implementation for investigations.
 * <p>
 * Uses a modular architecture where each {@link InvestigationSaveModule} is responsible
 * for persisting and loading a specific normalized subset of the investigation data.
 * <p>
 * Modules are executed sequentially for saves (to maintain referential integrity),
 * and can be executed in phases for loads.
 * <p>
 * Currently supports murder investigations only.
 */
public final class MurderInvestigationPersistenceService implements InvestigationPersistenceService<MurderInvestigationDto> {
    private static final int MAX_SAVE_RETRIES = 2;
    private static final Duration SAVE_RETRY_DELAY = Duration.ofMillis(300);

    private final HomelandDatabase database;
    private final Logger logger;
    private final HomelandSecurity plugin;

    /**
     * Ordered list of save/load modules. Order matters for FK integrity when saving:
     * 1. Base investigation (parent table)
     * 2. Murder subtype
     * 3. Fight
     * 4. Attacks
     * 5. Corpse clues
     * 6. Item clues
     * 7. Detectives
     */
    private final List<InvestigationSaveModule> modules;

    /**
     * Read through on every case rather than held: {@code /hs reload} swaps the config instance, and
     * a rule captured at boot would go on deciding who gets arrested by the old numbers.
     */
    private final Supplier<InvestigationLifecycleConfig> lifecycleConfig;

    /**
     * What of each case is known to be stored, so a save writes only what is new or changed. Filled
     * by the load, and by each save once it commits.
     */
    private final Map<UUID, StoredCaseRows> storedRows = new ConcurrentHashMap<>();

    /**
     * The save of each case still running. A case's saves run one after another: each works out what
     * to write from what the one before it stored, and two at once could leave the database holding
     * an older status than the one recorded as stored.
     */
    private final Map<UUID, CompletableFuture<Void>> savesInFlight = new ConcurrentHashMap<>();

    public MurderInvestigationPersistenceService(
            @NotNull HomelandDatabase database,
            @NotNull HomelandSecurity plugin
    ) {
        this.database = database;
        this.logger = plugin.getLogger();
        this.plugin = plugin;
        this.lifecycleConfig = plugin::getInvestigationLifecycleConfig;
        this.modules = List.of(
                new MurderInvestigationModule(database),
                new MurderSubtypeModule(database),
                new FightModule(database),
                new AttacksModule(database),
                new CorpseCluesModule(database),
                new ItemCluesModule(database),
                new DetectivesModule(database)
        );
    }

    @Override
    public @NotNull CompletableFuture<Void> loadAllAsync() {
        return loadDtosAsync()
                .thenCompose(loaded -> convertDtosOnMainThread(loaded.dtos(), loaded.failedCount()))
                .exceptionally(ex -> {
                    logger.log(Level.SEVERE, "Failed to load investigations", ex);
                    return null;
                });
    }

    /**
     * Reads every murder case off the database, without putting any of them into the game, and
     * remembers each one read as stored.
     */
    public @NotNull CompletableFuture<BuildResult> loadDtosAsync() {
        return loadBuildersAsync().thenApply(this::buildDtoList);
    }

    /**
     * Result of building DTOs from builders.
     */
    public record BuildResult(@NotNull List<MurderInvestigationDto> dtos, int failedCount) {}

    /**
     * Builds DTO list from builders, counting failures.
     *
     * @param builders the map of investigation UUID to DTO builders
     * @return the build result containing DTOs and failure count
     */
    @Contract("_ -> new")
    private @NotNull BuildResult buildDtoList(@NotNull Map<UUID, MurderInvestigationDtoBuilder> builders) {
        List<MurderInvestigationDto> dtos = new ArrayList<>();
        int failedBuild = 0;

        for (Map.Entry<UUID, MurderInvestigationDtoBuilder> entry : builders.entrySet()) {
            MurderInvestigationDtoBuilder builder = entry.getValue();
            if (builder.isComplete()) {
                try {
                    MurderInvestigationDto dto = builder.build();
                    dtos.add(dto);
                    storedRows.put(dto.uniqueIdentifier(), StoredCaseRows.loaded(dto));
                } catch (Exception e) {
                    logger.log(Level.WARNING,
                            "Failed to build investigation DTO for " + entry.getKey(), e);
                    failedBuild++;
                }
            } else {
                StyledLog.warn(plugin.getComponentLogger(), "Investigations", "Incomplete investigation data for " + entry.getKey());
                failedBuild++;
            }
        }

        return new BuildResult(dtos, failedBuild);
    }

    /**
     * Looks up the skin of each body the boot put back in the world that was saved without one - a
     * corpse from before skins were kept, or a Bedrock player's whose skin arrived after the save.
     * Each corpse wears its skin as it arrives, and those found are written back together, so each
     * is asked for once and not on every boot.
     * <p>
     * Nothing waits for this. A body in a case that keeps no scene is not looked up here: it is
     * looked up the first time something shows it, through {@link #recoverSkin}.
     *
     * @param skinless the corpses of active scenes that have no skin, each already claimed by
     *                 {@link PlayerCorpseImp#beginSkinLookup()}
     */
    private void lookUpMissingSkins(@NotNull List<PlayerCorpseImp> skinless) {
        if (skinless.isEmpty()) {
            return;
        }
        Map<UUID, CompletableFuture<ProfileProperty>> lookups = new HashMap<>();
        Map<UUID, ProfileProperty> skinsByCorpse = new ConcurrentHashMap<>();
        List<CompletableFuture<Void>> worn = new ArrayList<>();
        for (PlayerCorpseImp corpse : skinless) {
            CompletableFuture<ProfileProperty> lookup = lookups.computeIfAbsent(corpse.getEntityUniqueIdentifier(),
                    player -> plugin.getProfileService().getSkin(player).exceptionally(_ -> null));
            worn.add(lookup.thenAccept(skin -> {
                if (skin != null) {
                    corpse.wear(skin);
                    skinsByCorpse.put(corpse.getUniqueIdentifier(), skin);
                }
            }));
        }

        // Written back as one batch: one statement per corpse sent separately is what boot must
        // never do, with thousands of cases on the server.
        CompletableFuture.allOf(worn.toArray(new CompletableFuture<?>[0]))
                .thenCompose(_ -> new CorpseCluesModule(database).saveSkinsAsync(skinsByCorpse))
                .exceptionally(failed -> {
                    logger.log(Level.WARNING, "Failed to save the skins of " + skinsByCorpse.size() + " corpses", failed);
                    return null;
                });
    }

    /**
     * Looks up the skin of one corpse saved without one, when something shows it, and writes it back
     * to the corpse's row.
     */
    private @NotNull CompletableFuture<@Nullable ProfileProperty> recoverSkin(@NotNull PlayerCorpseDto corpse) {
        return plugin.getProfileService().getSkin(corpse.getEntityUniqueIdentifier())
                .exceptionally(_ -> null)
                .thenApply(skin -> {
                    if (skin != null) {
                        new CorpseCluesModule(database).saveSkinAsync(corpse.getUniqueIdentifier(), skin)
                                .exceptionally(failed -> {
                                    logger.log(Level.WARNING, "Failed to save the skin of corpse " + corpse.getUniqueIdentifier(), failed);
                                    return null;
                                });
                    }
                    return skin;
                });
    }

    /**
     * Converts DTOs to domain objects on the main thread.
     *
     * @param dtos the list of DTOs to convert
     * @param initialFailedCount the initial count of failed builds
     * @return a future that completes when all conversions are done
     */
    private @NotNull CompletableFuture<Void> convertDtosOnMainThread(
            @NotNull List<MurderInvestigationDto> dtos,
            int initialFailedCount
    ) {
        CompletableFuture<Void> future = new CompletableFuture<>();

        Bukkit.getScheduler().runTask(plugin, () -> {
            List<PlayerCorpseImp> skinless = new ArrayList<>();
            LoadStats stats = convertAndRegisterInvestigations(dtos, initialFailedCount, skinless);
            StyledLog.info(plugin.getComponentLogger(), "Investigations", String.format("Loaded %d investigations (%d failed)",
                    stats.loadedCount(), stats.failedCount()));
            lookUpMissingSkins(skinless);
            future.complete(null);
        });

        return future;
    }

    /**
     * Statistics for investigation loading.
     */
    private record LoadStats(int loadedCount, int failedCount) {}

    /**
     * Converts DTOs to domain objects and registers them with the manager.
     * Must be called on the main thread.
     *
     * @param dtos the list of DTOs to convert
     * @param initialFailedCount the initial count of failed builds
     * @param skinless filled with the skinless player corpses of the cases whose scene is put back
     * @return the loading statistics
     */
    @Contract("_,_,_ -> new")
    private @NotNull LoadStats convertAndRegisterInvestigations(
            @NotNull List<MurderInvestigationDto> dtos,
            int initialFailedCount,
            @NotNull List<PlayerCorpseImp> skinless
    ) {
        int loadedCount = 0;
        int failedCount = initialFailedCount;

        for (MurderInvestigationDto dto : dtos) {
            try {
                MurderInvestigation investigation = toDomainSync(dto);
                if (investigation != null) {
                    registerInvestigation(investigation);
                    // The same test registerInvestigation activates the scene by.
                    if (investigation.getStatus().requiresActiveScene()
                            && investigation.getCorpse() instanceof PlayerCorpseImp corpse
                            && corpse.beginSkinLookup()) {
                        skinless.add(corpse);
                    }
                }
                loadedCount++;
            } catch (Exception e) {
                logger.log(Level.WARNING,
                        "Failed to convert DTO to domain for " + dto.uniqueIdentifier(), e);
                failedCount++;
            }
        }

        return new LoadStats(loadedCount, failedCount);
    }

    /**
     * Builds the case without registering it, saving it, or activating a scene. Building spawns
     * nothing: a corpse builds its NPC only when a scene asks for it. Main thread.
     *
     * @return the case, or empty if it cannot be built
     */
    public @NotNull Optional<MurderInvestigation> buildUnregistered(@NotNull MurderInvestigationDto dto) {
        return Optional.ofNullable(toDomainSync(dto));
    }

    /**
     * Registers a reinstated case as the boot would, and records its rows as stored, so its next
     * save writes only what changed. Main thread.
     */
    public void registerReinstated(@NotNull MurderInvestigation investigation, @NotNull MurderInvestigationDto dto) {
        storedRows.put(dto.uniqueIdentifier(), StoredCaseRows.loaded(dto));
        registerInvestigation(investigation);
    }

    /**
     * Registers an investigation with the manager without re-persisting.
     *
     * @param investigation the investigation to register
     */
    private void registerInvestigation(@NotNull MurderInvestigation investigation) {
        plugin.getInvestigationManager()
                .addInvestigation(investigation, false);

        // Only statuses that require a scene get one at load; the enum is the single source of truth.
        if (investigation.getStatus().requiresActiveScene()) {
            plugin.getCrimeSceneManager()
                    .activateScene(investigation);
        }

        // Put back on the reports list quietly. This is the load restoring a report somebody already
        // made, not a new 911 call: as a call it told the victim, named as the reporter, that the
        // case had already been reported whenever they were online for the load.
        if(investigation.getStatus().equals(InvestigationStatus.REPORTED)){
            var reportDto = plugin
                    .getEmergencyManager()
                    .reissueReport(investigation.getUniqueIdentifier(), investigation.getVictim().getUniqueIdentifier());

            reportDto.exceptionally(ex -> {
                StyledLog.error(plugin.getComponentLogger(), "Persistence", "Failed to submit emergency report for investigation " + investigation.getUniqueIdentifier() + ": " + ex.getMessage());
                return null;
            });
        }
    }

    /**
     * Converts a MurderInvestigationDto to a MurderInvestigation domain object.
     * <p>
     * Called on the main thread, since it looks worlds up. It spawns nothing: the corpse holds a
     * factory for its NPC, which runs only when a scene is activated.
     * A corpse saved without a skin is built without one; its skin is looked up later.
     *
     * @param dto the DTO to convert
     * @return the domain object, or null if conversion fails
     */
    @Nullable
    private MurderInvestigation toDomainSync(@NotNull MurderInvestigationDto dto) {
        try {
            // Validate corpse type
            if (!(dto.corpse() instanceof EntityCorpseDto entityCorpseDto)) {
                StyledLog.warn(plugin.getComponentLogger(),
                        Component.text()
                                .append(Component.text("Unsupported corpse type for investigation ", NamedTextColor.GRAY))
                                .append(Component.text(dto.uniqueIdentifier().toString(), NamedTextColor.YELLOW))
                                .build()
                );
                return null;
            }

            // Resolve crime location
            Location crimeLocation = resolveLethalLocation(dto, entityCorpseDto.getEntityUniqueIdentifier());
            if (crimeLocation == null) {
                StyledLog.warn(plugin.getComponentLogger(),
                        Component.text()
                                .append(Component.text("Could not resolve crime location for investigation ", NamedTextColor.GRAY))
                                .append(Component.text(dto.uniqueIdentifier().toString(), NamedTextColor.YELLOW))
                                .build()
                );
                return null;
            }

            Corpse<? extends EntityCorpseDto> corpse = buildCorpseSync(dto, crimeLocation);
            if (corpse == null) {
                StyledLog.warn(plugin.getComponentLogger(),
                        Component.text()
                                .append(Component.text("Could not build corpse for investigation ", NamedTextColor.GRAY))
                                .append(Component.text(dto.uniqueIdentifier().toString(), NamedTextColor.YELLOW))
                                .build()
                );
                return null;
            }

            @SuppressWarnings("unchecked")
            Corpse<EntityCorpseDto> typedCorpse = (Corpse<EntityCorpseDto>) corpse;

            // Build victim
            UUID victimUuid = entityCorpseDto.getEntityUniqueIdentifier();
            // Worked out again from the attacks, not read back from the stored column.
            //
            // Whether a killing was self-defence used to be decided once, when the case opened, and
            // kept. The rule it was decided by was wrong - it read the first punch of the entire
            // fight, so in a brawl that opened with two strangers trading blows, two uninvolved
            // people decided the verdict. Fixing the rule repaired no existing case, because the
            // wrong answer was already in the database and the reload trusted it.
            //
            // The attacks it is derived from are loaded here anyway, so the column is now a cache of
            // this and not the source of truth. A rule change from here on reaches every case at the
            // next restart, old ones included.
            var rule = AttributionRules.from(lifecycleConfig);
            boolean selfDefence = SelfDefenceResolver.isSelfDefence(dto.fight(), victimUuid, rule);

            // The exchange this death was about, not the whole fight. Suspects were narrowed to the
            // hits that landed on this victim; the victim's own list was left as every hit in the
            // brawl, which is the same asymmetry that named bystanders in the first place.
            MurderVictim victim = new MurderVictimImp(
                    victimUuid,
                    crimeLocation,
                    typedCorpse,
                    dto.deathCause(),
                    CaseAttribution.attacksInvolving(dto.fight(), victimUuid)
            );

            // Named the same way the case named them when it opened, off the stored attacks. Built
            // from the involved players instead, a reload widened the suspect list to everyone who
            // had so much as taken a hit in that fight - a case gained suspects overnight that no
            // detective had ever been shown.
            List<AttackDto> attacksOnVictim = CaseAttribution.attacksOnVictim(dto.fight(), victimUuid, rule);
            List<MurderPerpetrator> perpetrators = CaseAttribution
                    .resolvePerpetratorIds(attacksOnVictim, victimUuid, rule).stream()
                    .map(id -> (MurderPerpetrator) new MurderPerpetratorImp(id, crimeLocation, attacksOnVictim))
                    .toList();

            // Build clues (corpse is automatically added by MurderInvestigationImp)
            // Per-clue tracing lived here, three lines per item across every case on the server. The
            // totals are reported once at the end of the load; only clues that fail to rebuild are
            // still worth a line of their own, because that is evidence lost from a real case.
            List<Clue<?>> clues = new ArrayList<>();
            for (ClueDto clueDto : dto.clues()) {
                if (clueDto instanceof ItemClueDto itemDto) {
                    ItemClue itemClue = buildItemClue(itemDto, dto.uniqueIdentifier());
                    if (itemClue != null) {
                        clues.add(itemClue);
                    } else {
                        StyledLog.warn(plugin.getComponentLogger(),
                                Component.text()
                                        .append(Component.text("Failed to build item clue from DTO ", NamedTextColor.GRAY))
                                        .append(Component.text(itemDto.getUniqueIdentifier().toString(), NamedTextColor.RED))
                                        .append(Component.text(" of investigation ", NamedTextColor.GRAY))
                                        .append(Component.text(dto.uniqueIdentifier().toString(), NamedTextColor.YELLOW))
                                        .build()
                        );
                    }
                }
            }

            // Parse status
            InvestigationStatus status;
            try {
                status = InvestigationStatus.valueOf(dto.status());
            } catch (Exception e) {
                status = InvestigationStatus.NOT_REPORTED;
            }

            Component title = Component.text(dto.titlePlainText());

            return new MurderInvestigationImp(
                    dto.uniqueIdentifier(),
                    victim,
                    perpetrators,
                    crimeLocation,
                    title,
                    status,
                    selfDefence,
                    clues,
                    corpse,
                    dto.fight(),
                    dto.detectives(),
                    dto.createdAt()
            );

        } catch (Exception e) {
            StyledLog.warn(plugin.getComponentLogger(),
                    Component.text()
                            .append(Component.text("Error converting DTO to domain for ", NamedTextColor.RED))
                            .append(Component.text(dto.uniqueIdentifier().toString(), NamedTextColor.YELLOW))
                            .build(),
                    e
            );
            return null;
        }
    }

    /**
     * Resolves the crime location from the lethal attack or corpse location.
     */
    @Nullable
    private Location resolveLethalLocation(@NotNull MurderInvestigationDto dto, @NotNull UUID victimUniqueIdentifier) {
        // Scoped to this victim, and the last such hit rather than the first. Reading the first
        // lethal attack in the whole fight meant that when two people died in one brawl, the second
        // victim's crime scene was rebuilt on reload at the first victim's body - so the detective
        // searched a place where nothing had happened.
        AttackDto lethal = LethalAttacks.lastLethalOn(dto.fight(), victimUniqueIdentifier);
        if (lethal != null) {
            return toLocation(lethal.getLocation());
        }
        // Fallback to corpse location
        return toLocation(dto.corpse().location());
    }

    /**
     * Converts a LocationDto to a Bukkit Location.
     */
    @Nullable
    private Location toLocation(@NotNull LocationDto locationDto) {
        World world = Bukkit.getWorld(locationDto.world());
        if (world == null) {
            return null;
        }
        return new Location(world, locationDto.x(), locationDto.y(), locationDto.z());
    }

    /**
     * Builds a Corpse from the DTO.
     * Must be called on the main thread.
     */
    @Nullable
    private Corpse<? extends EntityCorpseDto> buildCorpseSync(
            @NotNull MurderInvestigationDto dto,
            @NotNull Location location
    ) {
        if (dto.corpse() instanceof PlayerCorpseDto playerDto) {
            return buildPlayerCorpseSync(dto, playerDto, location);
        } else if (dto.corpse() instanceof TameableCorpseDto tameableDto) {
            return buildTameableCorpse(dto, tameableDto, location);
        }
        return null;
    }



    /**
     * Builds a PlayerCorpse.
     * Must be called on the main thread.
     */
    @Nullable
    private Corpse<PlayerCorpseDto> buildPlayerCorpseSync(
            @NotNull MurderInvestigationDto dto,
            @NotNull PlayerCorpseDto playerDto,
            @NotNull Location location
    ) {
        try {
            // The name and skin the player died with. A corpse saved without a skin looks one up
            // later: at boot when its scene is put back, otherwise when something shows it.
            String name = playerDto.keyedDescribable().describable().namePlainText();

            return new PlayerCorpseImp(
                    dto.uniqueIdentifier(),
                    playerDto.getEntityUniqueIdentifier(),
                    playerDto.getUniqueIdentifier(),
                    playerDto.getTimeOfDeath(),
                    location,
                    name,
                    playerDto.skin(),
                    this::recoverSkin,
                    plugin
            );
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to build player corpse", e);
            return null;
        }
    }



    /**
     * Builds a TameableCorpse from the DTO.
     */
    @Nullable
    private Corpse<TameableCorpseDto> buildTameableCorpse(
            @NotNull MurderInvestigationDto dto,
            @NotNull TameableCorpseDto tameableDto,
            @NotNull Location location
    ) {
        try {
            DyeColor collarColor = null;
            tameableDto.getCollarColor();
            if (!tameableDto.getCollarColor().equals("NONE")) {
                try {
                    collarColor = DyeColor.valueOf(tameableDto.getCollarColor());
                } catch (IllegalArgumentException ignored) {
                }
            }

            // Parse entity type from string
            EntityType entityType;
            try {
                entityType = EntityType.valueOf(tameableDto.getEntityType());
            } catch (IllegalArgumentException e) {
                StyledLog.warn(plugin.getComponentLogger(), "Investigations", "Unknown entity type: " + tameableDto.getEntityType());
                return null;
            }

            return new TameableCorpseImp(
                    entityType,
                    dto.uniqueIdentifier(),
                    tameableDto.getTameableOwnerUniqueIdentifier(),
                    tameableDto.getEntityUniqueIdentifier(),
                    tameableDto.getUniqueIdentifier(),
                    tameableDto.getTimeOfDeath(),
                    location,
                    Component.text(tameableDto.getPetSerializedComponentName()),
                    collarColor,
                    plugin
            );
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to build tameable corpse", e);
            return null;
        }
    }

    /**
     * Builds an ItemClue from the DTO.
     */
    @Nullable
    private ItemClue buildItemClue(@NotNull ItemClueDto dto, @NotNull UUID investigationUuid) {
        Location location = toLocation(dto.location());
        if (location == null) return null;

        return new ItemClueImp(
                dto.getUniqueIdentifier(),
                dto.clueOwnerUniqueIdentifier(),
                Component.text(dto.keyedDescribable().describable().namePlainText()),
                Component.text(dto.keyedDescribable().describable().descriptionPlainText()),
                dto.itemBytes(),
                location,
                investigationUuid
        );
    }

    /**
     * Writes what of the case is new or changed since it was last stored, in one transaction, after
     * any save of the same case still running.
     */
    @Override
    public @NotNull CompletableFuture<Void> saveAsync(@NotNull MurderInvestigationDto dto) {
        UUID id = dto.uniqueIdentifier();
        CompletableFuture<Void> save = savesInFlight.compute(id, (_, previous) ->
                (previous == null ? CompletableFuture.<Void>completedFuture(null) : previous.exceptionally(_ -> null))
                        .thenCompose(_ -> executeSaveWithRetry(dto, 0)));
        save.whenComplete((_, _) -> savesInFlight.remove(id, save));
        return save;
    }

    private @NotNull CompletableFuture<Void> executeSaveWithRetry(
            @NotNull MurderInvestigationDto dto,
            int retryCount
    ) {
        return writeChanges(dto)
                .handle((_, ex) -> {
                    if (ex == null) {
                        return CompletableFuture.<Void>completedFuture(null);
                    }

                    Throwable root = unwrapThrowable(ex);
                    if (retryCount < MAX_SAVE_RETRIES && isRetryableDatabaseFailure(root)) {
                        int nextRetry = retryCount + 1;
                        StyledLog.warn(plugin.getComponentLogger(), "Investigations", String.format(
                                "Retrying save for investigation %s (%d/%d) after transient DB error: %s",
                                dto.uniqueIdentifier(),
                                nextRetry,
                                MAX_SAVE_RETRIES,
                                root.getMessage()
                        ));

                        return database.after(SAVE_RETRY_DELAY)
                                .thenCompose(_ -> executeSaveWithRetry(dto, nextRetry));
                    }

                    return CompletableFuture.<Void>failedFuture(ex);
                })
                .thenCompose(f -> f);
    }

    private boolean isRetryableDatabaseFailure(@NotNull Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            // Check by explicit exception type first (most reliable)
            if (current instanceof SQLException sqlEx) {
                String sqlState = sqlEx.getSQLState();
                // SQLState class 08 = Connection exception (transient, retryable)
                if (sqlState != null && sqlState.startsWith("08")) {
                    return true;
                }
            }

            // Check class name as secondary fallback (less reliable but comprehensive)
            String className = current.getClass().getName();
            if (className.contains("CommunicationsException")
                    || className.contains("CJCommunicationsException")
                    || className.contains("SocketException")
                    || className.contains("TimeoutException")) {
                return true;
            }

            current = current.getCause();
        }
        return false;
    }

    private @NotNull Throwable unwrapThrowable(@NotNull Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current != current.getCause()) {
            current = current.getCause();
        }
        return current;
    }

    /**
     * Reads every module's rows and hands them to one builder per case. The base module's query
     * runs first, because its rows decide which cases there are; the other modules' queries then
     * run together on the database pool. Their rows are applied afterwards on one thread, in module
     * order, so no builder is written to by two threads and each ends exactly as a load of one
     * module after another leaves it.
     */
    public @NotNull CompletableFuture<Map<UUID, MurderInvestigationDtoBuilder>> loadBuildersAsync() {
        return loadBuilders(CaseScope.live());
    }

    /**
     * Reads one murder case off the database and builds it exactly as the boot builds it, voided or
     * not, for review. The case is not put into the game, and it is not remembered as stored: this
     * service saves only the cases it loaded at boot or registered since.
     *
     * @param caseId the case to read
     * @return the case, or empty when there is no murder case with this id or its rows are incomplete
     */
    public @NotNull CompletableFuture<Optional<MurderInvestigationDto>> loadOneDtoAsync(@NotNull UUID caseId) {
        return loadBuilders(CaseScope.one(caseId)).thenApply(builders -> {
            MurderInvestigationDtoBuilder builder = builders.get(caseId);
            if (builder == null) {
                return Optional.empty();
            }
            if (!builder.isComplete()) {
                logger.warning("Incomplete investigation data for " + caseId);
                return Optional.empty();
            }
            return Optional.of(builder.build());
        });
    }

    /**
     * Runs one load of every module for the cases in scope: the base module first, the rest
     * together, their rows applied in module order on one thread.
     */
    private @NotNull CompletableFuture<Map<UUID, MurderInvestigationDtoBuilder>> loadBuilders(
            @NotNull CaseScope scope) {
        Map<UUID, MurderInvestigationDtoBuilder> builders = new ConcurrentHashMap<>();
        InvestigationSaveModule base = modules.getFirst();
        return read(base, scope)
                .thenCompose(cases -> {
                    cases.applyTo(builders);
                    List<InvestigationSaveModule> rest = modules.subList(1, modules.size());
                    List<CompletableFuture<InvestigationSaveModule.Loaded>> reads =
                            rest.stream().map(module -> read(module, scope)).toList();
                    return CompletableFuture.allOf(reads.toArray(new CompletableFuture<?>[0]))
                            .thenApply(_ -> {
                                for (CompletableFuture<InvestigationSaveModule.Loaded> read : reads) {
                                    read.join().applyTo(builders);
                                }
                                return builders;
                            });
                });
    }

    private @NotNull CompletableFuture<InvestigationSaveModule.Loaded> read(
            @NotNull InvestigationSaveModule module,
            @NotNull CaseScope scope) {
        return module.loadAsync(scope).exceptionally(ex -> {
            logger.log(Level.SEVERE, String.format("Failed to load investigations in module %s", module.getModuleName()), ex);
            throw new RuntimeException("Load failed in module: " + module.getModuleName(), ex);
        });
    }

    /**
     * Writes what of the case is not yet stored, every module in module order - parent tables first,
     * for the foreign keys - in one transaction. What it wrote is recorded as stored only once the
     * transaction commits, so a save that fails, or a crash before the commit, leaves every row it
     * did not get to for the next save.
     */
    private CompletableFuture<Void> writeChanges(@NotNull MurderInvestigationDto dto) {
        UUID id = dto.uniqueIdentifier();
        StoredCaseRows known = storedRows.get(id);
        StoredCaseRows written = known == null ? StoredCaseRows.none() : known.copy();

        return database
                .batchTransaction(session -> {
                    for (InvestigationSaveModule module : modules) {
                        module.save(session, dto, written);
                    }
                })
                .thenRun(() -> storedRows.put(id, written))
                .exceptionally(ex -> {
                    logger.log(Level.SEVERE, "Failed to save investigation " + id, ex);
                    throw new RuntimeException("Save failed for investigation " + id, ex);
                });
    }

    /**
     * Gets the list of registered modules (for testing/debugging).
     */
    public @NotNull List<InvestigationSaveModule> getModules() {
        return modules;
    }
}
