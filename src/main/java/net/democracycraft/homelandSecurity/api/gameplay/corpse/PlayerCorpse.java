package net.democracycraft.homelandSecurity.api.gameplay.corpse;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;

import java.util.concurrent.CompletableFuture;

public interface PlayerCorpse extends EntityCorpse<PlayerCorpseDto> {

    CompletableFuture<String> getName();


}
