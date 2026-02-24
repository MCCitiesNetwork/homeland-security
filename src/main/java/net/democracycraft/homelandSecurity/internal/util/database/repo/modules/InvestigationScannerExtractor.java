package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import org.bukkit.Location;

import java.util.Collection;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public class InvestigationScannerExtractor {

    private final HomelandSecurity plugin;

    public InvestigationScannerExtractor(HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    public CompletableFuture<Collection<Location>> extractLocations() {
        return plugin.getDatabaseBootstrap()
                .getInvestigationScannerLocationsDaoRepository()
                .loadAllAsync()
                .thenApply(locationDaos ->
                        locationDaos.stream().map(dao ->
                                        LocationDto.of(
                                                dao.getWorldUniqueIdentifier(),
                                                dao.getXCoordinate(),
                                                dao.getYCoordinate(),
                                                dao.getZCoordinate()
                                        ).asBukkitLocation())
                                .filter(Objects::nonNull)
                                .collect(Collectors.toList()));
    }
}
