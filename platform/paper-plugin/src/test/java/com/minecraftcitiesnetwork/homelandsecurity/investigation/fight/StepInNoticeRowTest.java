package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/** A step-in notice as its row holds it: the three lives it was told in, all of them or none. */
class StepInNoticeRowTest {

    private static final UUID CASE = UUID.fromString("11111111-2222-3333-4444-555555555555");

    private final List<String> said = new ArrayList<>();

    @Test
    @DisplayName("a notice's three lives survive the row, each in its own column")
    void theLivesSurviveTheRow() {
        StepInNotice told = new StepInNotice(Players.ALICE, Players.BOB, Players.CARL, 1_735_689_602_000L,
                Optional.of(new StepInNotice.Lives(3, 5, 7)));

        StepInNoticeEntity row = StepInNoticeEntity.of(CASE, told);

        Assertions.assertThat(row.attackerLife()).isEqualTo(3);
        Assertions.assertThat(row.victimLife()).isEqualTo(5);
        Assertions.assertThat(row.bystanderLife()).isEqualTo(7);
        Assertions.assertThat(row.notice()).isEqualTo(told);
    }

    @Test
    @DisplayName("a notice stored before lives were kept, with only some of them, or with one below zero, is not recorded")
    void aNoticeWithoutAllItsLivesIsNotRecorded() {
        Assertions.assertThat(row(null, null, null).notice().lives()).isEmpty();
        Assertions.assertThat(row(null, null, null).hasUnreadableLives()).as("simply from before").isFalse();
        Assertions.assertThat(row(1, null, 2).notice().lives()).isEmpty();
        Assertions.assertThat(row(1, null, 2).hasUnreadableLives()).isTrue();
        Assertions.assertThat(row(1, -1, 2).notice().lives()).isEmpty();
        Assertions.assertThat(row(1, -1, 2).hasUnreadableLives()).isTrue();
    }

    @Test
    @DisplayName("notices holding only some of their lives, or one below zero, are told once a load, with how many")
    void unreadableNoticesAreToldOnce() {
        FightModule module = new FightModule(Mockito.mock(HomelandDatabase.class), capturing());

        module.tellUnreadable(List.of(row(1, null, 2), row(0, 0, 0), row(null, null, null), row(0, 0, -3)));

        Assertions.assertThat(said).singleElement().asString().contains("2 stored step-in notices").contains("bystanderLife");
    }

    @Test
    @DisplayName("notices that are all readable tell nothing")
    void readableNoticesTellNothing() {
        FightModule module = new FightModule(Mockito.mock(HomelandDatabase.class), capturing());

        module.tellUnreadable(List.of(row(0, 0, 0), row(null, null, null)));

        Assertions.assertThat(said).isEmpty();
    }

    private static StepInNoticeEntity row(Integer attackerLife, Integer victimLife, Integer bystanderLife) {
        return new StepInNoticeEntity(CASE, Players.ALICE, Players.BOB, Players.CARL, 1_735_689_602_000L,
                attackerLife, victimLife, bystanderLife);
    }

    private Logger capturing() {
        Logger log = Logger.getAnonymousLogger();
        log.setUseParentHandlers(false);
        log.addHandler(new Handler() {
            @Override
            public void publish(LogRecord logRecord) {
                said.add(logRecord.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        return log;
    }
}
