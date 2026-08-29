/**
package net.democracycraft.homelandSecurity.api.util.npc;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.npc.MannequinNPCImp;
import net.democracycraft.homelandSecurity.internal.util.npc.PlayerSnapshot;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

public interface MannequinNPC extends EntityNPC<Mannequin> {

    @NotNull PlayerSnapshot getSnapshot();

    @NotNull
    @Contract("_,_ -> new")
    static MannequinNPC fromPlayer(@NotNull Player player, @NotNull HomelandSecurity plugin){
        return new MannequinNPCImp(PlayerSnapshot.extractFromPlayer(player, false), plugin);
    }

    @NotNull
    @Contract("_,_ -> new")
    static MannequinNPC fromSnapshot(@NotNull PlayerSnapshot snapshot, @NotNull HomelandSecurity plugin){
        return new MannequinNPCImp(snapshot, plugin);
    }
}
 **/
