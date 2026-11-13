package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.internal.data.DescribableDtoImp;
import net.democracycraft.homelandSecurity.internal.data.KeyedDescribableDtoImp;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * The columns every clue table has: {@code item_clues}, {@code player_corpse_clues} and
 * {@code tameable_corpse_clues}. Each row is built from these and gives them back, so the clue
 * modules convert them in one place.
 * <p>
 * Not stored as such: the rows stay flat, one component per column, for MyBatis to fill.
 */
public record ClueColumns(
        @NotNull String keyName,
        @NotNull String namespace,
        @NotNull String name,
        @NotNull String description,
        @NotNull UUID investigationUuid,
        @NotNull UUID clueUniqueIdentifier,
        @NotNull String clueType,
        @NotNull UUID worldUniqueIdentifier,
        double clueXLocation,
        double clueYLocation,
        double clueZLocation
) {

    /** The shared columns of a clue saved under this case and type. */
    public static @NotNull ClueColumns of(@NotNull UUID investigationUuid, @NotNull ClueDto clue,
                                          @NotNull String clueType) {
        KeyedDescribableDto keyed = clue.keyedDescribable();
        LocationDto location = clue.location();
        return new ClueColumns(
                keyed.keyValue(),
                keyed.keyNamespace(),
                keyed.describable().namePlainText(),
                keyed.describable().descriptionPlainText(),
                investigationUuid,
                clue.getUniqueIdentifier(),
                clueType,
                location.world(),
                location.x(),
                location.y(),
                location.z());
    }

    public @NotNull LocationDto location() {
        return LocationDto.of(worldUniqueIdentifier, clueXLocation, clueYLocation, clueZLocation);
    }

    public @NotNull KeyedDescribableDto keyedDescribable() {
        return new KeyedDescribableDtoImp(namespace, keyName, new DescribableDtoImp(name, description));
    }
}
