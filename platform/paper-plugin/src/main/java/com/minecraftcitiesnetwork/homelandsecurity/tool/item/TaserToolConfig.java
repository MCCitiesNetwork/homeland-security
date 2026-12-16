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
public final class TaserToolConfig extends ItemToolConfig implements PlayerEffectToolConfig, PlayerCooldownToolConfig {

	private final double sprayDistance;

	private final @NotNull String particle;

	private final double particleSpeed;

	private final int particleCount;

	private final @NotNull List<String> potionEffectTypeIdentifiers;

	private final int effectMultiplier;

	private final double effectDurationMillis;
	private final long cooldownDurationMillis;

	public TaserToolConfig(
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
			@NotNull List<String> potionEffectTypeIdentifiers,
			double sprayDistance,
			double effectDurationMillis,
			long cooldownDurationMillis,
			double particleSpeed,
			int particleCount,
			int effectMultiplier
	) {
		super(nexoIdentifier, itemMaterial, itemNameMiniMessage, itemLoreMiniMessage, enchanted, customModelDataComponentStrings,
			namespace, key, nameMiniMessage, descriptionMiniMessage);
		this.sprayDistance = sprayDistance;
		this.particle = particle;
		this.particleSpeed = particleSpeed;
		this.particleCount = particleCount;
		this.potionEffectTypeIdentifiers = potionEffectTypeIdentifiers;
		this.effectMultiplier = effectMultiplier;
		this.effectDurationMillis = effectDurationMillis;
		this.cooldownDurationMillis = cooldownDurationMillis;
	}
	public TaserToolConfig(@NotNull TaserToolSettings settings) {
		this(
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
				settings.descriptionMiniMessage(),
				settings.particle(),
				settings.potionEffectTypeIdentifiers(),
				settings.sprayDistance(),
				settings.effectDurationMillis(),
				settings.cooldownDurationMillis(),
				settings.particleSpeed(),
				settings.particleCount(),
				settings.effectMultiplier()
		);
	}

	@Override
	public double effectDurationMillis() {
		return effectDurationMillis;
	}

	@Override
	public long cooldownDurationMillis() {
		return cooldownDurationMillis;
	}

	public double sprayDistance() {
		return sprayDistance;
	}

	/** The particle the taser shows, or empty when the name is blank or not a particle; the load has said which. */
	public @NotNull Optional<Particle> particle() {
		return ParticleNames.of(particle);
	}

	public double particleSpeed() {
		return particleSpeed;
	}

	public int particleCount() {
		return particleCount;
	}

	public int effectMultiplier() {
		return effectMultiplier;
	}

	public @NotNull List<PotionEffectType> potionEffectTypes() {
		List<PotionEffectType> effectTypes = new ArrayList<>();
		Registry<PotionEffectType> registry = Registry.POTION_EFFECT_TYPE;

		for (String potionEffectTypeIdentifier : potionEffectTypeIdentifiers) {
			NamespacedKey key = NamespacedKey.fromString(potionEffectTypeIdentifier);
			PotionEffectType effectType = key == null ? null : registry.get(key);
			if (effectType == null) {
				throw new IllegalArgumentException("Invalid potion effect type for taser: " + potionEffectTypeIdentifier);
			}
			effectTypes.add(effectType);
		}

		return effectTypes;
	}
}


