package com.minecraftcitiesnetwork.homelandsecurity.role.perpetrator;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.MurderPerpetrator;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Concrete {@link MurderPerpetrator} implementation.
 */
public final class MurderPerpetratorImp extends PerpetratorImp implements MurderPerpetrator {

    private final @NotNull List<AttackDto> attacks;

    public MurderPerpetratorImp(@NotNull UUID uniqueIdentifier,
                                @NotNull Location locationAtCrime,
                                @NotNull List<AttackDto> attacks) {
        super(uniqueIdentifier, locationAtCrime);
        this.attacks = List.copyOf(Objects.requireNonNull(attacks, "attacks"));
    }

    @Override
    public @NotNull List<AttackDto> attacks() {
        return attacks;
    }
}
