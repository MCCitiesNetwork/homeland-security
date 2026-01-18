package net.democracycraft.homelandSecurity.internal.util.database.repo;

import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.DamageDto;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.TameableCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationFactory;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.PlayerCorpseImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.TameableCorpseImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.victim.MurderVictimImp;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseRegistry;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseService;
import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.InvestigationLoadContext;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.InvestigationLoadModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.MurderInvestigationDtoAssembler;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.modules.*;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.InvestigationManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.perpetrator.MurderPerpetratorImp;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.MurderPerpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.ItemClueImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

/** MySQL-backed persistence implementation.
 * <p>
 * Currently supports murder investigations only.
 */
public final class MySqlInvestigationPersistenceService implements InvestigationPersistenceService {

    private final MySQLManager mysql;
    private final DatabaseService databaseService;
    private final Logger logger;
    private final InvestigationManager investigationManager;
    private final HomelandSecurity plugin;

    private final List<InvestigationLoadModule> loadModules = List.of(
            new BaseInvestigationsLoadModule(),
            new MurderSubtypeLoadModule(),
            new FightLoadModule(),
            new DamagesLoadModule(),
            new ItemCluesLoadModule(),
            new CorpseCluesLoadModule()
    );

    public MySqlInvestigationPersistenceService(MySQLManager mysql, DatabaseService db, @NonNull HomelandSecurity plugin) {
        this.mysql = Objects.requireNonNull(mysql, "mysql");
        this.databaseService = Objects.requireNonNull(db, "db");
        this.investigationManager = Objects.requireNonNull(plugin.getInvestigationManager(), "investigationManager");
        this.plugin = plugin;
        this.logger = Logger.getLogger(MySqlInvestigationPersistenceService.class.getName());
    }

    @Override
    public @NonNull CompletableFuture<Void> loadAllAsync() {
        CompletableFuture<Void> future = new CompletableFuture<>();

        mysql.runAsync(() -> {
            int prev = Thread.currentThread().getPriority();
            try {
                try {
                    Thread.currentThread().setPriority(Thread.MIN_PRIORITY);
                } catch (SecurityException ignored) {
                }

                List<MurderInvestigationDto> dtos = mysql.withTransaction(conn -> {
                    InvestigationLoadContext investigationLoadContext = new InvestigationLoadContext();
                    DatabaseRegistry database = databaseService.cruds();

                    BaseInvestigationsLoadModule baseModule = new BaseInvestigationsLoadModule();
                    baseModule.prefetch(conn, database, List.of(), investigationLoadContext);

                    List<UUID> ids = investigationLoadContext.get(BaseInvestigationsLoadModule.INVESTIGATION_UUIDS);
                    if (ids == null || ids.isEmpty()) {
                        return List.of();
                    }

                    for (InvestigationLoadModule module : loadModules) {
                        if (module instanceof BaseInvestigationsLoadModule) continue;
                        module.prefetch(conn, database, ids, investigationLoadContext);
                    }

                    return MurderInvestigationDtoAssembler.assemble(investigationLoadContext);
                });

                if (dtos == null || dtos.isEmpty()) {
                    logger.info("Loaded 0 murder investigations from MySQL");
                    future.complete(null);
                    return;
                }

                // Register into manager (no persistence loop)
                int loaded = 0;
                for (MurderInvestigationDto dto : dtos) {
                    try {
                        MurderInvestigationImp investigation = toDomain(dto);
                        if (investigationManager instanceof InvestigationManagerImp imp) {
                            imp.addInvestigation(investigation, false);
                        } else {
                            investigationManager.addInvestigation(investigation);
                        }
                        loaded++;
                    } catch (Throwable t) {
                        logger.log(Level.SEVERE, "Failed to map DTO to domain investigation " + dto.uniqueIdentifier(), t);
                    }
                }

                logger.info("Loaded and registered " + loaded + " murder investigations into InvestigationManager");
                future.complete(null);
            } catch (Throwable t) {
                logger.log(Level.SEVERE, "Failed to load investigations", t);
                future.completeExceptionally(t);
            } finally {
                try {
                    Thread.currentThread().setPriority(prev);
                } catch (Throwable ignored) {
                }
            }
        });

        return future;
    }

