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
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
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

public class PlayerCorpseImp extends EntityCorpseImp<PlayerCorpseDto> implements PlayerCorpse {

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
                createNPC(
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
                PacketNPC.fromPlayer(player, plugin)
        );
        this.plugin = plugin;
        defineMojangService();
        data = PlayerCorpseDto.of(investigationUniqueIdentifier, player, corpseUniqueIdentifier, LocationDto.of(location), timeOfDeath);
        keyedDescribable = defineKeyedDescribable(player.name());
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
        getNPC().despawn(player);
    }

    @Override
    public void destroy() {
        getNPC().destroy();
    }

    private void defineMojangService() {;
        mojangService = plugin.getMojangService();
    }

    @Override
    public @NotNull KeyedDescribable getKeyedDescribable() {
        return keyedDescribable;
    }
}
