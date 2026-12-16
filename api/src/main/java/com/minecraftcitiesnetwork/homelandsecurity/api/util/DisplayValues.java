package com.minecraftcitiesnetwork.homelandsecurity.api.util;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationSection;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Renders domain values as text meant for a player.
 * <p>
 * Placeholders used to be filled straight from Java: {@code status().name()} put
 * {@code NOT_REPORTED} on screen, {@code String.valueOf(boolean)} put {@code false}, and a
 * timestamp arrived as epoch milliseconds. Every one of those is an internal representation
 * leaking through the menu layer, in the same way raw UUIDs were.
 * <p>
 * Labels are configured in display-config.yml and applied here, so a value formats identically in
 * every menu, command and message that shows it - and translating the plugin is a config edit
 * rather than a code change. Values may carry MiniMessage markup: placeholders are substituted
 * before the template is parsed.
 *
 * @see PlayerNames
 * @see CaseReference
 */
public final class DisplayValues {

    private static final @NotNull MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final long MINUTE_MILLIS = 60_000L;
    private static final long HOUR_MILLIS = 60 * MINUTE_MILLIS;
    private static final long DAY_MILLIS = 24 * HOUR_MILLIS;
    private static final long MONTH_MILLIS = 30 * DAY_MILLIS;

    private static final @NotNull DateTimeFormatter DEFAULT_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private static volatile @NotNull Map<InvestigationStatus, String> statusLabels = Map.of();
    private static volatile @NotNull Map<InvestigationStatus, String> statusColors = Map.of();
    private static volatile @NotNull Map<DeathCause, String> deathCauseLabels = Map.of();
    private static volatile @NotNull Map<Hazard, String> hazardLabels = Map.of();
    private static volatile @NotNull Map<AttackType, String> attackTypeLabels = Map.of();
    private static volatile @NotNull String creatureAttackLabel = "";
    private static volatile @NotNull String yesText = "Yes";
    private static volatile @NotNull String noText = "No";
    private static volatile @NotNull DateTimeFormatter dateFormat = DEFAULT_DATE_FORMAT;

    private DisplayValues() {
    }

    /**
     * Applies display-config.yml. Any label left blank falls back to a readable form of the
     * constant name, so a config file missing a key never puts SCREAMING_CASE on screen.
     */
    public static void configure(
            @NotNull Map<InvestigationStatus, String> configuredStatusLabels,
            @NotNull Map<InvestigationStatus, String> configuredStatusColors,
            @NotNull Map<DeathCause, String> configuredDeathCauseLabels,
            @NotNull String configuredYesText,
            @NotNull String configuredNoText,
            @NotNull String configuredDateFormat
    ) {
        // Checked first: the fields below are replaced one by one, and a null halfway leaves a mix.
        Objects.requireNonNull(configuredStatusLabels, "configuredStatusLabels");
        Objects.requireNonNull(configuredStatusColors, "configuredStatusColors");
        Objects.requireNonNull(configuredDeathCauseLabels, "configuredDeathCauseLabels");
        Objects.requireNonNull(configuredYesText, "configuredYesText");
        Objects.requireNonNull(configuredNoText, "configuredNoText");
        Objects.requireNonNull(configuredDateFormat, "configuredDateFormat");
        statusLabels = copyOf(InvestigationStatus.class, configuredStatusLabels);
        statusColors = copyOf(InvestigationStatus.class, configuredStatusColors);
        deathCauseLabels = copyOf(DeathCause.class, configuredDeathCauseLabels);
        yesText = configuredYesText.isBlank() ? "Yes" : configuredYesText;
        noText = configuredNoText.isBlank() ? "No" : configuredNoText;
        dateFormat = parseDateFormat(configuredDateFormat);
    }

    /** What a status, hazard, death cause or section reads as when a value has none. */
    public static @NotNull String unknown() {
        return humanise("UNKNOWN");
    }

    /** {@link #unknown()} as a component, for a slot that takes one. */
    public static @NotNull Component unknownComponent() {
        return MINI_MESSAGE.deserialize(unknown());
    }

    /** The colour tag a row takes when its status is not known. */
    public static @NotNull String unknownColorTag() {
        return "<white>";
    }

    /**
     * The words, without any colour the label carries.
     * <p>
     * This is what a placeholder gets, because a placeholder's value is inserted as literal text -
     * markup in it would be shown rather than applied. A screen that can render the colour asks for
     * {@link #statusMarkup(InvestigationStatus)} instead.
     */
    public static @NotNull String status(@NotNull InvestigationStatus status) {
        return plain(statusMarkup(status));
    }

