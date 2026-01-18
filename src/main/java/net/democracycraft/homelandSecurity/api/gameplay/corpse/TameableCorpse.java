package net.democracycraft.homelandSecurity.api.gameplay.corpse;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.TameableCorpseDto;
import net.kyori.adventure.text.Component;
import org.bukkit.DyeColor;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

public interface TameableCorpse extends EntityCorpse<TameableCorpseDto> {

    @NotNull Optional<DyeColor> getCollarColor();

    @NotNull UUID getTameableOwnerUniqueIdentifier();

    @NotNull Component getTameableName();

}

