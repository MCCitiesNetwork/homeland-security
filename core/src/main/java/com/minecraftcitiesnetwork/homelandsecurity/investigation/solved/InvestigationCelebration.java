package com.minecraftcitiesnetwork.homelandsecurity.investigation.solved;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.kyori.adventure.sound.Sound;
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
import java.util.function.Supplier;
import java.util.logging.Logger;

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
     * @param logger        where a celebration that could not play is reported
     * @param detective     the detective who closed the case; the sound, action bar and fireworks
     *                      are all local to them
     * @param investigation the investigation that was just marked solved
     * @param victimName    the victim's resolved player name, for {@code %victim_name%}
     */
    public static void celebrateSolved(
            @NotNull Logger logger, @NotNull Supplier<InvestigationCelebrationConfig> investigationCelebrationConfig,
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @NotNull String victimName
    ) {
        InvestigationCelebrationConfig config;
        try {
            config = investigationCelebrationConfig.get();
        } catch (IllegalStateException notLoadedYet) {
            // Configs are not up yet (degraded startup): stay silent rather than log per solve.
            return;
        }

        try {
            playSolveSound(detective, config);
            sendSolveActionBar(detective, investigation, victimName, config);
            launchFireworks(detective, config);
        } catch (RuntimeException celebrationFailure) {
            StyledLog.error(logger, "Investigations", "Could not play the solve celebration for " + detective.getName() + " on investigation "
                            + investigation.uniqueIdentifier(), celebrationFailure);
        }
    }

    private static void playSolveSound(@NotNull Player detective, @NotNull InvestigationCelebrationConfig config) {
        config.solveSound().ifPresent(soundKey -> detective.playSound(Sound.sound(
                soundKey,
                Sound.Source.PLAYER,
                config.solveSoundVolume(),
                config.solveSoundPitch()
        )));
    }

    private static void sendSolveActionBar(
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @NotNull String victimName,
            @NotNull InvestigationCelebrationConfig config
    ) {
        config.getSolveActionBar(Map.of(
                "%investigation_title%", PlainTextComponentSerializer.plainText().serialize(investigation.title()),
                "%victim_name%", victimName,
                "%progress%", String.valueOf(investigation.getDetectiveProgress(detective.getUniqueId()))
        )).ifPresent(detective::sendActionBar);
    }

    private static void launchFireworks(@NotNull Player detective, @NotNull InvestigationCelebrationConfig config) {
        int count = config.fireworkCount();
        if (count <= 0) {
            return;
        }

        Location location = Positions.of(detective);
        World world = location.getWorld();
        if (world == null) {
            return;
        }

        List<Color> colors = config.fireworkColors();
        List<FireworkEffect.Type> types = config.fireworkTypes();
        int power = config.fireworkPower();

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
                    HomelandSecurityNamespacedKey.CELEBRATION_FIREWORK.key(),
                    PersistentDataType.BYTE,
                    (byte) 1);
        }
    }
}
