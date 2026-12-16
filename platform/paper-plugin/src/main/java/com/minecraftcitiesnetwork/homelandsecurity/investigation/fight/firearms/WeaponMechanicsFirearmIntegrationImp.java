package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.firearms;

import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FirearmIntegration;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PendingWeaponHits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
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

    private final @NotNull WeaponMechanicsShotListener listener;

    public WeaponMechanicsFirearmIntegrationImp(@NotNull Plugin plugin,
                                                @NotNull PendingWeaponHits hits,
                                                @NotNull ShotIntentPipeline pipeline) {
        Objects.requireNonNull(plugin, "plugin");
        this.listener = new WeaponMechanicsShotListener(hits, pipeline, Bukkit::getCurrentTick);
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
    }

    @Override
    public @NotNull String pluginName() {
        return "WeaponMechanics";
    }

    @Override
    public int shotsInFlight() {
        return listener.shotsInFlight();
    }
}
