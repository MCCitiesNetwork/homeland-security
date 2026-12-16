package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public interface PlayerCorpse extends EntityCorpse<PlayerCorpseDto> {

    @NotNull CompletableFuture<String> name();
}
