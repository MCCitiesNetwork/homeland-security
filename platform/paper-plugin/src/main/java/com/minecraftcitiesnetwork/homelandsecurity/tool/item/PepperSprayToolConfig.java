package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.tool.PlayerCooldownToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.tool.PlayerEffectToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.config.ParticleNames;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@SuppressWarnings("serial")
public final class PepperSprayToolConfig extends ItemToolConfig implements PlayerEffectToolConfig, PlayerCooldownToolConfig {

    private final double sprayDistance;

    private final double effectDurationMillis;

    private final long toolCooldownDurationMillis;

    private final @NotNull String particle;

    private final double particleSpeed;

    private final int particleCount;

    private final @NotNull List<String> potionEffectTypes;

    private final int effectMultiplier;

    public PepperSprayToolConfig(
            @NotNull String nexoIdentifier,
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key,
            @NotNull String nameMiniMessage,
            @NotNull String descriptionMiniMessage,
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
                key,
                nameMiniMessage,
                descriptionMiniMessage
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
                DrivenItemDtoImp.presentUnlessNexo(settings::itemMaterial, settings::nexoIdentifier, "item-material",
                        settings.namespace(), settings.key()),
                DrivenItemDtoImp.presentUnlessNexo(settings::itemNameMiniMessage, settings::nexoIdentifier, "item-name-mini-message",
                        settings.namespace(), settings.key()),
                settings.itemLoreMiniMessage(),
                settings.enchanted(),
                settings.customModelDataComponentStrings(),
                settings.namespace(),
                settings.key(),
                settings.nameMiniMessage(),
                settings.descriptionMiniMessage()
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
    public double effectDurationMillis() {
        return effectDurationMillis;
    }

    public double sprayDistance() {
        return sprayDistance;
    }

    public double particleSpeed() {
        return particleSpeed;
    }

    public int particleCount() {
        return particleCount;
    }

    public int effectMultiplier(){
        return effectMultiplier;
    }

    @Override
    public long cooldownDurationMillis() {
        return toolCooldownDurationMillis;
    }

    /** The particle the spray shows, or empty when the name is blank or not a particle; the load has said which. */
    public @NotNull Optional<Particle> particle() {
        return ParticleNames.of(particle);
    }

    public @NotNull List<PotionEffectType> potionEffectTypes(){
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
