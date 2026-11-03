package net.democracycraft.homelandSecurity.internal.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LedgerMessagesTest {

    @Test
    void aMessageThatFitsIsLeftAlone() {
        String message = "Fine: " + "x".repeat(LedgerMessages.MAX_LENGTH - 6);

        assertThat(LedgerMessages.fit(message)).isEqualTo(message);
    }

    @Test
    void aLongReasonIsCutToTheColumnAndSaysSo() {
        String fitted = LedgerMessages.fit("Fine: " + "Murder of a bystander. ".repeat(40));

        assertThat(fitted.codePointCount(0, fitted.length())).isLessThanOrEqualTo(LedgerMessages.MAX_LENGTH);
        assertThat(fitted).startsWith("Fine: Murder of a bystander.").endsWith("…");
    }

    @Test
    void anEmojiAtTheCutIsNeverSplitInHalf() {
        String fitted = LedgerMessages.fit("🚓".repeat(LedgerMessages.MAX_LENGTH + 10));

        assertThat(fitted.codePointCount(0, fitted.length())).isEqualTo(LedgerMessages.MAX_LENGTH);
        assertThat(fitted).isEqualTo("🚓".repeat(LedgerMessages.MAX_LENGTH - 1) + "…");
    }
}
