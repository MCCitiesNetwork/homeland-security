package net.democracycraft.homelandSecurity.api.gameplay.corpse;

import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public interface PlayerCorpse extends EntityCorpse<PlayerCorpseDto> {

    @NotNull CompletableFuture<String> getName();
}
