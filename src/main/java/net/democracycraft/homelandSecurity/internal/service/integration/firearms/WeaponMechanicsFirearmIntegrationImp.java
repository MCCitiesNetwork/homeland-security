package net.democracycraft.homelandSecurity.internal.service.integration.firearms;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.FirearmIntegration;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.PendingWeaponHits;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentPipeline;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * WeaponMechanics is installed: every shot, hit and projectile end it reports is listened to.
 * <p>
 * This class must only be constructed when WeaponMechanics is installed. It constructs
 * {@link WeaponMechanicsShotListener}, which is the one class that imports {@code me.deecaad}
 * types, and registering that listener makes the server resolve every event type it handles.
 */
public class WeaponMechanicsFirearmIntegrationImp implements FirearmIntegration {

    private final WeaponMechanicsShotListener listener;

    public WeaponMechanicsFirearmIntegrationImp(@NotNull HomelandSecurity plugin,
                                                @NotNull PendingWeaponHits hits,
                                                @NotNull ShotIntentPipeline pipeline) {
        Objects.requireNonNull(plugin, "plugin");
        this.listener = new WeaponMechanicsShotListener(hits, pipeline, Bukkit::getCurrentTick);
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
    }

    @Override
    public String pluginName() {
        return "WeaponMechanics";
    }

    @Override
    public int shotsInFlight() {
        return listener.shotsInFlight();
    }
}
