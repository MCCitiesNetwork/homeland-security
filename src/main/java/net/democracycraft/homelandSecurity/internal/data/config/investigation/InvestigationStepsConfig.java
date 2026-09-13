package net.democracycraft.homelandSecurity.internal.data.config.investigation;

import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Every text of the detective step system, in one file.
 * <p>
 * Each step contributes four templates, keyed by its step key ({@code visit-scene},
 * {@code search-scene}, {@code analyze-evidence}, {@code solve-case}): a name, a description, the
 * info body its step menu shows, and its action bar line. The step code supplies only data - which
 * template renders it, and how, is decided here.
 * <p>
 * Placeholders common to every template: {@code %investigation_title%}, {@code %step_name%},
 * {@code %step_number%}, {@code %total_steps%}. Location-guided steps add {@code %location%} and
 * {@code %distance%}; the analyze step adds {@code %scanner_count%} and {@code %clue_count%}.
 */
public class InvestigationStepsConfig {

    /** Floors for the two cadences, so a bad config cannot produce a runaway task. */
    private static final int MINIMUM_ACTIONBAR_INTERVAL_TICKS = 5;
    private static final int MINIMUM_REFRESH_INTERVAL_TICKS = 20;
    private static final int DEFAULT_ACTIONBAR_INTERVAL_TICKS = 20;
    private static final int DEFAULT_REFRESH_INTERVAL_TICKS = 40;

    private final int actionBarIntervalTicks;

    private final int stepRefreshIntervalTicks;

    private final boolean actionBarHiddenByDefault;

    private final String allStepsCompleteActionBarMiniMessage;

    // visit-scene
    private final String visitSceneNameMiniMessage;
    private final String visitSceneDescriptionMiniMessage;
    private final String visitSceneMenuInfoMiniMessage;
    private final String visitSceneActionBarMiniMessage;

    // search-scene
    private final String searchSceneNameMiniMessage;
    private final String searchSceneDescriptionMiniMessage;
    private final String searchSceneMenuInfoMiniMessage;
    private final String searchSceneActionBarMiniMessage;

    // analyze-evidence
    private final String analyzeEvidenceNameMiniMessage;
    private final String analyzeEvidenceDescriptionMiniMessage;
    private final String analyzeEvidenceMenuInfoMiniMessage;
    private final String analyzeEvidenceActionBarMiniMessage;

    // solve-case
    private final String solveCaseNameMiniMessage;
    private final String solveCaseDescriptionMiniMessage;
    private final String solveCaseMenuInfoMiniMessage;
    private final String solveCaseActionBarMiniMessage;

    /**
     * The four templates of one step. Blank name falls back to the step key, so an unfilled file
     * still tells the admin which step they are looking at instead of showing nothing.
     */
    private record StepTexts(
            @Nullable String name,
            @Nullable String description,
            @Nullable String menuInfo,
            @Nullable String actionBar
    ) {}

    /** Templates by step key, built once at load. */
    private final @NotNull Map<String, StepTexts> textsByStepKey;

    public InvestigationStepsConfig(
            int actionBarIntervalTicks,
            int stepRefreshIntervalTicks,
            boolean actionBarHiddenByDefault,
            @Nullable String allStepsCompleteActionBarMiniMessage,
            @Nullable String visitSceneNameMiniMessage,
            @Nullable String visitSceneDescriptionMiniMessage,
            @Nullable String visitSceneMenuInfoMiniMessage,
            @Nullable String visitSceneActionBarMiniMessage,
            @Nullable String searchSceneNameMiniMessage,
            @Nullable String searchSceneDescriptionMiniMessage,
            @Nullable String searchSceneMenuInfoMiniMessage,
            @Nullable String searchSceneActionBarMiniMessage,
            @Nullable String analyzeEvidenceNameMiniMessage,
            @Nullable String analyzeEvidenceDescriptionMiniMessage,
            @Nullable String analyzeEvidenceMenuInfoMiniMessage,
            @Nullable String analyzeEvidenceActionBarMiniMessage,
            @Nullable String solveCaseNameMiniMessage,
            @Nullable String solveCaseDescriptionMiniMessage,
            @Nullable String solveCaseMenuInfoMiniMessage,
            @Nullable String solveCaseActionBarMiniMessage
    ) {
        this.actionBarIntervalTicks = actionBarIntervalTicks;
        this.stepRefreshIntervalTicks = stepRefreshIntervalTicks;
        this.actionBarHiddenByDefault = actionBarHiddenByDefault;
        this.allStepsCompleteActionBarMiniMessage = allStepsCompleteActionBarMiniMessage;
        this.visitSceneNameMiniMessage = visitSceneNameMiniMessage;
        this.visitSceneDescriptionMiniMessage = visitSceneDescriptionMiniMessage;
        this.visitSceneMenuInfoMiniMessage = visitSceneMenuInfoMiniMessage;
        this.visitSceneActionBarMiniMessage = visitSceneActionBarMiniMessage;
        this.searchSceneNameMiniMessage = searchSceneNameMiniMessage;
        this.searchSceneDescriptionMiniMessage = searchSceneDescriptionMiniMessage;
        this.searchSceneMenuInfoMiniMessage = searchSceneMenuInfoMiniMessage;
        this.searchSceneActionBarMiniMessage = searchSceneActionBarMiniMessage;
        this.analyzeEvidenceNameMiniMessage = analyzeEvidenceNameMiniMessage;
        this.analyzeEvidenceDescriptionMiniMessage = analyzeEvidenceDescriptionMiniMessage;
        this.analyzeEvidenceMenuInfoMiniMessage = analyzeEvidenceMenuInfoMiniMessage;
        this.analyzeEvidenceActionBarMiniMessage = analyzeEvidenceActionBarMiniMessage;
        this.solveCaseNameMiniMessage = solveCaseNameMiniMessage;
        this.solveCaseDescriptionMiniMessage = solveCaseDescriptionMiniMessage;
        this.solveCaseMenuInfoMiniMessage = solveCaseMenuInfoMiniMessage;
        this.solveCaseActionBarMiniMessage = solveCaseActionBarMiniMessage;

        this.textsByStepKey = buildTextIndex();
    }

