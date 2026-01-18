package net.democracycraft.homelandSecurity.api;

import com.github.retrooper.packetevents.PacketEventsAPI;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.NPCManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableManager;
import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import org.jetbrains.annotations.NotNull;

public interface HomelandSecurityApi {

    @NotNull PacketBrushableManager getPacketBrushableManager();

    @NotNull InvestigationManager getInvestigationManager();

    @NotNull MojangService<HomelandSecurity> getMojangService();

    /** Database manager for persistence operations. */
    @NotNull MySQLManager getMySQLManager();


    @NotNull FightManager getFightManager();

    @NotNull
    public PacketEventsAPI<?> getPacketEventsAPI();

    static @NotNull HomelandSecurityApi getInstance() {
        return HomelandSecurity.getInstance();
    }

    @NotNull NPCManager getNPCManager();

}