    @Contract("_ -> new")
    private @NonNull MurderInvestigationImp toDomain(MurderInvestigationDto dto) {
        Objects.requireNonNull(dto, "dto");

        if (!(dto.corpse() instanceof EntityCorpseDto entityCorpseDto)) {
            throw new IllegalStateException("Unsupported corpse dto type: " + dto.corpse().getClass().getName());
        }
        UUID victimUuid = entityCorpseDto.getEntityUniqueIdentifier();

        // Determine crime/lethal location
        Location crimeLocation = resolveLethalLocation(dto.fight().getAttacks(), victimUuid);

        // Corpse
        Corpse<?> corpse = toCorpse(dto.corpse());
        @SuppressWarnings("unchecked")
        Corpse<EntityCorpseDto> typedCorpse = (Corpse<EntityCorpseDto>) corpse;

        // Victim + cause
        DeathCause cause = Objects.requireNonNull(dto.deathCause(), "dto.deathCause()");
        var victim = new MurderVictimImp(victimUuid, crimeLocation, typedCorpse, cause, List.copyOf(dto.fight().getAttacks()));

        // Perpetrators from fight
        Set<UUID> perpIds = MurderInvestigationFactory.resolvePerpetratorIds(dto.fight());
        Collection<MurderPerpetrator> perpetrators = perpIds.stream()
                .filter(Objects::nonNull)
                .filter(id -> !id.equals(victimUuid))
                .map(id -> (MurderPerpetrator) new MurderPerpetratorImp(id, crimeLocation, List.copyOf(dto.fight().getAttacks())))
                .toList();

        // Clues for investigation
        List<Clue<?>> clues = new ArrayList<>();

        // Keep same instance as victim corpse
        clues.add(corpse);

        for (var clueDto : dto.clues()) {
            if (clueDto instanceof ItemClueDto itemDto) {
                clues.add(toItemClue(itemDto, dto.uniqueIdentifier()));
            }
        }

        Component title = Component.text(dto.titlePlainText());
        InvestigationStatus status;
        try {
            status = InvestigationStatus.valueOf(dto.status());
        } catch (Exception e) {
            status = InvestigationStatus.NOT_REPORTED;
        }

        return new MurderInvestigationImp(
                dto.uniqueIdentifier(),
                victim,
                perpetrators,
                crimeLocation,
                title,
                status,
                dto.selfDefence(),
                clues,
                corpse,
                dto.fight()
        );
    }

    @Contract("_, _ -> new")
    private static @NonNull ItemClue toItemClue(@NonNull ItemClueDto dto, UUID investigationId) {
        var kd = dto.keyedDescribable();

        Location location = dto.location().asBukkitLocation();

        if (location == null) { throw  new IllegalStateException("location cant be null"); }


        return new ItemClueImp(
                dto.clueOwnerUniqueIdentifier(),
                PlainTextComponentSerializer.plainText().deserialize(kd.describable().namePlainText()),
                PlainTextComponentSerializer.plainText().deserialize(kd.describable().descriptionPlainText()),
                dto.itemBytes(),
                location,
                investigationId
        );
    }

    private static Location resolveLethalLocation(@NonNull Collection<DamageDto> attacks, UUID victimUuid) {
        for (DamageDto d : attacks) {
            if (d != null && victimUuid.equals(d.getVictimUniqueIdentifier()) && d.wasLethal()) {
                return d.getLocation().asBukkitLocation();
            }
        }
        // No lethal flag found, fallback to last known victim hit
        DamageDto last = null;
        for (DamageDto d : attacks) {
            if (d != null && victimUuid.equals(d.getVictimUniqueIdentifier())) last = d;
        }
        if (last != null) return last.getLocation().asBukkitLocation();
        throw new IllegalStateException("Unable to resolve crime location: no damages for victim=" + victimUuid);
    }

