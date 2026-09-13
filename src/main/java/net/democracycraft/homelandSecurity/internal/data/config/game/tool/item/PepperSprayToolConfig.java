package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import net.democracycraft.homelandSecurity.internal.data.config.game.tool.PlayerCooldownToolConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.PlayerEffectToolConfig;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("serial")
public class PepperSprayToolConfig extends ItemToolConfig implements PlayerEffectToolConfig, PlayerCooldownToolConfig {

    private final double sprayDistance;

    private final double effectDurationMillis;

    private final long toolCooldownDurationMillis;

    private final String particle;

    private final double particleSpeed;

    private final int particleCount;

    private final List<String> potionEffectTypes;

    private final int effectMultiplier;

    public PepperSprayToolConfig(
            @Nullable String nexoIdentifier,
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key,
            @NotNull String particle,
            @NotNull List<String> potionEffectTypes,
            double sprayDistance,
            double effectDurationMillis,
            long toolCooldownDurationMillis,
            double particleSpeed,
            int particleCount, int effectMultiplier
    ) {
        super(
                nexoIdentifier,
                itemMaterial,
                itemNameMiniMessage,
                itemLoreMiniMessage,
                enchanted,
                customModelDataComponentStrings,
                namespace,
                key
        );
        this.sprayDistance = sprayDistance;
        this.effectDurationMillis = effectDurationMillis;
        this.toolCooldownDurationMillis = toolCooldownDurationMillis;
        this.particle = particle;
        this.particleSpeed = particleSpeed;
        this.particleCount = particleCount;
        this.potionEffectTypes = potionEffectTypes;
        this.effectMultiplier = effectMultiplier;
    }

    public PepperSprayToolConfig(@NotNull PepperSprayToolSettings settings) {
        super(
                settings.nexoIdentifier(),
                settings.itemMaterial(),
                settings.itemNameMiniMessage(),
                settings.itemLoreMiniMessage(),
                settings.enchanted(),
                settings.customModelDataComponentStrings(),
                settings.namespace(),
                settings.key()
        );
        this.sprayDistance = settings.sprayDistance();
        this.effectDurationMillis = settings.effectDurationMillis();
        this.toolCooldownDurationMillis = settings.cooldownDurationMillis();
        this.particle = settings.particle();
        this.particleSpeed = settings.particleSpeed();
        this.particleCount = settings.particleCount();
        this.potionEffectTypes = settings.potionEffectTypes();
        this.effectMultiplier = settings.effectMultiplier();
    }


    @Override
    public double getEffectDurationMillis() {
        return effectDurationMillis;
    }

    public double getSprayDistance() {
        return sprayDistance;
    }

    public double getParticleSpeed() {
        return particleSpeed;
    }

    public int getParticleCount() {
        return particleCount;
    }

    public int getEffectMultiplier(){
        return effectMultiplier;
    }

    @Override
    public long getCooldownDurationMillis() {
        return toolCooldownDurationMillis;
    }

    public @NotNull Particle getParticle() {
        Registry<Particle> particleRegistry = Registry.PARTICLE_TYPE;

        var invalidParticleException = new IllegalArgumentException("Invalid particle name: " + particle + " in: " + this.getClass());

        var namespacedKey = NamespacedKey.fromString(particle);

        if (namespacedKey == null) {
            throw invalidParticleException;
        }

        var particle = particleRegistry.get(namespacedKey);

        if (particle == null) {
            throw invalidParticleException;
        }

        return particle;
    }

    public @NotNull List<PotionEffectType> getPotionEffectTypes(){
        List<PotionEffectType> effectTypes = new ArrayList<>();

        var potionEffectTypeRegistry = Registry.POTION_EFFECT_TYPE;

        for (String potionEffectType : potionEffectTypes) {

            var potionEffectException = new IllegalArgumentException("Invalid potion effect type for pepper spray: " + potionEffectType);

            var namespacedKey = NamespacedKey.fromString(potionEffectType);

            if (namespacedKey == null){
                throw potionEffectException;
            }

            var effectType = potionEffectTypeRegistry.get(namespacedKey);

            if(effectType == null){
                throw potionEffectException;
            }

            effectTypes.add(effectType);
        }

        return effectTypes;
    }
}
