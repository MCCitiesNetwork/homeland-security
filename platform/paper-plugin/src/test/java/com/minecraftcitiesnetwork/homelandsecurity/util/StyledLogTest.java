package com.minecraftcitiesnetwork.homelandsecurity.util;

import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StyledLogTest {

    private List<LogRecord> records;
    private Loggers.Recorded recorded;
    private Logger logger;

    @BeforeEach
    void recordWhatIsLogged() {
        recorded = Loggers.recording();
        logger = recorded.logger();
        records = recorded.records();
        StyledLog.configure(logger, "info");
    }

    // The level is global state, so the tests in this class must not run in parallel.
    @AfterEach
    void restoreTheDefaultLevel() {
        StyledLog.configure(logger, "");
    }

    @Test
    void aLineCarriesItsPrefixAndHeadlineAsPlainText() {
        StyledLog.info(logger, "Boot", "Plugin enabled");

        Assertions.assertThat(records).hasSize(1);
        Assertions.assertThat(records.getFirst().getLevel()).isEqualTo(Level.INFO);
        Assertions.assertThat(records.getFirst().getMessage()).isEqualTo("[Boot] Plugin enabled");
    }

    @Test
    void fieldsFollowTheHeadlineAsKeyEqualsValue() {
        UUID caseId = UUID.fromString("6f1c2d3e-0000-4000-8000-0000000000aa");

        StyledLog.entry("Investigations", "Opened a murder case")
                .field("case", caseId)
                .field("attacks", 2)
                .field("killer")
                .field("title", Component.text("F524-367B", NamedTextColor.GOLD))
                .info(logger);

        Assertions.assertThat(records.getFirst().getMessage()).isEqualTo(
                "[Investigations] Opened a murder case  case=" + caseId + "  attacks=2  killer=none  title=F524-367B");
    }

    @Test
    void aWarningAndAnErrorReachTheServerAtTheirOwnLevels() {
        StyledLog.warn(logger, "Jail", "No jail region");
        StyledLog.error(logger, "Jail", "Could not save");

        Assertions.assertThat(recorded.messages(Level.WARNING)).containsExactly("[Jail] No jail region");
        Assertions.assertThat(recorded.messages(Level.SEVERE)).containsExactly("[Jail] Could not save");
    }

    @Test
    void anErrorCarriesItsException() {
        IllegalStateException failure = new IllegalStateException("database closed");

        StyledLog.error(logger, "Jail", "Could not save", failure);

        Assertions.assertThat(records.getFirst().getThrown()).isSameAs(failure);
        Assertions.assertThat(records.getFirst().getLevel()).isEqualTo(Level.SEVERE);
    }

    @Test
    void aWarningCarriesItsException() {
        IllegalStateException failure = new IllegalStateException("database closed");

        StyledLog.warn(logger, "Jail", "Could not save", failure);

        Assertions.assertThat(records.getFirst().getThrown()).isSameAs(failure);
        Assertions.assertThat(records.getFirst().getLevel()).isEqualTo(Level.WARNING);
        Assertions.assertThat(records.getFirst().getMessage()).isEqualTo("[Jail] Could not save");
    }

    @Test
    void anExpectedFailureIsOneLineAndItsTraceComesOnlyAtAll() {
        IllegalStateException failure = new IllegalStateException("refused");

        StyledLog.warnExpected(logger, "Payout", "Treasury refused a payout", failure);

        Assertions.assertThat(records).hasSize(1);
        Assertions.assertThat(records.getFirst().getLevel()).isEqualTo(Level.WARNING);
        Assertions.assertThat(records.getFirst().getMessage()).isEqualTo("[Payout] Treasury refused a payout: refused");
        Assertions.assertThat(records.getFirst().getThrown()).isNull();

        records.clear();
        StyledLog.configure(logger, "all");
        StyledLog.warnExpected(logger, "Payout", "Treasury refused a payout", new IllegalStateException());

        Assertions.assertThat(records).hasSize(2);
        Assertions.assertThat(records.getFirst().getMessage()).isEqualTo("[Payout] Treasury refused a payout: IllegalStateException");
        Assertions.assertThat(records.get(1).getThrown()).isNotNull();
    }

    @Test
    void tracingPrintsOnlyWhenEverythingIsAskedFor() {
        StyledLog.debug(logger, "Fight", "routed");
        Assertions.assertThat(records).isEmpty();

        StyledLog.configure(logger, "all");
        StyledLog.debug(logger, "Fight", "routed");

        Assertions.assertThat(records).hasSize(1);
    }

    @Test
    void aLineBelowTheConfiguredLevelIsDropped() {
        StyledLog.configure(logger, "error");

        StyledLog.warn(logger, "Jail", "No jail region");
        StyledLog.error(logger, "Jail", "Could not save");

        Assertions.assertThat(recorded.messages(Level.WARNING)).isEmpty();
        Assertions.assertThat(recorded.messages(Level.SEVERE)).containsExactly("[Jail] Could not save");
    }

    @Test
    void aBlankLevelKeepsInfoAndAnUnknownOneSaysSo() {
        StyledLog.configure(logger, "error");
        StyledLog.configure(logger, " ");

        Assertions.assertThat(StyledLog.level()).isEqualTo(StyledLog.Verbosity.INFO);
        Assertions.assertThat(records).isEmpty();

        StyledLog.configure(logger, "loud");

        Assertions.assertThat(StyledLog.level()).isEqualTo(StyledLog.Verbosity.INFO);
        Assertions.assertThat(recorded.messages(Level.WARNING)).singleElement().asString().contains("'loud'");
    }
}
