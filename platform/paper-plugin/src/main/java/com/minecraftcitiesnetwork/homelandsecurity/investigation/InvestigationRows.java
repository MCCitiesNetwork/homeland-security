package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationTitles;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The one way an investigation renders as a list row: the case name tinted with its status
 * colour, so a row says its state without spending width on a status word.
 * <p>
 * Three screens list investigations this way - the case board, the record lists, the admin
 * search - and each used to compose the same placeholders by hand. Templates get two kinds:
 * {@code %status_color%} and {@code %status%} are <em>styled</em>, inlined before parsing so
 * their markup applies; {@code %title%} and {@code %reference%} are <em>values</em>, bound as
 * literal text so a player-authored title can never become markup.
 */
public final class InvestigationRows {

    private InvestigationRows() {
    }

    /** Styled inlays: composed into the template before it is parsed. */
    public static @NotNull Map<String, String> styled(@NotNull Investigation<?, ?> investigation) {
        Map<String, String> styled = new LinkedHashMap<>();
        styled.put("%status_color%", DisplayValues.statusColorTag(investigation.status()));
        styled.put("%status%", DisplayValues.statusMarkup(investigation.status()));
        return styled;
    }

    /** Literal values: bound as text, never parsed as markup. */
    public static @NotNull Map<String, String> values(@NotNull Investigation<?, ?> investigation) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("%title%", InvestigationTitles.display(investigation.title()));
        values.put("%reference%", CaseReference.label(investigation.uniqueIdentifier()));
        return values;
    }

    /** Renders one row from a template carrying any of the four placeholders. */
    public static @NotNull Component label(@NotNull String template, @NotNull Investigation<?, ?> investigation) {
        return MiniMessageUtil.parseOrPlain(
                MiniMessageUtil.composeTemplate(template, styled(investigation)),
                values(investigation));
    }
}