    /**
     * The label as configured, colour and all, for a caller that will parse it.
     */
    public static @NotNull String statusMarkup(@NotNull InvestigationStatus status) {
        String label = statusLabels.get(status);
        return label == null || label.isBlank() ? humanise(status.name()) : label;
    }

    /**
     * The label as a component, for a slot that takes one.
     */
    public static @NotNull Component statusComponent(@NotNull InvestigationStatus status) {
        return MINI_MESSAGE.deserialize(statusMarkup(status));
    }

    /**
     * The bare colour tag of a status - {@code <green>}, {@code <red>} - for a row that says the
     * status by tinting the case name instead of spending width on a status word. Composed into
     * templates before parsing, never bound as a value.
     */
    public static @NotNull String statusColorTag(@NotNull InvestigationStatus status) {
        String color = statusColors.get(status);
        return color == null || color.isBlank() ? "<white>" : color;
    }

    /** A copy of a configured map. Copied through its type, since {@code new EnumMap<>(map)} throws on an empty map. */
    private static <E extends Enum<E>> @NotNull Map<E, String> copyOf(@NotNull Class<E> type, @NotNull Map<E, String> configured) {
        Map<E, String> copy = new EnumMap<>(type);
        copy.putAll(configured);
        return copy;
    }

    /**
     * Applies the hazard names in display-config.yml. Apart from {@link #configure} so that adding
     * them changed no signature another plugin may already call.
     */
    public static void configureHazards(@NotNull Map<Hazard, String> configuredHazardLabels) {
        hazardLabels = copyOf(Hazard.class, configuredHazardLabels);
    }

    /**
     * Applies the attack kind names in display-config.yml. Apart from {@link #configure} for the
     * same reason as {@link #configureHazards}.
     *
     * @param configuredAttackTypeLabels the label of each kind of attack
     * @param configuredCreatureAttackLabel the label of a creature's attack, which nobody answers for
     *                                      and so is none of those kinds
     */
    public static void configureAttackTypes(@NotNull Map<AttackType, String> configuredAttackTypeLabels,
                                            @NotNull String configuredCreatureAttackLabel) {
        attackTypeLabels = copyOf(AttackType.class, configuredAttackTypeLabels);
        creatureAttackLabel = configuredCreatureAttackLabel;
    }

    /**
     * What kind of attack a hit was, as staff read it: a hazard by its own name, any other by the
     * configured label of its kind, without any colour the label carries. A gun reads as a
     * projectile here, since telling one apart needs the weapon's item; a caller that has told it
     * apart asks {@link #attackType(AttackType)} for {@link AttackType#FIREARM}.
     */
    public static @NotNull String attackType(@NotNull AttackDto attack) {
        if (attack instanceof HazardAttackDto hazardAttack) {
            return hazard(hazardAttack.hazard());
        }
        return kindOf(attack).map(DisplayValues::attackType)
                .orElseGet(() -> plain(creatureAttackLabel.isBlank() ? humanise("CREATURE") : creatureAttackLabel));
    }

    /** What a kind of attack is called, without any colour the label carries. */
    public static @NotNull String attackType(@NotNull AttackType type) {
        String label = attackTypeLabels.get(type);
        return plain(label == null || label.isBlank() ? humanise(type.name()) : label);
    }

    /**
     * The kind of an attack, told apart as the clue collector tells it: a blow with no item is a
     * pet's bite when somebody else answers for it and bare hands otherwise, and an entity's hit
     * somebody answers for was set off by them. Empty for a creature's hit, which nobody answers for.
     */
    private static @NotNull Optional<AttackType> kindOf(@NotNull AttackDto attack) {
        if (attack instanceof ProjectileAttackDto) {
            return Optional.of(AttackType.PROJECTILE);
        }
        if (attack instanceof WeaponAttackDto weapon) {
            return Optional.of(kindOfBlow(weapon));
        }
        if (attack instanceof AttackerAttackDto) {
            return Optional.of(AttackType.UNARMED);
        }
        if (attack instanceof EntityAttackDto) {
            return attack.answeringAttacker().isPresent() ? Optional.of(AttackType.EXPLOSIVE) : Optional.empty();
        }
        if (attack instanceof AnonymousProjectileAttackDto) {
            return Optional.of(AttackType.ANONYMOUS_PROJECTILE);
        }
        return Optional.of(AttackType.ANONYMOUS_MELEE);
    }

