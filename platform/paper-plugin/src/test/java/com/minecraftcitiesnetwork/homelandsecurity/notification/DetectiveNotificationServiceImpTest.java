package com.minecraftcitiesnetwork.homelandsecurity.notification;

import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/** The line a detective reads when every step of their case is done. */
class DetectiveNotificationServiceImpTest {

    private static final UUID DETECTIVE_ID = UUID.fromString("0f3a1c2e-0000-4000-8000-0000000000c1");

    @Test
    @DisplayName("every step complete sends the configured line, naming the step just finished and no next one")
    void allStepsCompleteSendsTheConfiguredLine() {
        Player detective = Mockito.mock(Player.class);
        Server server = Mockito.mock(Server.class);
        Mockito.when(server.getPlayer(DETECTIVE_ID)).thenReturn(detective);
        HomelandSecurity plugin = Mockito.mock(HomelandSecurity.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(plugin.detectiveNotificationConfig()).thenReturn(config("Done after %previous_step%, next [%step%]"));
        Investigation<?, ?> investigation = Mockito.mock(Investigation.class);
        Mockito.when(investigation.placeholders()).thenReturn(new HashMap<>());

        new DetectiveNotificationServiceImp(plugin, plugin::offlineMessageService,
                plugin::detectiveNotificationConfig)
                .notifyAllStepsComplete(DETECTIVE_ID, investigation, Component.text("Solve the case"));

        ArgumentCaptor<Component> sent = ArgumentCaptor.forClass(Component.class);
        Mockito.verify(detective).sendMessage(sent.capture());
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(sent.getValue()))
                .isEqualTo("Done after Solve the case, next []");
    }

    @Test
    @DisplayName("a line the operator left blank sends nothing")
    void aBlankLineSendsNothing() {
        Player detective = Mockito.mock(Player.class);
        Server server = Mockito.mock(Server.class);
        Mockito.when(server.getPlayer(DETECTIVE_ID)).thenReturn(detective);
        HomelandSecurity plugin = Mockito.mock(HomelandSecurity.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(plugin.detectiveNotificationConfig()).thenReturn(config(""));
        Investigation<?, ?> investigation = Mockito.mock(Investigation.class);
        Mockito.when(investigation.placeholders()).thenReturn(new HashMap<>());

        new DetectiveNotificationServiceImp(plugin, plugin::offlineMessageService,
                plugin::detectiveNotificationConfig)
                .notifyAllStepsComplete(DETECTIVE_ID, investigation, Component.text("Solve the case"));

        Mockito.verify(detective, Mockito.never()).sendMessage(Mockito.any(Component.class));
    }

    @Test
    @DisplayName("the open-case link is bound only for a step that links, and only when one is written")
    void theOpenCaseLinkIsBoundOnlyWhereWritten() {
        Assertions.assertThat(stepLine("<aqua>[Open]", List.of("solve"), "solve")).isEqualTo("Now Solve [Open]");
        Assertions.assertThat(stepLine("<aqua>[Open]", List.of("solve"), "search")).isEqualTo("Now Solve");
        Assertions.assertThat(stepLine("", List.of("solve"), "solve")).isEqualTo("Now Solve");
    }

    private static String stepLine(String link, List<String> linkingSteps, String stepKey) {
        Player detective = Mockito.mock(Player.class);
        Server server = Mockito.mock(Server.class);
        Mockito.when(server.getPlayer(DETECTIVE_ID)).thenReturn(detective);
        HomelandSecurity plugin = Mockito.mock(HomelandSecurity.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(plugin.detectiveNotificationConfig()).thenReturn(new DetectiveNotificationSettings("a", "b", "c", "d", "e", "f", "g",
                "Now %step% %open%", "", 1.0F, 1.0F, "", link, linkingSteps, "i", "j", "k", "l"));
        Investigation<?, ?> investigation = Mockito.mock(Investigation.class);
        Mockito.when(investigation.placeholders()).thenReturn(new HashMap<>());

        new DetectiveNotificationServiceImp(plugin, plugin::offlineMessageService,
                plugin::detectiveNotificationConfig)
                .notifyStepChanged(DETECTIVE_ID, investigation, stepKey, Component.text("Solve"), Component.text("Search"));

        ArgumentCaptor<Component> sent = ArgumentCaptor.forClass(Component.class);
        Mockito.verify(detective).sendMessage(sent.capture());
        return PlainTextComponentSerializer.plainText().serialize(sent.getValue());
    }

    @Test
    @DisplayName("the inactivity reason gives the limit as a length of time")
    void theInactivityReasonNamesTheLimit() {
        DetectiveNotificationSettings settings = new DetectiveNotificationSettings("a", "b", "c", "d", "e", "f", "g", "h", "",
                1.0F, 1.0F, "", "", List.of(), "i", "j", "k", "no case activity for over %duration%");

        Assertions.assertThat(settings.inactivityReasonAfter(Duration.ofHours(48).toMillis()))
                .isEqualTo("no case activity for over 48h 0m 0s");
    }

    private static DetectiveNotificationSettings config(String allStepsComplete) {
        return new DetectiveNotificationSettings("a", "b", "c", "d", "e", "f", "g", "h", "", 1.0F, 1.0F, allStepsComplete, "", List.of(), "i", "j", "k", "l");
    }
}
