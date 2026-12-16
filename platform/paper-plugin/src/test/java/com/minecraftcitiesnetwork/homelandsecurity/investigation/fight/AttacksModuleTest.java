package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/** A stored life that cannot be one costs only its own row, and is told once a load. */
class AttacksModuleTest {

    private final List<String> said = new ArrayList<>();

    @Test
    @DisplayName("rows holding a life below zero, or only one of the two, are told once, with how many")
    void unreadableCountsAreToldOnce() {
        AttacksModule module = new AttacksModule(Mockito.mock(HomelandDatabase.class), capturing());

        module.tellUnreadable(List.of(row(-1, 0), row(2, 0), row(-7, -1), row(null, null), row(0, -2), row(2, null), row(null, 4)));

        Assertions.assertThat(said).singleElement().asString().contains("5 stored hits")
                .contains("only one of the two").contains("attackerLife").contains("victimSideLife");
    }

    @Test
    @DisplayName("rows that are all readable tell nothing")
    void readableCountsTellNothing() {
        AttacksModule module = new AttacksModule(Mockito.mock(HomelandDatabase.class), capturing());

        module.tellUnreadable(List.of(row(0, 0), row(3, 1), row(null, null)));

        Assertions.assertThat(said).isEmpty();
    }

    private static AttackEntity row(Integer attackerLife, Integer victimSideLife) {
        return new AttackEntity(UUID.randomUUID(), UUID.randomUUID(), "ENTITY", 1_735_689_601_000L, Players.BOB, Players.OVERWORLD,
                1.5, 64.0, -2.5, true, 3.0, false, null, "ZOMBIE", null, null, null, null, null, 0, null, null, null, attackerLife, victimSideLife);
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