    private static @NotNull AttackType kindOfBlow(@NotNull WeaponAttackDto blow) {
        if (blow.weaponBytes().length > 0) {
            return AttackType.MELEE;
        }
        boolean aPetsBite = blow.answeringAttacker().filter(answering -> !answering.equals(blow.attackerUniqueIdentifier())).isPresent();
        return aPetsBite ? AttackType.BITE : AttackType.UNARMED;
    }

    /** What a hazard is called, without any colour the label carries. */
    public static @NotNull String hazard(@NotNull Hazard hazard) {
        String label = hazardLabels.get(hazard);
        return plain(label == null || label.isBlank() ? humanise(hazard.name()) : label);
    }

    public static @NotNull String deathCause(@NotNull DeathCause deathCause) {
        return plain(deathCauseMarkup(deathCause));
    }

    public static @NotNull String deathCauseMarkup(@NotNull DeathCause deathCause) {
        String label = deathCauseLabels.get(deathCause);
        return label == null || label.isBlank() ? humanise(deathCause.name()) : label;
    }

    public static @NotNull Component deathCauseComponent(@NotNull DeathCause deathCause) {
        return MINI_MESSAGE.deserialize(deathCauseMarkup(deathCause));
    }

    public static @NotNull String yesNo(boolean value) {
        return plain(yesNoMarkup(value));
    }

    public static @NotNull String yesNoMarkup(boolean value) {
        return value ? yesText : noText;
    }

    public static @NotNull String dateTime(long epochMilliUtc) {
        return dateFormat.format(Instant.ofEpochMilli(epochMilliUtc));
    }

    /**
     * How long ago something happened, worded for a reader rather than a clock.
     * <p>
     * Police work is driven by recency, and "3 hours ago" answers "is this still worth chasing"
     * in a way a timestamp does not. The relative wording is only kept while it stays useful:
     * past a month, "6 weeks ago" is vaguer than the date it replaces, so the date comes back.
     * A single unit throughout - "2 days ago", never "2 days 4 hours ago" - because the reader is
     * skimming a list for the outlier, not measuring.
     */
    public static @NotNull String since(long epochMilliUtc) {
        long elapsed = System.currentTimeMillis() - epochMilliUtc;

        // A clock skew or a row written a moment ago should read as now, not as a negative age.
        if (elapsed < MINUTE_MILLIS) {
            return "just now";
        }
        if (elapsed < HOUR_MILLIS) {
            return plural(elapsed / MINUTE_MILLIS, "minute");
        }
        if (elapsed < DAY_MILLIS) {
            return plural(elapsed / HOUR_MILLIS, "hour");
        }
        if (elapsed < MONTH_MILLIS) {
            return plural(elapsed / DAY_MILLIS, "day");
        }
        return dateTime(epochMilliUtc);
    }

    private static @NotNull String plural(long count, @NotNull String unit) {
        return count + " " + unit + (count == 1 ? "" : "s") + " ago";
    }

    /**
     * Drops any markup the label carries, leaving the words.
     * <p>
     * A label is allowed to be styled, and most places that show one cannot apply the style - a
     * value bound into a message is literal text by design, and a dialog title is not parsed per
     * value. Rendering then dropping the styling gives those places the words rather than the tags.
     */
    private static @NotNull String plain(@NotNull String markup) {
        return PlainTextComponentSerializer.plainText().serialize(MINI_MESSAGE.deserialize(markup));
    }

    /**
     * The name of a locked section as a player would say it, not as the enum spells it.
     */
    public static @NotNull String section(@NotNull InvestigationSection section) {
        return humanise(section.name());
    }

    /**
     * NOT_REPORTED becomes "Not reported". Only ever reached when a label is missing, so it is a
     * safety net rather than the intended output.
     */
    private static @NotNull String humanise(@NotNull String constantName) {
        String spaced = constantName.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private static @NotNull DateTimeFormatter parseDateFormat(@NotNull String pattern) {
        if (pattern.isBlank()) {
            return DEFAULT_DATE_FORMAT;
        }
        try {
            return DateTimeFormatter.ofPattern(pattern).withZone(ZoneId.systemDefault());
        } catch (IllegalArgumentException invalidPattern) {
            return DEFAULT_DATE_FORMAT;
        }
    }
}
