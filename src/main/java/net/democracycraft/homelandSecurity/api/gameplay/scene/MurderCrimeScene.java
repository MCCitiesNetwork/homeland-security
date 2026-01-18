package net.democracycraft.homelandSecurity.api.gameplay.scene;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public interface MurderCrimeScene extends CrimeScene<MurderInvestigation>{

    void activateBrushables();

    void deactivateBrushables();

    void sendBrushablePackets(@NotNull Player player);

}
