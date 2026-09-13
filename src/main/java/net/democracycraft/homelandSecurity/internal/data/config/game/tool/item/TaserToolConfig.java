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
public class TaserToolConfig extends ItemToolConfig implements PlayerEffectToolConfig, PlayerCooldownToolConfig {

	private final double sprayDistance;

	private final String particle;

	private final double particleSpeed;

	private final int particleCount;

	private final List<String> potionEffectTypeIdentifiers;

	private final int effectMultiplier;

	private final double effectDurationMillis;
	private final long cooldownDurationMillis;

	public TaserToolConfig(
			@Nullable String nexoIdentifier,
			@NotNull String itemMaterial,
			@NotNull String itemNameMiniMessage,
			@NotNull List<String> itemLoreMiniMessage,
			boolean enchanted,
			@NotNull List<String> customModelDataComponentStrings,
			@NotNull String namespace,
			@NotNull String key,
			@NotNull String particle,
			@NotNull List<String> potionEffectTypeIdentifiers,
			double sprayDistance,
			double effectDurationMillis,
			long cooldownDurationMillis,
			double particleSpeed,
			int particleCount,
			int effectMultiplier
	) {
		super(nexoIdentifier, itemMaterial, itemNameMiniMessage, itemLoreMiniMessage, enchanted, customModelDataComponentStrings, namespace, key);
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
				settings.itemMaterial(),
				settings.itemNameMiniMessage(),
				settings.itemLoreMiniMessage(),
				settings.enchanted(),
				settings.customModelDataComponentStrings(),
				settings.namespace(),
				settings.key(),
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
	public double getEffectDurationMillis() {
		return effectDurationMillis;
	}

	@Override
	public long getCooldownDurationMillis() {
		return cooldownDurationMillis;
	}

	public double getSprayDistance() {
		return sprayDistance;
	}

	public @NotNull Particle getParticle() {
		Registry<Particle> registry = Registry.PARTICLE_TYPE;
		NamespacedKey key = NamespacedKey.fromString(particle);
		Particle resolvedParticle = key == null ? null : registry.get(key);
		if (resolvedParticle == null) {
			throw new IllegalArgumentException("Invalid particle name: " + particle + " in: " + this.getClass());
		}
		return resolvedParticle;
	}

	public double getParticleSpeed() {
		return particleSpeed;
	}

	public int getParticleCount() {
		return particleCount;
	}

	public int getEffectMultiplier() {
		return effectMultiplier;
	}

	public @NotNull List<PotionEffectType> getPotionEffectTypes() {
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


