package net.democracycraft.homelandSecurity.internal.data.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
@Configurable(name = "GeneratedInvestigationStepsConfig")
public class InvestigationStepsConfig {

    /** Floors for the two cadences, so a bad config cannot produce a runaway task. */
    private static final int MINIMUM_ACTIONBAR_INTERVAL_TICKS = 5;
    private static final int MINIMUM_REFRESH_INTERVAL_TICKS = 20;
    private static final int DEFAULT_ACTIONBAR_INTERVAL_TICKS = 20;
    private static final int DEFAULT_REFRESH_INTERVAL_TICKS = 40;

    @ConfigValue(fieldName = "actionbar-interval-ticks", comment = "Ticks between action bar refreshes. Action bars linger about two seconds, so 20 keeps the bar continuously visible without flicker. Floored to 5.")
    private final int actionBarIntervalTicks;

    @ConfigValue(fieldName = "step-refresh-interval-ticks", comment = "Ticks between recomputations of which step each detective is on. Floored to 20; screens refresh immediately when opened regardless.")
    private final int stepRefreshIntervalTicks;

    @ConfigValue(fieldName = "actionbar-hidden-by-default", comment = "Whether the step action bar starts switched OFF for everyone. Missing or false keeps the default of showing it; each detective toggles their own with /hs steps on and off.")
    private final boolean actionBarHiddenByDefault;

    @ConfigValue(fieldName = "all-steps-complete-actionbar-minimessage", comment = "Action bar line once every step of the followed investigation is done. Placeholders: %investigation_title%. Leave empty to show nothing.")
    private final String allStepsCompleteActionBarMiniMessage;

    // visit-scene
    @ConfigValue(fieldName = "visit-scene-name-minimessage", comment = "Name of the visit-scene step (MiniMessage).")
    private final String visitSceneNameMiniMessage;
    @ConfigValue(fieldName = "visit-scene-description-minimessage", comment = "Description of the visit-scene step (MiniMessage).")
    private final String visitSceneDescriptionMiniMessage;
    @ConfigValue(fieldName = "visit-scene-menu-info-minimessage", comment = "Info body of the visit-scene step menu. Placeholders: common ones plus %location%, %distance%.")
    private final String visitSceneMenuInfoMiniMessage;
    @ConfigValue(fieldName = "visit-scene-actionbar-minimessage", comment = "Action bar line while on the visit-scene step. Placeholders: common ones plus %location%, %distance%.")
    private final String visitSceneActionBarMiniMessage;

    // search-scene
    @ConfigValue(fieldName = "search-scene-name-minimessage", comment = "Name of the search-scene step (MiniMessage).")
    private final String searchSceneNameMiniMessage;
    @ConfigValue(fieldName = "search-scene-description-minimessage", comment = "Description of the search-scene step (MiniMessage).")
    private final String searchSceneDescriptionMiniMessage;
    @ConfigValue(fieldName = "search-scene-menu-info-minimessage", comment = "Info body of the search-scene step menu. Placeholders: common ones plus %location%, %distance%.")
    private final String searchSceneMenuInfoMiniMessage;
    @ConfigValue(fieldName = "search-scene-actionbar-minimessage", comment = "Action bar line while on the search-scene step. Placeholders: common ones plus %location%, %distance%.")
    private final String searchSceneActionBarMiniMessage;

    // analyze-evidence
    @ConfigValue(fieldName = "analyze-evidence-name-minimessage", comment = "Name of the analyze-evidence step (MiniMessage).")
    private final String analyzeEvidenceNameMiniMessage;
    @ConfigValue(fieldName = "analyze-evidence-description-minimessage", comment = "Description of the analyze-evidence step (MiniMessage).")
    private final String analyzeEvidenceDescriptionMiniMessage;
    @ConfigValue(fieldName = "analyze-evidence-menu-info-minimessage", comment = "Info body of the analyze-evidence step menu. Placeholders: common ones plus %location%, %distance% (nearest scanner), %scanner_count%, %clue_count%.")
    private final String analyzeEvidenceMenuInfoMiniMessage;
    @ConfigValue(fieldName = "analyze-evidence-actionbar-minimessage", comment = "Action bar line while on the analyze-evidence step; the location is always the nearest scanner. Placeholders: common ones plus %location%, %distance%, %scanner_count%, %clue_count%.")
    private final String analyzeEvidenceActionBarMiniMessage;

    // solve-case
    @ConfigValue(fieldName = "solve-case-name-minimessage", comment = "Name of the solve-case step (MiniMessage).")
    private final String solveCaseNameMiniMessage;
    @ConfigValue(fieldName = "solve-case-description-minimessage", comment = "Description of the solve-case step (MiniMessage).")
    private final String solveCaseDescriptionMiniMessage;
    @ConfigValue(fieldName = "solve-case-menu-info-minimessage", comment = "Info body of the solve-case step menu. Placeholders: the common ones.")
    private final String solveCaseMenuInfoMiniMessage;
    @ConfigValue(fieldName = "solve-case-actionbar-minimessage", comment = "Action bar line while on the solve-case step. Placeholders: the common ones, plus %location% and %distance%.")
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

    public InvestigationStepsConfig(@NotNull GeneratedInvestigationStepsConfig generated) {
        this(
                generated.getActionBarIntervalTicks(),
                generated.getStepRefreshIntervalTicks(),
                generated.isActionBarHiddenByDefault(),
                generated.getAllStepsCompleteActionBarMiniMessage(),
                generated.getVisitSceneNameMiniMessage(),
                generated.getVisitSceneDescriptionMiniMessage(),
                generated.getVisitSceneMenuInfoMiniMessage(),
                generated.getVisitSceneActionBarMiniMessage(),
                generated.getSearchSceneNameMiniMessage(),
                generated.getSearchSceneDescriptionMiniMessage(),
                generated.getSearchSceneMenuInfoMiniMessage(),
                generated.getSearchSceneActionBarMiniMessage(),
                generated.getAnalyzeEvidenceNameMiniMessage(),
                generated.getAnalyzeEvidenceDescriptionMiniMessage(),
                generated.getAnalyzeEvidenceMenuInfoMiniMessage(),
                generated.getAnalyzeEvidenceActionBarMiniMessage(),
                generated.getSolveCaseNameMiniMessage(),
                generated.getSolveCaseDescriptionMiniMessage(),
                generated.getSolveCaseMenuInfoMiniMessage(),
                generated.getSolveCaseActionBarMiniMessage()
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
