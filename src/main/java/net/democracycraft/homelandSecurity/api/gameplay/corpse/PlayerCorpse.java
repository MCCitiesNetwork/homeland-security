package net.democracycraft.homelandSecurity.api.gameplay.corpse;

import net.democracycraft.homelandSecurity.api.data.corpse.EntityCorpseDto;

import java.util.concurrent.CompletableFuture;

public interface PlayerCorpse extends EntityCorpse<EntityCorpseDto>{

    CompletableFuture<String> getName();

}
