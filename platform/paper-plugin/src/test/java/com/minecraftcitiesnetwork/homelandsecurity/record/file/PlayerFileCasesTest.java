package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseFind;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseFind.Entry;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Function;
import org.assertj.core.api.Assertions;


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
        Assertions.assertThat(PlayerFileCases.count(CASES, CaseRole.SUSPECT)).isEqualTo(2);
        Assertions.assertThat(PlayerFileCases.count(CASES, CaseRole.VICTIM)).isEqualTo(1);
        Assertions.assertThat(PlayerFileCases.count(CASES, CaseRole.DETECTIVE)).isEqualTo(2);
    }

    @Test
    @DisplayName("no role keeps every case")
    void everyRole() {
        Assertions.assertThat(items(PlayerFileCases.<String>query("", 1).apply(CASES, Entry::item, 10)))
                .containsExactly("A", "C", "B", "D");
    }

    @Test
    @DisplayName("a role keeps only the cases naming the player in it")
    void oneRole() {
        Assertions.assertThat(items(PlayerFileCases.<String>query("", CaseRole.SUSPECT, 1).apply(CASES, Entry::item, 10)))
                .containsExactly("A", "C");
        Assertions.assertThat(items(PlayerFileCases.<String>query("", CaseRole.VICTIM, 1).apply(CASES, Entry::item, 10)))
                .containsExactly("B");
        Assertions.assertThat(items(PlayerFileCases.<String>query("", CaseRole.DETECTIVE, 1).apply(CASES, Entry::item, 10)))
                .containsExactly("A", "D");
    }

    @Test
    @DisplayName("the role filter and the find box both apply, and the count is of the matches")
    void roleAndFind() {
        ListPage<Entry<String>> page = PlayerFileCases.<String>query("d", CaseRole.DETECTIVE, 1)
                .apply(CASES, Entry::item, 10);
        Assertions.assertThat(items(page)).containsExactly("D");
        Assertions.assertThat(page.matches()).isEqualTo(1);
        Assertions.assertThat(page.total()).isEqualTo(4);
    }

    private static List<String> items(ListPage<Entry<String>> page) {
        return page.items().stream().map(Entry::item).toList();
    }
}
