package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ReasonSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedEntryPlaceholders;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The numbers the record screens read from a file hold the value the plugin uses, and the text that
 * is more than one template reads as the screen needs it.
 */
class RecordScreenSettingsTest {

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static WantedCreateMenuSettings create(int maxLength, int lines, int height, int victimLength,
                                                   String jailTime, String fine) {
        return new WantedCreateMenuSettings("a", "s", "i", "r", maxLength, lines, height, "v", victimLength,
                "j", jailTime, "f", fine, "file", "filed", "m1", "m2", "m3", "m4", "m5", "m6");
    }

    private static WantedListMenuSettings list(int maxLines) {
        return new WantedListMenuSettings("a", "s", "on", "off", "all", "ol", "fl", "al", "n",
                "%player_name%", "none", "head", "- %reason%", "empty", "more %count%", maxLines);
    }

    @Test
    void theFormsBoxesKeepSizesInRange() {
        WantedCreateMenuSettings settings = create(64, 5, 80, 40, "15m", "0");

        assertThat(settings.reasonInputMaxLength()).isEqualTo(64);
        assertThat(settings.reasonInputLines()).isEqualTo(5);
        assertThat(settings.reasonInputHeight()).isEqualTo(80);
        assertThat(settings.victimInputMaxLength()).isEqualTo(40);
        assertThat(settings.jailTimeInitial()).isEqualTo("15m");
    }

    @Test
    void theFormsBoxesReadSizesOutOfRangeAsWhatTheClientCanDraw() {
        WantedCreateMenuSettings settings = create(0, 500, 9999, 10, null, " ");

        assertThat(settings.reasonInputMaxLength()).isEqualTo(ReasonSettings.DEFAULT_REASON_MAX_LENGTH);
        assertThat(settings.reasonInputLines()).isEqualTo(WantedCreateMenuSettings.MOST_REASON_LINES);
        assertThat(settings.reasonInputHeight()).isEqualTo(WantedCreateMenuSettings.TALLEST_REASON_HEIGHT);
        assertThat(settings.victimInputMaxLength()).isEqualTo(WantedCreateMenuSettings.UUID_LENGTH);
        assertThat(settings.jailTimeInitial()).isEmpty();
        assertThat(settings.fineInitial()).isEmpty();
    }

    @Test
    void aTooltipListsTheChargesAndCountsThoseBeyondTheLimit() {
        WantedListMenuConfig config = new WantedListMenuConfig(list(2), Map.of());

        Component tooltip = config.chargesTooltip(Map.of("%player_name%", "Steve"), List.of("a", "b", "c", "d"));

        assertThat(plain(tooltip)).isEqualTo("head\n- a\n- b\nmore 2");
    }

    @Test
    void aTooltipOfNoChargesSaysSo() {
        WantedListMenuConfig config = new WantedListMenuConfig(list(8), Map.of());

        assertThat(plain(config.chargesTooltip(Map.of(), List.of()))).isEqualTo("head\nempty");
    }

    @Test
    void aTooltipLineWhoseTemplateIsBlankIsLeftOut() {
        WantedListMenuSettings settings = new WantedListMenuSettings("a", "s", "on", "off", "all", "ol", "fl", "al",
                "n", "row", "none", "", "- %reason%", "empty", "more", 8);

        assertThat(plain(new WantedListMenuConfig(settings, Map.of()).chargesTooltip(Map.of(), List.of("x"))))
                .isEqualTo("- x");
    }

    @Test
    void aChargesReasonIsLiteralTextNotMarkup() {
        WantedListMenuConfig config = new WantedListMenuConfig(list(8), Map.of());

        assertThat(plain(config.chargesTooltip(Map.of(), List.of("<red>Not markup")))).contains("- <red>Not markup");
    }

    @Test
    void theChargeEntryTextReadsAValueTheOperatorLeftNullAsBlank() {
        WantedEntryMenuSettings settings = new WantedEntryMenuSettings("a", "s", "Reason: %reason%", "none", "audit",
                "void", "delete", "unknown", "N/A", "none given", "o", "s", "r", "c");
        Map<String, String> values = new HashMap<>();
        values.put("%reason%", null);
        WantedEntryPlaceholders charge = new WantedEntryPlaceholders(values, Map.of(),
                new WantedChargeLedger.ChargeOutcome(WantedChargeLedger.Outcome.OUTSTANDING, 0L, null));

        WantedEntryMenuConfig config = new WantedEntryMenuConfig(settings, charge.placeholders(), charge.fragments());

        assertThat(plain(config.entryDetail(true))).isEqualTo("Reason: ");
    }

    @Test
    void theChargeEntryTextComposesTheStatusFragmentBeforeBindingValues() {
        WantedEntryMenuSettings settings = new WantedEntryMenuSettings("a", "s", "Status: %status%", "none", "audit",
                "void", "delete", "unknown", "N/A", "none given", "o", "s", "r", "c");

        WantedEntryMenuConfig config = new WantedEntryMenuConfig(settings, Map.of("%by%", "<red>Eve"),
                Map.of("%status%", "Removed by %by%"));

        assertThat(plain(config.entryDetail(true))).isEqualTo("Status: Removed by <red>Eve");
    }
}
