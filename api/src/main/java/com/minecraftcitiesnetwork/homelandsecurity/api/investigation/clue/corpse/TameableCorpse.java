package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import net.kyori.adventure.text.Component;
import org.bukkit.DyeColor;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

public interface TameableCorpse extends EntityCorpse<TameableCorpseDto> {

    @NotNull Optional<DyeColor> collarColor();

    @NotNull UUID tameableOwnerUniqueIdentifier();

    @NotNull Component tameableName();

}

