package net.democracycraft.homelandSecurity.internal.data.config.notification;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Message templates for what a victim is told about their own case.
 * <p>
 * Separate from the detective templates because the audience is: a detective is told about work,
 * a victim about something that happened to them. A blank template disables that notification, so
 * a server that would rather not name a culprit to the person they killed can turn it off without
 * touching code.
 */
@Configurable(name = "GeneratedVictimNotificationConfig")
public class VictimNotificationConfig {

    @ConfigValue(fieldName = "case-solved-minimessage", comment = "Sent to the victim of a solved case, once, when it is closed. Placeholders: %investigation_...%, %perpetrators% (the names of everyone held responsible, comma separated) and %perpetrator_count%. Leave empty to disable, e.g. if naming the culprit to the victim is not wanted in roleplay.")
    private final String caseSolvedMiniMessage;

    @ConfigValue(fieldName = "case-solved-no-perpetrator-minimessage", comment = "Sent instead when the case was closed with nobody held responsible. Placeholders: %investigation_...%. Leave empty to disable.")
    private final String caseSolvedNoPerpetratorMiniMessage;

    public VictimNotificationConfig(
            @Nullable String caseSolvedMiniMessage,
            @Nullable String caseSolvedNoPerpetratorMiniMessage
    ) {
        this.caseSolvedMiniMessage = caseSolvedMiniMessage;
        this.caseSolvedNoPerpetratorMiniMessage = caseSolvedNoPerpetratorMiniMessage;
    }

    public VictimNotificationConfig(@NotNull GeneratedVictimNotificationConfig generated) {
        this(
                generated.getCaseSolvedMiniMessage(),
                generated.getCaseSolvedNoPerpetratorMiniMessage()
        );
    }

    /**
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getCaseSolvedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(caseSolvedMiniMessage, placeholders);
    }

    /**
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getCaseSolvedNoPerpetratorNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(caseSolvedNoPerpetratorMiniMessage, placeholders);
    }

    private static @Nullable Component parseOrNull(@Nullable String template, @NotNull Map<String, String> placeholders) {
        if (template == null || template.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(
                NotificationTemplates.withCaseReference(template, placeholders), placeholders);
    }
}
