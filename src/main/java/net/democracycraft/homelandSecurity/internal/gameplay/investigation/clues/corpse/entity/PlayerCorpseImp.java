package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity;

import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import net.democracycraft.homelandSecurity.internal.service.ProfileServiceImp;
import net.democracycraft.homelandSecurity.internal.util.npc.PlayerSnapshot;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class PlayerCorpseImp extends EntityCorpseImp<PlayerCorpseDto> implements PlayerCorpse {

    private MojangService<HomelandSecurity> mojangService;

    private final PlayerCorpseDto data;

    private final KeyedDescribable keyedDescribable;

    private final HomelandSecurity plugin;

    public PlayerCorpseImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull Location location,
            @NotNull String name,
            @NotNull SkinDto skin,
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
                        skin,
                        location,
                        plugin
                )
        );
        this.plugin = plugin;
        defineMojangService();
        data = PlayerCorpseDto.of(
                investigationUniqueIdentifier,
                entityUniqueIdentifier,
                corpseUniqueIdentifier,
                timeOfDeath,
                LocationDto.of(location),
                name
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
        this.plugin = plugin;
        defineMojangService();
        data = PlayerCorpseDto.of(investigationUniqueIdentifier, player, corpseUniqueIdentifier, LocationDto.of(location), timeOfDeath);
        keyedDescribable = defineKeyedDescribable(player.name());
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
        // lookup sees the default skin until the corpse next spawns for someone.
        if (snapshot.profile().getTextureProperties().isEmpty()
                && ProfileServiceImp.isBedrockId(player.getUniqueId())) {
            plugin.getMojangService().getSkin(player.getUniqueId()).thenAccept(skin -> {
                if (skin != null) {
                    snapshot.profile().setTextureProperties(List.of(
                            new TextureProperty("textures", skin.value(), skin.signature())));
                }
            });
        }

        return () -> PacketNPC.fromSnapshot(snapshot, plugin);
    }

    private static @NotNull PacketNPC createNPC(
            @NotNull UUID entityUniqueIdentifier,
            @NotNull String name,
            @NotNull SkinDto skin,
            @NotNull Location location,
            @NotNull HomelandSecurity plugin
    ) {
        UserProfile userProfile = new UserProfile(
                entityUniqueIdentifier,
                name,
                List.of(
                        new TextureProperty(
                                "textures",
                                skin.value(),
                                skin.signature()
                        )
                )
        );
        PlayerSnapshot playerSnapshot = new PlayerSnapshot(userProfile, location, Map.of());
        return PacketNPC.fromSnapshot(playerSnapshot, plugin);
    }

    @Override
    public @NotNull CompletableFuture<String> getName() {
        return mojangService.getName(getEntityUniqueIdentifier());
    }

    @Override
    public @NotNull PlayerCorpseDto toDto() {
        return data;
    }

    @Override
    public void spawn(@NotNull Player player) {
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

    private void defineMojangService() {;
        mojangService = plugin.getMojangService();
    }

    @Override
    public @NotNull KeyedDescribable getKeyedDescribable() {
        return keyedDescribable;
    }
}
