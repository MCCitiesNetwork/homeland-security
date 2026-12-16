package com.minecraftcitiesnetwork.homelandsecurity.api.tool.scanner;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.LocationTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.MenuTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerCooldownTool;
import org.bukkit.event.player.PlayerInteractEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;


public interface InvestigationScanner extends MenuTool<PlayerInteractEvent>, LocationTool<PlayerInteractEvent>, PlayerCooldownTool<PlayerInteractEvent> {

    @NotNull Optional<Investigation<?,?>> scanClue(@NotNull Clue<?> clue);

}
