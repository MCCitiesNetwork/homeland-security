package net.democracycraft.homelandSecurity.src.gameplay.corpse;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.vault.api.service.MojangService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class PlayerCorpseImp extends EntityCorpseImp<EntityCorpseDto> implements PlayerCorpse {

    private HomelandSecurity homelandSecurity;

    private MojangService mojangService;

    private final EntityCorpseDto data;

    private final KeyedDescribable keyedDescribable;

    public PlayerCorpseImp(EntityType entityType, UUID entityUniqueIdentifier, UUID corpseUniqueIdentifier, TimestampDto timeOfDeath, Location location) {
        super(entityType, entityUniqueIdentifier, corpseUniqueIdentifier, timeOfDeath, location);
        defineMojangService();
        data = EntityCorpseDto.of(entityUniqueIdentifier, entityType.name(), LocationDto.of(location));
        keyedDescribable = defineKeyedDescribable(Component.text(entityType.name()));
    }

    public PlayerCorpseImp(Player player){
        super(player);
        defineMojangService();
        data = EntityCorpseDto.of(player);
        keyedDescribable = defineKeyedDescribable(player.name());
    }

    private void defineMojangService() {
        homelandSecurity = HomelandSecurity.getInstance();
        if(homelandSecurity != null)
            mojangService = homelandSecurity.getMojangService();
    }

    @Override
    public CompletableFuture<String> getName() {
        CompletableFuture<String> future = new CompletableFuture<>();

        if(mojangService == null) return CompletableFuture.completedFuture(null);

        new BukkitRunnable() {
            @Override
            public void run() {
                String name = mojangService.getUsername(getEntityUniqueIdentifier());

                Bukkit.getScheduler().runTask(homelandSecurity, () -> future.complete(name));
            }
        }.runTaskAsynchronously(homelandSecurity);

        return future;
    }

    @Override
    public EntityCorpseDto toDto() {
        return data;
    }

    @Override
    public void spawn() {

    }

    @Override
    public void despawn() {

    }
}
