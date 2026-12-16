package com.minecraftcitiesnetwork.homelandsecurity.dialog;

import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.profile.AccountLookups;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * What the dialog feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface DialogHost {

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    @NotNull AccountLookups accountLookups();

    @NotNull DialogStyle dialogStyle();

    @NotNull HomelandDatabase homelandDatabase();

    @NotNull LockedFeatureNotificationDialogSettings lockedFeatureNotificationDialogConfig();
}