    @Contract("null -> fail")
    private @NonNull Corpse<?> toCorpse(CorpseDto corpseDto) {
        if (corpseDto instanceof PlayerCorpseDto playerCorpseDto) {
            MojangService<HomelandSecurity> ms = HomelandSecurity.getInstance().getMojangService();
            UUID entityUuid = playerCorpseDto.getEntityUniqueIdentifier();

            String name = ms.getName(entityUuid).join();
            if (name == null || name.isBlank()) {
                name = entityUuid.toString();
            }
            SkinDto skin = ms.getSkin(entityUuid).join();
            if (skin == null) {
                throw new IllegalStateException("MojangService returned null skin for uuid=" + entityUuid);
            }

            return new PlayerCorpseImp(
                    playerCorpseDto.investigationUniqueIdentifier(),
                    entityUuid,
                    playerCorpseDto.getUniqueIdentifier(),
                    playerCorpseDto.getTimeOfDeath(),
                    playerCorpseDto.location().asBukkitLocation(),
                    name,
                    skin,
                    plugin
            );
        }

        if (corpseDto instanceof TameableCorpseDto tameable) {
            NamespacedKey entityKey = NamespacedKey.fromString(tameable.getEntityType().toLowerCase(Locale.ROOT));
            if (entityKey == null) throw new IllegalStateException("Invalid entity type key: " + tameable.getEntityType());
            EntityType entityType = Registry.ENTITY_TYPE.get(entityKey);
            if (entityType == null) throw new IllegalStateException("Unknown entity type: " + tameable.getEntityType());

            DyeColor collar = "NONE".equalsIgnoreCase(tameable.getCollarColor()) ? null : DyeColor.valueOf(tameable.getCollarColor());

            return new TameableCorpseImp(
                    entityType,
                    tameable.investigationUniqueIdentifier(),
                    tameable.getTameableOwnerUniqueIdentifier(),
                    tameable.getEntityUniqueIdentifier(),
                    tameable.getUniqueIdentifier(),
                    tameable.getTimeOfDeath(),
                    tameable.location().asBukkitLocation(),
                    PlainTextComponentSerializer.plainText().deserialize(tameable.getPetSerializedComponentName()),
                    collar,
                    plugin
            );
        }

        throw new IllegalStateException("Unsupported corpse dto type: " + corpseDto.getClass().getName());
    }

    @Override
    public @NonNull CompletableFuture<Void> saveAsync(MurderInvestigationDto dto) {
        CompletableFuture<Void> future = new CompletableFuture<>();

        mysql.runAsync(() -> {
            int prev = Thread.currentThread().getPriority();
            try {
                try {
                    Thread.currentThread().setPriority(Thread.MIN_PRIORITY);
                } catch (SecurityException ignored) {
                }

                mysql.withTransaction(conn -> {
                    // Upsert base + subtype
                    databaseService.murderInvestigations().upsert(conn, dto, dto.uniqueIdentifier());

                    // Replace corpse clue snapshot
                    databaseService.snapshotReplace().deletePlayerCorpseClues(conn, dto.uniqueIdentifier());
                    databaseService.snapshotReplace().deleteTameableCorpseClues(conn, dto.uniqueIdentifier());
                    if (dto.corpse() instanceof TameableCorpseDto tameable) {
                        databaseService.tameableCorpseClue().insertSync(conn, dto.uniqueIdentifier(), tameable);
                    } else if (dto.corpse() instanceof PlayerCorpseDto playerCorpse) {
                        databaseService.playerCorpseClues().insertSync(conn, dto.uniqueIdentifier(), playerCorpse);
                    } else {
                        throw new IllegalStateException("Unsupported corpse dto type: " + dto.corpse().getClass().getName());
                    }

                    // Persist fight
                    databaseService.fights().upsert(conn, dto.uniqueIdentifier(), dto.fight());

                    // Replace damages snapshot
                    databaseService.snapshotReplace().deleteDamages(conn, dto.uniqueIdentifier());
                    for (var damage : dto.fight().getAttacks()) {
                        databaseService.damages().insert(conn, dto.uniqueIdentifier(), damage);
                    }

                    // Replace item clues snapshot
                    databaseService.snapshotReplace().deleteItemClues(conn, dto.uniqueIdentifier());
                    for (var clue : dto.clues()) {
                        if (clue instanceof ItemClueDto item) {
                            databaseService.itemClues().insertSync(conn, dto.uniqueIdentifier(), item);
                        }
                    }

                    return null;
                });

                future.complete(null);
            } catch (Throwable t) {
                logger.log(Level.SEVERE, "Failed to persist investigation " + dto.uniqueIdentifier(), t);
                future.completeExceptionally(t);
            } finally {
                try {
                    Thread.currentThread().setPriority(prev);
                } catch (Throwable ignored) {
                }
            }
        });

        return future;
    }
}
