package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * A screen about one case: the case screen, a screen under it, Case Admin, or a record's summary of
 * the case. Deleting a case lands on none of these, since each would show a case that is gone.
 */
public interface SingleCaseScreen extends NavigableMenu {

    /** The case this screen is about. */
    @NotNull UUID caseId();
}
