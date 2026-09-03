package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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

@Configurable(name = "GeneratedTaserToolConfig")
public class TaserToolConfig extends ItemToolConfig implements PlayerEffectToolConfig, PlayerCooldownToolConfig {

	@ConfigValue(fieldName = "sprayDistance", comment = "The distance/range of the taser prongs in blocks.")
	private final double sprayDistance;

	@ConfigValue(fieldName = "particle", comment = "Particle displayed when taser is used")
	private final String particle;

	@ConfigValue(fieldName = "particle-speed", comment = "The speed of the particles emitted by the taser.")
	private final double particleSpeed;

	@ConfigValue(fieldName = "particle-count", comment = "The number of particles emitted by the taser.")
	private final int particleCount;

	@ConfigValue(fieldName = "potion-effect-types", comment = "The potion effect types applied by the taser. Slowness to paralyze, weakness to prevent attacks.")
	private final List<String> potionEffectTypeIdentifiers;

	@ConfigValue(fieldName = "effect-multiplier", comment = "The potion effect multiplier for all taser effects. Level 4 Slowness practically roots the player.")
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
	public TaserToolConfig(@NotNull GeneratedTaserToolConfig config) {
		this(
				config.getNexoIdentifier(),
				config.getItemMaterial(),
				config.getItemNameMiniMessage(),
				config.getItemLoreMiniMessage(),
				config.isEnchanted(),
				config.getCustomModelDataComponentStrings(),
				config.getNamespace(),
				config.getKey(),
				config.getParticle(),
				config.getPotionEffectTypeIdentifiers(),
				config.getSprayDistance(),
				config.getEffectDurationMillis(),
				config.getCooldownDurationMillis(),
				config.getParticleSpeed(),
				config.getParticleCount(),
				config.getEffectMultiplier()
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


