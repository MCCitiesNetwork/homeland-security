package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.assertj.core.api.Assertions;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What the Voided list shows for each "Showing" option and each find, and in what order.
 */
class VoidShowingTest {

    private static final long T0 = 1_712_345_678_000L;

    private static final UUID DHS = uuid("dhs");
    private static final UUID REVIEWER = uuid("reviewer");
    private static final UUID ALICE = uuid("alice");
    private static final UUID BOB = uuid("bob");

    private static final Map<UUID, String> NAMES = Map.of(DHS, "Wiitedo", REVIEWER, "Morgan", ALICE, "Alice",
            BOB, "Bob");
    private static final Function<UUID, String> NAME = id -> NAMES.getOrDefault(id, "unknown");

    private final RecordVoid newestToReview = recordVoid("newest", T0 + 9_000, true, null, Set.of(ALICE));
    private final RecordVoid oldestToReview = recordVoid("oldest", T0 + 1_000, true, null, Set.of(BOB));
    private final RecordVoid notCleared = recordVoid("not-cleared", T0 + 5_000, false, null, Set.of(ALICE));
    private final RecordVoid upheld = recordVoid("upheld", T0 + 3_000, true, T0 + 20_000, Set.of(BOB));
    private final List<RecordVoid> all = List.of(newestToReview, upheld, oldestToReview, notCleared);

    @Test
    @DisplayName("the list opens on the voids left to review, oldest first")
    void opensOnToReviewOldestFirst() {
        Assertions.assertThat(VoidShowing.OPENING).isEqualTo(VoidShowing.TO_REVIEW);
        Assertions.assertThat(shown(VoidShowing.TO_REVIEW, "").items())
                .containsExactly(oldestToReview, notCleared, newestToReview);
    }

    @Test
    @DisplayName("upheld shows only the voids a reviewer marked upheld")
    void upheldShowsOnlyUpheld() {
        Assertions.assertThat(shown(VoidShowing.UPHELD, "").items()).containsExactly(upheld);
    }

    @Test
    @DisplayName("records not cleared shows only the voids whose records still carry their wanted points")
    void recordsNotClearedShowsOnlyThose() {
        Assertions.assertThat(shown(VoidShowing.RECORDS_NOT_CLEARED, "").items()).containsExactly(notCleared);
    }

    @Test
    @DisplayName("all shows every void, oldest first, and counts the matches")
    void allShowsEverything() {
        ListPage<RecordVoid> page = shown(VoidShowing.ALL, "");

        Assertions.assertThat(page.items()).containsExactly(oldestToReview, upheld, notCleared, newestToReview);
        Assertions.assertThat(page.matches()).isEqualTo(4);
        Assertions.assertThat(page.total()).isEqualTo(4);
    }

    @Test
    @DisplayName("find matches a case reference, with or without its hyphen")
    void findMatchesACaseReference() {
        String reference = CaseReference.of(notCleared.caseId().orElseThrow());

        Assertions.assertThat(shown(VoidShowing.ALL, reference.toLowerCase(Locale.ROOT)).items()).containsExactly(notCleared);
        Assertions.assertThat(shown(VoidShowing.ALL, reference.replace("-", "")).items()).containsExactly(notCleared);
    }

    @Test
    @DisplayName("find matches a player the void named, or who voided it, within the chosen option")
    void findMatchesAPlayerOrWhoVoided() {
        Assertions.assertThat(shown(VoidShowing.TO_REVIEW, "alice").items()).containsExactly(notCleared, newestToReview);
        Assertions.assertThat(shown(VoidShowing.ALL, "wiitedo").items()).hasSize(4);
        Assertions.assertThat(shown(VoidShowing.ALL, "nobody-by-this-name").matches()).isZero();
    }

    @Test
    @DisplayName("each option reads back from its id, and an unknown id reads as nothing")
    void optionsReadBackFromTheirIds() {
        for (VoidShowing showing : VoidShowing.values()) {
            Assertions.assertThat(VoidShowing.fromId(showing.id())).contains(showing);
        }
        Assertions.assertThat(VoidShowing.fromId("archived")).isEmpty();
    }

    private ListPage<RecordVoid> shown(VoidShowing showing, String find) {
        return showing.query(find, 1)
                .apply(all, recordVoid -> VoidShowing.searchable(recordVoid, NAME), 50);
    }

    private static RecordVoid recordVoid(String name, long at, boolean recordsErased, @Nullable Long reviewedAt,
            Set<UUID> criminals) {
        return new RecordVoid(uuid(name), VoidKind.CASE, Optional.of(uuid("case-" + name)), at, DHS, "Reason " + name,
                recordsErased, criminals.size(), criminals, 0, 0, 0L,
                reviewedAt == null ? OptionalLong.empty() : OptionalLong.of(reviewedAt),
                reviewedAt == null ? Optional.empty() : Optional.of(REVIEWER));
    }

    private static UUID uuid(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
