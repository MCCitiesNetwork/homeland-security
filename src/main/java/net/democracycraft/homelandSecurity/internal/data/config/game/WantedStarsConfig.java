package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.jetbrains.annotations.NotNull;

/**
 * How a wanted level reads to somebody who is not looking at a police screen: as stars.
 * <p>
 * Wanted level is an unbounded integer, which is the right shape for sentencing arithmetic and the
 * wrong shape for a scoreboard - nobody reads "wanted level 14" as worse than "wanted level 9" at a
 * glance, and there is no ceiling to compare it against. Stars give it a scale with a top, so a
 * player is somewhere between clean and as wanted as it gets.
 * <p>
 * The conversion rounds up: any wanted level inside a star's band shows that whole star, so at two
 * points per star one point already reads as one star and three as two. A wanted player is never
 * shown as clean. Only earned stars are rendered - there is no row of hollow ones - which lets an
 * unwanted player's line collapse to nothing rather than sit there empty.
 *
 * @see net.democracycraft.homelandSecurity.internal.service.WantedStarsPlaceholders
 */
@Configurable(name = "GeneratedWantedStarsConfig")
public class WantedStarsConfig {

    /** Wanted points per star when the configured value is missing or nonsensical. */
    private static final int DEFAULT_POINTS_PER_STAR = 2;

    /** Stars at the top of the scale when the configured value is missing or nonsensical. */
    private static final int DEFAULT_MAXIMUM_STARS = 5;

    /** The glyph used when the configured one is blank, so the placeholder is never silently empty. */
    private static final String DEFAULT_STAR = "<gold>★</gold>";

    /**
     * Rendered star strings by star count, index 0 being none. Precomputed because a placeholder is
     * resolved several times a second for every player on a scoreboard, and there are only ever
     * {@code maximum-stars + 1} possible answers.
     */
    private final String[] renderedByStarCount;

    @ConfigValue(fieldName = "enabled", comment = "Whether the star placeholders answer at all. False makes %hs_wanted_stars% empty for everyone, which is the way to hide the display without removing it from a scoreboard config.")
    private final boolean enabled;

    @ConfigValue(fieldName = "points-per-star", comment = "Wanted points a full star stands for. Rounds up, so at 2 a player on 1 point already shows one star and 3 points shows two. Zero or less is refused and reads as 2, since dividing by it would earn infinite stars.")
    private final int pointsPerStar;

    @ConfigValue(fieldName = "maximum-stars", comment = "Stars at the top of the scale. Any wanted level at or above points-per-star times this shows a full row and goes no higher.")
    private final int maximumStars;

    @ConfigValue(fieldName = "star", comment = "MiniMessage for one earned star, repeated once per star. Serialized to legacy colour codes on the way out, because that is what scoreboard and tab-list plugins colour by.")
    private final String star;

    @ConfigValue(fieldName = "none", comment = "MiniMessage shown when a player has no stars at all. Leave empty - the default - so an unwanted player's line collapses to nothing; set it to a word like '<gray>Clean' to always show something.")
    private final String none;

    public WantedStarsConfig(
            boolean enabled,
            int pointsPerStar,
            int maximumStars,
            @NotNull String star,
            @NotNull String none
    ) {
        this.enabled = enabled;
        this.pointsPerStar = pointsPerStar;
        this.maximumStars = maximumStars;
        this.star = star;
        this.none = none;
        this.renderedByStarCount = render();
    }

    /**
     * Adapter constructor. Warns about values that would render a scale nobody can read, because
     * the placeholder would still answer - with the wrong number of stars, or none at all.
     */
    public WantedStarsConfig(@NotNull GeneratedWantedStarsConfig generated, @NotNull ComponentLogger logger) {
        this(
                generated.isEnabled(),
                generated.getPointsPerStar(),
                generated.getMaximumStars(),
                generated.getStar() == null ? "" : generated.getStar(),
                generated.getNone() == null ? "" : generated.getNone()
        );

        if (!enabled) {
            return;
        }
        if (pointsPerStar <= 0) {
            StyledLog.warn(logger, "WantedStars",
                    "wanted-stars-config.yml has points-per-star=" + pointsPerStar
                            + ", which would earn a star for no wanted points at all. Using "
                            + DEFAULT_POINTS_PER_STAR + " until a positive value is set.");
        }
        if (maximumStars <= 0) {
            StyledLog.warn(logger, "WantedStars",
                    "wanted-stars-config.yml has maximum-stars=" + maximumStars
                            + ", which would show no stars however wanted a player is. Using "
                            + DEFAULT_MAXIMUM_STARS + " until a positive value is set.");
        }
        if (star.isBlank()) {
            StyledLog.warn(logger, "WantedStars",
                    "wanted-stars-config.yml has a blank star, so every wanted player would render as "
                            + "nothing. Using the default star until one is set.");
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Never zero or negative: dividing the wanted level by it has to give a finite answer. */
    public int getPointsPerStar() {
        return pointsPerStar > 0 ? pointsPerStar : DEFAULT_POINTS_PER_STAR;
    }

    /** Never zero or negative: a scale with no top has nothing to compare a player against. */
    public int getMaximumStars() {
        return maximumStars > 0 ? maximumStars : DEFAULT_MAXIMUM_STARS;
    }

    /**
     * How many stars a wanted level is worth, rounded up and capped.
     *
     * @param wantedPoints the wanted level; a negative one is read as none
     * @return between zero and {@link #getMaximumStars()} inclusive; never zero for a wanted player
     */
    public int starsFor(int wantedPoints) {
        if (wantedPoints <= 0) {
            return 0;
        }
        return Math.min(getMaximumStars(), Math.ceilDiv(wantedPoints, getPointsPerStar()));
    }

    /**
     * The star string for a wanted level, ready to hand to a placeholder consumer.
     *
     * @param wantedPoints the wanted level
     * @return legacy-coloured text, empty when the display is off or the player has no stars and
     *         {@code none} is blank
     */
    public @NotNull String render(int wantedPoints) {
        if (!enabled) {
            return "";
        }
        return renderedByStarCount[starsFor(wantedPoints)];
    }

    /**
     * Builds every possible answer once.
     * <p>
     * Serialized to legacy section codes rather than left as MiniMessage: a placeholder's value is
     * a plain string, and the scoreboard, tab-list and nametag plugins that read one colour by
     * legacy codes. MiniMessage tags would arrive on screen as their own source text.
     */
    private @NotNull String[] render() {
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacySection();
        Component oneStar = MiniMessageUtil.parseOrPlain(star.isBlank() ? DEFAULT_STAR : star);

        String[] rendered = new String[getMaximumStars() + 1];
        rendered[0] = legacy.serialize(MiniMessageUtil.parseOrPlain(none));

        Component row = Component.empty();
        for (int stars = 1; stars < rendered.length; stars++) {
            row = row.append(oneStar);
            rendered[stars] = legacy.serialize(row);
        }
        return rendered;
    }
}