    public InvestigationStepsConfig(@NotNull InvestigationStepsSettings settings) {
        this(
                settings.actionBarIntervalTicks(),
                settings.stepRefreshIntervalTicks(),
                settings.actionBarHiddenByDefault(),
                settings.allStepsCompleteActionBarMiniMessage(),
                settings.visitSceneNameMiniMessage(),
                settings.visitSceneDescriptionMiniMessage(),
                settings.visitSceneMenuInfoMiniMessage(),
                settings.visitSceneActionBarMiniMessage(),
                settings.searchSceneNameMiniMessage(),
                settings.searchSceneDescriptionMiniMessage(),
                settings.searchSceneMenuInfoMiniMessage(),
                settings.searchSceneActionBarMiniMessage(),
                settings.analyzeEvidenceNameMiniMessage(),
                settings.analyzeEvidenceDescriptionMiniMessage(),
                settings.analyzeEvidenceMenuInfoMiniMessage(),
                settings.analyzeEvidenceActionBarMiniMessage(),
                settings.solveCaseNameMiniMessage(),
                settings.solveCaseDescriptionMiniMessage(),
                settings.solveCaseMenuInfoMiniMessage(),
                settings.solveCaseActionBarMiniMessage()
        );
    }

    private @NotNull Map<String, StepTexts> buildTextIndex() {
        Map<String, StepTexts> index = new HashMap<>();
        index.put("visit-scene", new StepTexts(visitSceneNameMiniMessage, visitSceneDescriptionMiniMessage,
                visitSceneMenuInfoMiniMessage, visitSceneActionBarMiniMessage));
        index.put("search-scene", new StepTexts(searchSceneNameMiniMessage, searchSceneDescriptionMiniMessage,
                searchSceneMenuInfoMiniMessage, searchSceneActionBarMiniMessage));
        index.put("analyze-evidence", new StepTexts(analyzeEvidenceNameMiniMessage, analyzeEvidenceDescriptionMiniMessage,
                analyzeEvidenceMenuInfoMiniMessage, analyzeEvidenceActionBarMiniMessage));
        index.put("solve-case", new StepTexts(solveCaseNameMiniMessage, solveCaseDescriptionMiniMessage,
                solveCaseMenuInfoMiniMessage, solveCaseActionBarMiniMessage));
        return Map.copyOf(index);
    }

    public int getActionBarIntervalTicks() {
        return actionBarIntervalTicks >= MINIMUM_ACTIONBAR_INTERVAL_TICKS
                ? actionBarIntervalTicks : DEFAULT_ACTIONBAR_INTERVAL_TICKS;
    }

    public int getStepRefreshIntervalTicks() {
        return stepRefreshIntervalTicks >= MINIMUM_REFRESH_INTERVAL_TICKS
                ? stepRefreshIntervalTicks : DEFAULT_REFRESH_INTERVAL_TICKS;
    }

    /**
     * Whether new detectives start with the bar hidden. Named for the off switch so that a missing
     * key - which loads as false - keeps the bar shown by default.
     */
    public boolean isActionBarHiddenByDefault() {
        return actionBarHiddenByDefault;
    }

    /**
     * The name of a step, falling back to its key so an unfilled file still identifies the step.
     */
    public @NotNull Component getStepName(@NotNull String stepKey, @NotNull Map<String, String> placeholders) {
        String template = texts(stepKey).name();
        if (template == null || template.isBlank()) {
            return Component.text(stepKey);
        }
        return MiniMessageUtil.parseOrPlain(template, placeholders);
    }

    public @NotNull Component getStepDescription(@NotNull String stepKey, @NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(texts(stepKey).description(), placeholders);
    }

    public @NotNull Component getStepMenuInfo(@NotNull String stepKey, @NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(texts(stepKey).menuInfo(), placeholders);
    }

    /**
     * The action bar line of a step, or null when its template is blank - the convention every
     * notification surface uses for switching itself off.
     */
    public @Nullable Component getStepActionBar(@NotNull String stepKey, @NotNull Map<String, String> placeholders) {
        String template = texts(stepKey).actionBar();
        if (template == null || template.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(template, placeholders);
    }

    /**
     * The action bar line shown once every step is done, or null when disabled.
     */
    public @Nullable Component getAllStepsCompleteActionBar(@NotNull Map<String, String> placeholders) {
        if (allStepsCompleteActionBarMiniMessage == null || allStepsCompleteActionBarMiniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(allStepsCompleteActionBarMiniMessage, placeholders);
    }

    private @NotNull StepTexts texts(@NotNull String stepKey) {
        StepTexts texts = textsByStepKey.get(stepKey);
        return texts != null ? texts : new StepTexts(null, null, null, null);
    }
}
