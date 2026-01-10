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

    private final NPC npc;

    public PlayerCorpseImp(UUID investigationUniqueIdentifier, UUID entityUniqueIdentifier, UUID corpseUniqueIdentifier, TimestampDto timeOfDeath, Location location, String name, @NotNull SkinDto skin) {
        super(investigationUniqueIdentifier, EntityType.PLAYER, entityUniqueIdentifier, corpseUniqueIdentifier, timeOfDeath, location);
        defineMojangService();
        data = PlayerCorpseDto.of(investigationUniqueIdentifier, entityUniqueIdentifier, corpseUniqueIdentifier, timeOfDeath, LocationDto.of(location));
        keyedDescribable = defineKeyedDescribable(Component.text(EntityType.PLAYER.name()));

        UserProfile userProfile = new UserProfile(entityUniqueIdentifier, name, List.of(new TextureProperty("textures",skin.value(), skin.signature())));

        PlayerSnapshot playerSnapshot = new PlayerSnapshot(userProfile, location, Map.of() /*Maybe add Inventory dto later*/);

        npc = PacketNPC.fromSnapshot(playerSnapshot);

    }

    public PlayerCorpseImp(Player player, UUID investigationUniqueIdentifier, UUID corpseUniqueIdentifier, Location location, TimestampDto timeOfDeath) {
        super(investigationUniqueIdentifier ,player, corpseUniqueIdentifier, location);
        defineMojangService();
        data = PlayerCorpseDto.of(investigationUniqueIdentifier, player, corpseUniqueIdentifier, LocationDto.of(location), timeOfDeath);
        keyedDescribable = defineKeyedDescribable(player.name());
        npc = PacketNPC.fromPlayer(player);
    }

    @Override
    public CompletableFuture<String> getName() {
        return mojangService.getName(getEntityUniqueIdentifier());
    }

    @Override
    public @NotNull PlayerCorpseDto toDto() {
        return data;
    }

    @Override
    public void spawn(Player player) {
        npc.spawn(player);
    }

    @Override
    public void despawn(Player player) {
        npc.despawn(player);
    }

    private void defineMojangService() {
        HomelandSecurity homelandSecurity = HomelandSecurity.getInstance();
        mojangService = homelandSecurity.getMojangService();
    }

    @Override
    public @NotNull KeyedDescribable getKeyedDescribable() {
        return keyedDescribable;
    }
}
