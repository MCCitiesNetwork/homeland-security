package net.democracycraft.homelandSecurity.api.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Reduces a stored investigation title to the text a menu should show.
 * <p>
 * A title is display data, not identity - {@link CaseReference} is what identifies an
 * investigation to a command. Titles used to be generated with their own label baked in
 * ("Investigation: Murder of Steve"), which then stacked with the label the menu adds, so the
 * detail dialog read "Murder Report: Investigation: Murder of Steve". New titles are generated
 * without a label; this strips the old one from investigations created before that change, so both
 * read the same without rewriting stored rows.
 */
public final class InvestigationTitles {

    private static final String LEGACY_LABEL = "investigation:";

    private InvestigationTitles() {
    }

    public static @NotNull String display(@Nullable Component title) {
        return title == null ? "" : display(PlainTextComponentSerializer.plainText().serialize(title));
    }

    public static @NotNull String display(@Nullable String storedTitle) {
        if (storedTitle == null) {
            return "";
        }

        String trimmed = storedTitle.strip();
        if (trimmed.toLowerCase(Locale.ROOT).startsWith(LEGACY_LABEL)) {
            return trimmed.substring(LEGACY_LABEL.length()).strip();
        }
        return trimmed;
    }
}
