package com.minecraftcitiesnetwork.homelandsecurity.util;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

class SaveQueueTest {

    private final SaveQueue<String> queue = new SaveQueue<>();
    private final List<String> started = new ArrayList<>();

    private CompletableFuture<String> save(String name, CompletableFuture<String> result) {
        return queue.queue("case", () -> {
            started.add(name);
            return result;
        });
    }

    @Test
    void aSaveStartsOnlyOnceTheOneBeforeItOfTheSameKeyHasEnded() {
        CompletableFuture<String> first = new CompletableFuture<>();
        CompletableFuture<String> second = new CompletableFuture<>();
        save("first", first);
        CompletableFuture<String> queued = save("second", second);

        Assertions.assertThat(started).containsExactly("first");

        first.complete("one");
        Assertions.assertThat(started).containsExactly("first", "second");

        second.complete("two");
        Assertions.assertThat(queued.join()).isEqualTo("two");
    }

    @Test
    void anotherKeyDoesNotWait() {
        save("first", new CompletableFuture<>());
        queue.queue("other case", () -> {
            started.add("other");
            return new CompletableFuture<String>();
        });

        Assertions.assertThat(started).containsExactly("first", "other");
    }

    @Test
    void allIsDoneOnceEverySaveQueuedHasEndedFailedOnesIncluded() {
        CompletableFuture<String> first = new CompletableFuture<>();
        CompletableFuture<String> second = new CompletableFuture<>();
        CompletableFuture<String> other = new CompletableFuture<>();
        save("first", first);
        save("second", second);
        queue.queue("other case", () -> other);

        CompletableFuture<Void> all = queue.all();
        first.completeExceptionally(new IllegalStateException("the first failed"));
        other.complete("other");
        Assertions.assertThat(all).isNotDone();

        second.complete("two");
        Assertions.assertThat(all).isCompleted();
    }

    @Test
    void allAlsoWaitsForASaveQueuedWhileItWaited() {
        CompletableFuture<String> first = new CompletableFuture<>();
        CompletableFuture<String> followUp = new CompletableFuture<>();
        save("first", first);

        CompletableFuture<Void> all = queue.all();
        queue.queue("another case", () -> followUp);
        first.complete("one");
        Assertions.assertThat(all).isNotDone();

        followUp.complete("two");
        Assertions.assertThat(all).isCompleted();
    }

    @Test
    void theKeyLeavesWhenItsLastSaveEnds() {
        CompletableFuture<String> only = new CompletableFuture<>();
        CompletableFuture<String> queued = save("only", only);
        Assertions.assertThat(queue.isQueued("case")).isTrue();

        only.complete("done");

        Assertions.assertThat(queued.join()).isEqualTo("done");
        Assertions.assertThat(queue.isQueued("case")).isFalse();
    }

    @Test
    void aSaveQueuedBehindARunningOneKeepsTheKey() {
        CompletableFuture<String> first = new CompletableFuture<>();
        CompletableFuture<String> second = new CompletableFuture<>();
        save("first", first);
        save("second", second);

        first.complete("one");
        Assertions.assertThat(queue.isQueued("case")).isTrue();

        second.complete("two");
        Assertions.assertThat(queue.isQueued("case")).isFalse();
    }

    @Test
    void aFailedSaveFailsItsOwnFutureAndDoesNotHoldUpTheNext() {
        CompletableFuture<String> first = new CompletableFuture<>();
        CompletableFuture<String> failed = save("first", first);
        CompletableFuture<String> next = save("second", CompletableFuture.completedFuture("two"));

        first.completeExceptionally(new IllegalStateException("write refused"));

        Assertions.assertThatThrownBy(failed::join)
                .isInstanceOf(CompletionException.class)
                .hasRootCauseMessage("write refused");
        Assertions.assertThat(next.join()).isEqualTo("two");
        Assertions.assertThat(queue.isQueued("case")).isFalse();
    }

    @Test
    void aSaveThatThrowsFailsItsFutureAndLeavesTheQueue() {
        CompletableFuture<String> thrown = queue.queue("case", () -> {
            throw new IllegalStateException("no session");
        });

        Assertions.assertThatThrownBy(thrown::join).hasRootCauseMessage("no session");
        Assertions.assertThat(queue.isQueued("case")).isFalse();
    }

    @Test
    void aSaveMayQueueAnotherOfItsOwnKeyAndThatOneRunsAfterIt() {
        List<CompletableFuture<String>> inner = new ArrayList<>();
        CompletableFuture<String> outer = queue.queue("case", () -> {
            started.add("outer");
            inner.add(save("inner", CompletableFuture.completedFuture("two")));
            return CompletableFuture.completedFuture("one");
        });

        Assertions.assertThat(outer.join()).isEqualTo("one");
        Assertions.assertThat(inner).singleElement().satisfies(save -> Assertions.assertThat(save.join()).isEqualTo("two"));
        Assertions.assertThat(started).containsExactly("outer", "inner");
        Assertions.assertThat(queue.isQueued("case")).isFalse();
    }
}
