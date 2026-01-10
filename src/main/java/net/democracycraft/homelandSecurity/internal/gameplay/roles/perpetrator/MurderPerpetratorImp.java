package net.democracycraft.homelandSecurity.internal.gameplay.roles.perpetrator;

import net.democracycraft.homelandSecurity.api.data.damage.DamageDto;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.MurderPerpetrator;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Concrete {@link MurderPerpetrator} implementation.
 */
public final class MurderPerpetratorImp extends PerpetratorImp implements MurderPerpetrator {

    private final List<DamageDto> attacks;

    public MurderPerpetratorImp(@NotNull UUID uniqueIdentifier,
                                @NotNull Location locationAtCrime,
                                @NotNull List<DamageDto> attacks) {
        super(uniqueIdentifier, locationAtCrime);
        this.attacks = List.copyOf(Objects.requireNonNull(attacks, "attacks"));
    }

    @Override
    public @NotNull List<DamageDto> attacks() {
        return attacks;
    }
}
