package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity;

import com.destroystokyo.paper.profile.ProfileProperty;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import net.democracycraft.homelandSecurity.internal.service.ProfileServiceImp;
import net.democracycraft.homelandSecurity.internal.util.npc.MannequinNPCImp;
import net.democracycraft.homelandSecurity.internal.util.npc.PlayerSnapshot;
import net.democracycraft.homelandSecurity.internal.util.npc.Skins;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

public final class PlayerCorpseImp extends EntityCorpseImp<PlayerCorpseDto> implements PlayerCorpse {

    /**
     * Finds the skin of a corpse that was recorded without one, and keeps it where the corpse is
     * next loaded from, so it is looked up once rather than on every boot.
     */
    @FunctionalInterface
    public interface SkinRecovery {

        /** Looks nothing up. */
        SkinRecovery NONE = _ -> CompletableFuture.completedFuture(null);

        @NotNull CompletableFuture<@Nullable ProfileProperty> recover(@NotNull PlayerCorpseDto corpse);
    }

    private volatile PlayerCorpseDto data;

    private final KeyedDescribable keyedDescribable;

    /** The skin the body is built in, read when it is built, so a skin found late is the one it wears. */
    private final @NotNull AtomicReference<ProfileProperty> skin;
    private final @NotNull SkinRecovery skinRecovery;
    /** Set once the skin has been asked for: it is asked for once however often the corpse is shown. */
    private final @NotNull AtomicBoolean skinLookupStarted = new AtomicBoolean();

    public PlayerCorpseImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull Location location,
            @NotNull String name,
            @Nullable ProfileProperty skin,
            @NotNull SkinRecovery skinRecovery,
            @NotNull HomelandSecurity plugin
    ) {
        this(investigationUniqueIdentifier, entityUniqueIdentifier, corpseUniqueIdentifier, timeOfDeath,
                location, name, new AtomicReference<>(skin), skinRecovery, plugin);
    }

    private PlayerCorpseImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull Location location,
            @NotNull String name,
            @NotNull AtomicReference<ProfileProperty> skin,
            @NotNull SkinRecovery skinRecovery,
            @NotNull HomelandSecurity plugin
    ) {
        super(
                investigationUniqueIdentifier,
                EntityType.PLAYER,
                entityUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                location,
                () -> createNPC(
                        entityUniqueIdentifier,
                        name,
                        skin.get(),
                        location,
                        plugin
                )
        );
        this.skin = skin;
        this.skinRecovery = skinRecovery;
        data = PlayerCorpseDto.of(
                investigationUniqueIdentifier,
                entityUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                LocationDto.of(location),
                name,
                skin.get()
        );
        keyedDescribable = defineKeyedDescribable(Component.text(name));
    }

    public PlayerCorpseImp(
            @NotNull Player player,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull Location location,
            @NotNull TimestampDto timeOfDeath,
            @NotNull HomelandSecurity plugin
    ) {
        super(
                investigationUniqueIdentifier,
                player,
                corpseUniqueIdentifier,
                location,
                liveNPCFactory(player, plugin)
        );
        data = PlayerCorpseDto.of(investigationUniqueIdentifier, player.getUniqueId(), corpseUniqueIdentifier,
                timeOfDeath, LocationDto.of(location), player.getName(), Skins.of(player.getPlayerProfile()));
        keyedDescribable = defineKeyedDescribable(player.name());
        // Built from the snapshot, which grafts a Bedrock player's skin on by itself.
        this.skin = new AtomicReference<>(data.skin());
        this.skinRecovery = SkinRecovery.NONE;
    }

    /**
     * Looks up the skin of a corpse recorded without one, the first time anything shows it, and
     * wears it from then on. A corpse with a skin, or one already asked for, asks for nothing.
     * <p>
     * Best effort, like the Bedrock graft below: a body built before the skin arrives wears the
     * default skin until it is next built.
     */
    public void lookUpMissingSkin() {
        if (beginSkinLookup()) {
            skinRecovery.recover(data).thenAccept(found -> {
                if (found != null) {
                    wear(found);
                }
            });
        }
    }

    /**
     * Claims this corpse's one lookup for a caller that looks the skin up itself: the boot, which
     * asks for many at once and writes them back together.
     *
     * @return true when the corpse has no skin and nothing has asked for it yet
     */
    public boolean beginSkinLookup() {
        return skin.get() == null && skinLookupStarted.compareAndSet(false, true);
    }

    /** Wears a skin found after the corpse was made, in its record and in the body built from now on. */
    public void wear(@NotNull ProfileProperty found) {
        skin.set(found);
        PlayerCorpseDto current = data;
        data = PlayerCorpseDto.of(
                current.investigationUniqueIdentifier(),
                current.getEntityUniqueIdentifier(),
                current.getUniqueIdentifier(),
                current.getTimeOfDeath(),
                current.getLocation(),
                current.keyedDescribable().describable().namePlainText(),
                found);
    }

    /**
     * Captures the dying player's snapshot right now - skin, pose, position belong to the moment
     * of death - while deferring the NPC itself, which only enters the world when the scene needs
     * the body. Capturing the live player in the deferred call instead would read a possibly
     * offline player later.
     */
    private static @NotNull Supplier<NPC> liveNPCFactory(
            @NotNull Player player,
            @NotNull HomelandSecurity plugin
    ) {
        PlayerSnapshot snapshot = PlayerSnapshot.extractFromPlayer(player, false);

        // A Floodgate player's Bukkit profile carries no textures - their skin lives in the
        // Geyser layer, which is why a Bedrock victim's corpse came out skinless at creation but
        // fine after a restart (that path resolves through the profile service). Graft the skin
        // onto the snapshot asynchronously; the NPC is built lazily on first scene entry, so in
        // practice the skin lands before the body exists. Best effort: a viewer beating the
        // lookup sees the default skin until the body is next built, on the scene's next activation.
        if (snapshot.profile().getTextureProperties().isEmpty()
                && ProfileServiceImp.isBedrockId(player.getUniqueId())) {
            plugin.getProfileService().getSkin(player.getUniqueId()).thenAccept(skin -> {
                if (skin != null) {
                    snapshot.profile().setTextureProperties(List.of(Skins.toTextureProperty(skin)));
                }
            });
        }

        // Read when the body is built, so a skin grafted on in the meantime is the one it wears.
        return () -> new MannequinNPCImp(snapshot.profile().getUUID(), snapshot.profile().getName(),
                snapshot.location(), Skins.of(snapshot.profile()), plugin);
    }

    private static @NotNull NPC createNPC(
            @NotNull UUID entityUniqueIdentifier,
            @NotNull String name,
            @Nullable ProfileProperty skin,
            @NotNull Location location,
            @NotNull HomelandSecurity plugin
    ) {
        return new MannequinNPCImp(entityUniqueIdentifier, name, location, skin, plugin);
    }

    @Override
    public @NotNull CompletableFuture<String> getName() {
        // The name the player died with, the one the corpse shows.
        return CompletableFuture.completedFuture(data.keyedDescribable().describable().namePlainText());
    }

    @Override
    public @NotNull PlayerCorpseDto toDto() {
        return data;
    }

    @Override
    public void spawn(@NotNull Player player) {
        lookUpMissingSkin();
        getNPC().spawn(player);
    }

    @Override
    public void despawn(@NotNull Player player) {
        var spawned = getSpawnedNPC();
        if (spawned != null) {
            spawned.despawn(player);
        }
    }

    @Override
    public void destroy() {
        destroyNPC();
    }

    @Override
    public @NotNull KeyedDescribable getKeyedDescribable() {
        return keyedDescribable;
    }
}
