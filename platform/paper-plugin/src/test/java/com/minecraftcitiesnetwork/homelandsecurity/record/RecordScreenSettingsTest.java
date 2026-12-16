package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ReasonSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.WantedChargeLedger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import com.minecraftcitiesnetwork.homelandsecurity.record.board.WantedListMenuConfig;
import com.minecraftcitiesnetwork.homelandsecurity.record.board.WantedListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedCreateMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedEntryMenuConfig;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedEntryMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedEntryPlaceholders;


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
                "j", "jc", jailTime, "f", fine, "file", "filed", "fines off", "m1", "m2", "m3", "m4", "m5", "m6");
    }

    private static WantedListMenuSettings list(int maxLines) {
        return new WantedListMenuSettings("a", "s", "on", "off", "all", "ol", "fl", "al", "n",
                "%player_name%", "none", "head", "- %reason%", "empty", "more %count%", maxLines);
    }

    @Test
    void theFormsBoxesKeepSizesInRange() {
        WantedCreateMenuSettings settings = create(64, 5, 80, 40, "15m", "0");

        Assertions.assertThat(settings.reasonInputMaxLength()).isEqualTo(64);
        Assertions.assertThat(settings.reasonInputLines()).isEqualTo(5);
        Assertions.assertThat(settings.reasonInputHeight()).isEqualTo(80);
        Assertions.assertThat(settings.victimInputMaxLength()).isEqualTo(40);
        Assertions.assertThat(settings.jailTimeInitial()).isEqualTo("15m");
    }

    @Test
    void theFormsBoxesReadSizesOutOfRangeAsWhatTheClientCanDraw() {
        WantedCreateMenuSettings settings = create(0, 500, 9999, 10, "", " ");

        Assertions.assertThat(settings.reasonInputMaxLength()).isEqualTo(ReasonSettings.DEFAULT_REASON_MAX_LENGTH);
        Assertions.assertThat(settings.reasonInputLines()).isEqualTo(WantedCreateMenuSettings.MOST_REASON_LINES);
        Assertions.assertThat(settings.reasonInputHeight()).isEqualTo(WantedCreateMenuSettings.TALLEST_REASON_HEIGHT);
        Assertions.assertThat(settings.victimInputMaxLength()).isEqualTo(WantedCreateMenuSettings.UUID_LENGTH);
        Assertions.assertThat(settings.jailTimeInitial()).isEmpty();
        Assertions.assertThat(settings.fineInitial()).isEmpty();
    }

    @Test
    void aTooltipListsTheChargesAndCountsThoseBeyondTheLimit() {
        WantedListMenuConfig config = new WantedListMenuConfig(list(2), Map.of());

        Component tooltip = config.chargesTooltip(Map.of("%player_name%", "Steve"), List.of("a", "b", "c", "d"));

        Assertions.assertThat(plain(tooltip)).isEqualTo("head\n- a\n- b\nmore 2");
    }

    @Test
    void aTooltipOfNoChargesSaysSo() {
        WantedListMenuConfig config = new WantedListMenuConfig(list(8), Map.of());

        Assertions.assertThat(plain(config.chargesTooltip(Map.of(), List.of()))).isEqualTo("head\nempty");
    }

    @Test
    void aTooltipLineWhoseTemplateIsBlankIsLeftOut() {
        WantedListMenuSettings settings = new WantedListMenuSettings("a", "s", "on", "off", "all", "ol", "fl", "al",
                "n", "row", "none", "", "- %reason%", "empty", "more", 8);

        Assertions.assertThat(plain(new WantedListMenuConfig(settings, Map.of()).chargesTooltip(Map.of(), List.of("x"))))
                .isEqualTo("- x");
    }

    @Test
    void aChargesReasonIsLiteralTextNotMarkup() {
        WantedListMenuConfig config = new WantedListMenuConfig(list(8), Map.of());

        Assertions.assertThat(plain(config.chargesTooltip(Map.of(), List.of("<red>Not markup")))).contains("- <red>Not markup");
    }

    @Test
    void theChargeEntryTextReadsAValueTheOperatorLeftNullAsBlank() {
        WantedEntryMenuSettings settings = new WantedEntryMenuSettings("a", "s", "Reason: %reason%", "none", "audit",
                "void", "delete", "unknown", "N/A", "Victim: %victim_name%", "none given", "o", "s", "r", "c");
        Map<String, String> values = new HashMap<>();
        values.put("%reason%", null);
        WantedEntryPlaceholders charge = new WantedEntryPlaceholders(values, Map.of(),
                new WantedChargeLedger.ChargeOutcome(WantedChargeLedger.Outcome.OUTSTANDING, 0L, Optional.empty()));

        WantedEntryMenuConfig config = new WantedEntryMenuConfig(settings, charge.placeholders(), charge.fragments());

        Assertions.assertThat(plain(config.entryDetail(true))).isEqualTo("Reason: ");
    }

    @Test
    void theChargeEntryTextComposesTheStatusFragmentBeforeBindingValues() {
        WantedEntryMenuSettings settings = new WantedEntryMenuSettings("a", "s", "Status: %status%", "none", "audit",
                "void", "delete", "unknown", "N/A", "Victim: %victim_name%", "none given", "o", "s", "r", "c");

        WantedEntryMenuConfig config = new WantedEntryMenuConfig(settings, Map.of("%by%", "<red>Eve"),
                Map.of("%status%", "Removed by %by%"));

        Assertions.assertThat(plain(config.entryDetail(true))).isEqualTo("Status: Removed by <red>Eve");
    }
}
