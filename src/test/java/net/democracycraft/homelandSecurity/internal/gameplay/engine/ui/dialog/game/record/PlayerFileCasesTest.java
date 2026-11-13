package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseFind;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseFind.Entry;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListPage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The cases on a player's file: one entry per case with every role, and the role filter.
 */
class PlayerFileCasesTest {

    /** Case A names the player as a suspect and a detective, B as a victim, C as a suspect, D as a detective. */
    private static final List<Entry<String>> CASES = CaseFind.gather(
            List.of("A", "C"),
            List.of("B"),
            List.of("A", "D"),
            Function.identity());

    @Test
    @DisplayName("each role counts every case that names the player in it")
    void counts() {
        assertThat(PlayerFileCases.count(CASES, CaseRole.SUSPECT)).isEqualTo(2);
        assertThat(PlayerFileCases.count(CASES, CaseRole.VICTIM)).isEqualTo(1);
        assertThat(PlayerFileCases.count(CASES, CaseRole.DETECTIVE)).isEqualTo(2);
    }

    @Test
    @DisplayName("no role keeps every case")
    void everyRole() {
        assertThat(items(PlayerFileCases.<String>query("", null, 1).apply(CASES, Entry::item, 10)))
                .containsExactly("A", "C", "B", "D");
    }

    @Test
    @DisplayName("a role keeps only the cases naming the player in it")
    void oneRole() {
        assertThat(items(PlayerFileCases.<String>query("", CaseRole.SUSPECT, 1).apply(CASES, Entry::item, 10)))
                .containsExactly("A", "C");
        assertThat(items(PlayerFileCases.<String>query("", CaseRole.VICTIM, 1).apply(CASES, Entry::item, 10)))
                .containsExactly("B");
        assertThat(items(PlayerFileCases.<String>query("", CaseRole.DETECTIVE, 1).apply(CASES, Entry::item, 10)))
                .containsExactly("A", "D");
    }

    @Test
    @DisplayName("the role filter and the find box both apply, and the count is of the matches")
    void roleAndFind() {
        ListPage<Entry<String>> page = PlayerFileCases.<String>query("d", CaseRole.DETECTIVE, 1)
                .apply(CASES, Entry::item, 10);
        assertThat(items(page)).containsExactly("D");
        assertThat(page.matches()).isEqualTo(1);
        assertThat(page.total()).isEqualTo(4);
    }

    private static List<String> items(ListPage<Entry<String>> page) {
        return page.items().stream().map(Entry::item).toList();
    }
}
