package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import java.util.Optional;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * What the fine feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface FineHost extends CommandHost, DialogHost {

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    /** The same plugin, as the jail feature sees it. */
    @NotNull JailHost jailHost();

    /** The same plugin, as the record feature sees it. */
    @NotNull RecordHost recordHost();

    @NotNull DebtDetailMenuSettings debtDetailMenuConfig();

    @NotNull Optional<FineDebts> findFineDebts();

    @NotNull FineCollectionService fineCollectionService();

    @NotNull MyDebtsMenuSettings myDebtsMenuConfig();

    @NotNull OutstandingDebtsMenuSettings outstandingDebtsMenuConfig();

    @NotNull PayAllConfirmMenuSettings payAllConfirmMenuConfig();

    @NotNull PayoutService payoutService();

    @NotNull PlayerDebtsMenuSettings playerDebtsMenuConfig();

    @NotNull PlayerRecordManager playerRecordManager();
}
