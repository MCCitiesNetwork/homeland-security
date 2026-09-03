package net.democracycraft.homelandSecurity.internal.data.config.notification;

import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * What every notification template gets before its runtime values are bound.
 *
 * <h2>Why the case reference is composed and nothing else is</h2>
 * A MiniMessage tag argument is literal text. A value bound as a tag - which is how every runtime
 * value reaches a template, so that a stored name or reason can never become markup - is therefore
 * invisible inside {@code <click:run_command:'...'>}: the command runs with the word, not the
 * value. Written as a bound placeholder, a link out of a notification cannot know which case it
 * points at.
 * <p>
 * So the reference, and only the reference, is substituted into the template before it is parsed.
 * That is safe here in a way it would not be for a title or a player name, and not as a judgement
 * call: {@code CaseReference.of} renders a UUID as eight hex characters and a hyphen, so there is
 * no input to it that produces a tag. Everything else in the map stays bound and stays inert.
 * <p>
 * The result is that any notification template in these files can carry its own click - the label,
 * the command and whether there is a link at all are written in MiniMessage by whoever edits the
 * file, rather than assembled in Java for the one message somebody thought of.
 */
final class NotificationTemplates {

    /** The one placeholder composed rather than bound. */
    private static final String CASE_REFERENCE = "%investigation_id%";

    private NotificationTemplates() {
    }

    /**
     * Substitutes the case reference into a template, leaving every other placeholder for the
     * binding pass.
     *
     * @param template     the configured template, or null
     * @param placeholders the notification's placeholder map
     * @return the template with the reference substituted, or null when the template was null
     */
    static @Nullable String withCaseReference(@Nullable String template, @NotNull Map<String, String> placeholders) {
        if (template == null || !template.contains(CASE_REFERENCE)) {
            return template;
        }
        return MiniMessageUtil.composeTemplate(
                template, Map.of(CASE_REFERENCE, placeholders.getOrDefault(CASE_REFERENCE, "")));
    }
}
