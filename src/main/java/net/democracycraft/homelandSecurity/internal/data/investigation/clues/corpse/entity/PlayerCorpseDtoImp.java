package net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity;

import com.destroystokyo.paper.profile.ProfileProperty;
import net.democracycraft.homelandSecurity.api.data.DescribableDto;
import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.internal.data.DescribableDtoImp;
import net.democracycraft.homelandSecurity.internal.data.KeyedDescribableDtoImp;
import net.democracycraft.homelandSecurity.internal.util.npc.Skins;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.Serial;
import java.util.UUID;

public class PlayerCorpseDtoImp extends EntityCorpseDtoImp implements PlayerCorpseDto {

    @Serial
    private static final long serialVersionUID = 1L;

    // Kept as strings: ProfileProperty is not serializable.
    private final @Nullable String skinValue;
    private final @Nullable String skinSignature;

    public PlayerCorpseDtoImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID corpseId,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID entityUniqueIdentifier
    ) {
        super(corpseId, entityUniqueIdentifier, timeOfDeath, location, "PLAYER", investigationUniqueIdentifier);
        this.skinValue = null;
        this.skinSignature = null;
    }

    public PlayerCorpseDtoImp(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID corpseId,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID entityUniqueIdentifier,
            @Nullable String playerName,
            @Nullable ProfileProperty skin
    ) {
        super(corpseId, entityUniqueIdentifier, timeOfDeath, location, "PLAYER", investigationUniqueIdentifier, createPlayerKeyedDescribable(playerName));
        this.skinValue = skin == null ? null : skin.getValue();
        this.skinSignature = skin == null ? null : skin.getSignature();
    }

    @Override
    public @Nullable ProfileProperty skin() {
        return Skins.of(skinValue, skinSignature);
    }

    private static @NotNull KeyedDescribableDto createPlayerKeyedDescribable(@Nullable String playerName) {
        final String displayName = playerName != null && !playerName.isBlank() ? playerName : "Unknown Player";
        final String keyNamespace = "homelandsecurity";
        final String keyValue = "corpse_player";

        final DescribableDto describable = new DescribableDtoImp(
                displayName,
                "A corpse can be used as a clue."
        );

        return new KeyedDescribableDtoImp(keyNamespace, keyValue, describable);
    }

}
