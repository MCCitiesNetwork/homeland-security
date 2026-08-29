package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.internal.data.config.game.InvestigationCelebrationConfig;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * Plays the configured celebration for a detective who just closed a case as
 * {@code SOLVED}: the solve sound, an action bar and a burst of fireworks.
 * <p>
 * Everything here is cosmetic, so nothing it does may break the solve flow: a missing config, an
 * unloaded world or any runtime failure is swallowed (logged, at most) and the case stays solved.
 * Calls must come from the main thread — Bukkit entity spawning is not thread safe and this class
 * deliberately schedules nothing.
 *
 * @see InvestigationCelebrationConfig for the placeholders and switches
 */
public final class InvestigationCelebration {

    private InvestigationCelebration() {
    }

    /**
     * Celebrates a solved case for the detective who solved it.
     *
     * @param plugin        the plugin, source of the celebration config and the logger
     * @param detective     the detective who closed the case; the sound, action bar and fireworks
     *                      are all local to them
     * @param investigation the investigation that was just marked solved
     * @param victimName    the victim's resolved player name, for {@code %victim_name%}
     */
    public static void celebrateSolved(
            @NotNull HomelandSecurity plugin,
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @NotNull String victimName
    ) {
        InvestigationCelebrationConfig config;
        try {
            config = plugin.getInvestigationCelebrationConfig();
        } catch (IllegalStateException notLoadedYet) {
            // Configs are not up yet (degraded startup): stay silent rather than log per solve.
            return;
        }

        try {
            playSolveSound(detective, config);
            sendSolveActionBar(detective, investigation, victimName, config);
            launchFireworks(detective, config);
        } catch (RuntimeException celebrationFailure) {
            StyledLog.error(plugin.getComponentLogger(), "Investigations",
                    "Could not play the solve celebration for " + detective.getName() + " on investigation "
                            + investigation.getUniqueIdentifier() + ": " + celebrationFailure.getMessage(),
                    celebrationFailure);
        }
    }

    private static void playSolveSound(@NotNull Player detective, @NotNull InvestigationCelebrationConfig config) {
        Key soundKey = config.getSolveSound();
        if (soundKey == null) {
            return;
        }

        detective.playSound(Sound.sound(
                soundKey,
                Sound.Source.PLAYER,
                config.getSolveSoundVolume(),
                config.getSolveSoundPitch()
        ));
    }

    private static void sendSolveActionBar(
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @NotNull String victimName,
            @NotNull InvestigationCelebrationConfig config
    ) {
        Component actionBar = config.getSolveActionBar(Map.of(
                "%investigation_title%", PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()),
                "%victim_name%", victimName,
                "%progress%", String.valueOf(investigation.getDetectiveProgress(detective.getUniqueId()))
        ));
        if (actionBar == null) {
            return;
        }

        detective.sendActionBar(actionBar);
    }

    private static void launchFireworks(@NotNull Player detective, @NotNull InvestigationCelebrationConfig config) {
        int count = config.getFireworkCount();
        if (count <= 0) {
            return;
        }

        Location location = detective.getLocation();
        World world = location.getWorld();
        if (world == null) {
            return;
        }

        List<Color> colors = config.getFireworkColors();
        List<FireworkEffect.Type> types = config.getFireworkTypes();
        int power = config.getFireworkPower();

        // Color and shape cycle independently, so the two lists never have to line up.
        for (int index = 0; index < count; index++) {
            Color color = colors.get(index % colors.size());
            FireworkEffect.Type type = types.get(index % types.size());

            Firework firework = world.spawn(location, Firework.class);
            FireworkMeta meta = firework.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder().withColor(color).with(type).build());
            meta.setPower(power);
            firework.setFireworkMeta(meta);

            // A firework explosion hurts everything within about five blocks, and this one goes off
            // at the detective's feet. The mark is what CelebrationFireworkListener cancels the
            // damage on, so the burst stays pure decoration.
            firework.getPersistentDataContainer().set(
                    HomelandSecurityNamespacedKey.CELEBRATION_FIREWORK.getKey(),
                    PersistentDataType.BYTE,
                    (byte) 1);
        }
    }
}
