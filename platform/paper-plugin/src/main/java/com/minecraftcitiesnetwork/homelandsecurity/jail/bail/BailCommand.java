package com.minecraftcitiesnetwork.homelandsecurity.jail.bail;

import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.SentenceSnapshot;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

/**
 * {@code /hs bail [player]} - quotes a prisoner's bail and, for a player, opens the dialog to pay it.
 * <p>
 * The target is optional because the common case is a prisoner paying their own way out; naming
 * somebody else is the wider, separately permissioned act.
 */
public final class BailCommand {

    private static final @NotNull String TARGET = "player";

    private BailCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull JailHost plugin) {
        Command<CommandSourceStack> bail = context -> execute(plugin, context);
        // Any-of gate only: which of the two nodes is actually required depends on whether
        // a target was named, so the self/other split is decided in the handler.
        commands.hs().then(Commands.literal("bail")
                .requires(CommandGates.anyOf(BailMenu.MAY_PAY.any()))
                .executes(bail)
                // A free string rather than a player argument: bail may be paid for somebody who is
                // offline, or who has never joined, and PlayerTargetResolver reaches Mojang for them.
                // Prisoners are suggested only to a sender who may pay somebody else's bail.
                .then(Commands.argument(TARGET, StringArgumentType.word())
                        .suggests(CommandPlayers.prisonerNamesFor(
                                sender -> BailMenu.MAY_PAY.allows(sender, false), plugin::jailingManager))
                        .executes(bail)));
        commands.help("/hs bail [player]", "Pays your own or another prisoner's bail", BailMenu.MAY_PAY.any());
    }

    private static int execute(@NotNull JailHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);

        if (!plugin.isInvestigationManagerReady()) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return Command.SINGLE_SUCCESS;
        }

        Optional<String> target = CommandArguments.optionalString(context, TARGET);
        if (target.isEmpty()) {
            if (!(sender instanceof Player player)) {
                Messages.send(sender, MessageKeys.COMMON_CONSOLE_NEEDS_PLAYER,
                        Messages.value("usage", "/hs bail <player>"));
                return Command.SINGLE_SUCCESS;
            }
            showBailIfAllowed(plugin, sender, player.getUniqueId(), player.getName());
            return Command.SINGLE_SUCCESS;
        }

        // Whose bail it is decides which permission it needs. A player who types their own name is
        // paying their own bail, so that name is resolved and judged by the account. Anybody else's
        // name, from a sender who may not pay for others, is refused before any lookup: a lookup
        // would tell them which names have an account.
        String typed = target.orElseThrow();
        if (refusedBeforeLookup(sender, typed)) {
            Messages.send(sender, MessageKeys.BAIL_OTHERS_NO_PERMISSION);
            return Command.SINGLE_SUCCESS;
        }
        CommandPlayers.withTarget(plugin, sender, typed, MessageKeys.COMMON_PLAYER_LOOKUP_FAILED,
                resolved -> showBailIfAllowed(plugin, sender, resolved.uniqueIdentifier(), resolved.name()));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Whether {@code typed} is refused without looking it up: the sender may not pay for others, and
     * what they typed is not their own name, in any case, or their own account id.
     */
    static boolean refusedBeforeLookup(@NotNull CommandSender sender, @NotNull String typed) {
        if (BailMenu.MAY_PAY.allows(sender, false)) {
            return false;
        }
        String name = typed.strip();
        return !(sender instanceof Player player)
                || !(player.getName().equalsIgnoreCase(name) || player.getUniqueId().toString().equalsIgnoreCase(name));
    }

    private static void showBailIfAllowed(
            @NotNull JailHost plugin, @NotNull CommandSender sender, @NotNull UUID prisonerId, @NotNull String prisonerName) {
        refusal(sender, prisonerId).ifPresentOrElse(
                key -> Messages.send(sender, key),
                () -> showBail(plugin, sender, prisonerId, prisonerName));
    }

    /**
     * The line that refuses {@code sender} the bail of {@code prisonerId}, or empty when they may see
     * it: their own with {@code jail.bail.self} or {@code jail.bail}, anybody else's with
     * {@code jail.bail}. Whose it is is told by the account, not by the name typed.
     */
    static @NotNull Optional<String> refusal(@NotNull CommandSender sender, @NotNull UUID prisonerId) {
        boolean own = sender instanceof Player player && player.getUniqueId().equals(prisonerId);
        if (BailMenu.MAY_PAY.allows(sender, own)) {
            return Optional.empty();
        }
        return Optional.of(own ? MessageKeys.BAIL_OWN_NO_PERMISSION : MessageKeys.BAIL_OTHERS_NO_PERMISSION);
    }

    private static void showBail(@NotNull JailHost plugin, @NotNull CommandSender sender, @NotNull UUID prisonerId, @NotNull String prisonerName) {
        JailingManager jailingManager = plugin.jailingManager();

        long remainingMs = jailingManager.getRemainingSentenceMs(prisonerId).orElse(0L);
        Optional<SentenceSnapshot> row = jailingManager.getActiveSentence(prisonerId);
        OptionalDouble price = plugin.bailService().calculateBail(prisonerId);

        Optional<BailConfig> bailConfig = bailConfig(plugin);
        String payerName = sender.getName();
        String amountText = price.isEmpty() ? "" : plugin.economyService().format(price.getAsDouble());

        BailMenuConfig menuConfig = new BailMenuConfig(
                plugin.jailMenuConfigProvider().bailMenuConfig(),
                row.map(sentence -> buildPlaceholders(prisonerName, payerName, remainingMs, amountText, sentence))
                        .orElseGet(() -> buildPlaceholders(prisonerName, payerName, remainingMs, amountText))
        );

        if (bailConfig.filter(BailConfig::isOperational).isEmpty()) {
            sender.sendMessage(menuConfig.bailsDisabledMessage().orElseGet(
                    () -> Messages.of(MessageKeys.BAIL_UNAVAILABLE)));
            return;
        }

        if (remainingMs <= 0) {
            sender.sendMessage(menuConfig.notJailedMessage().orElseGet(
                    () -> Messages.of(MessageKeys.BAIL_NO_SENTENCE, Messages.value("prisoner", prisonerName))));
            return;
        }

        // A sentence still to serve with no price is a bail the service refuses to offer: too large,
        // or rounding to nothing. It says what payBail says, that bail is not available.
        if (price.isEmpty()) {
            sender.sendMessage(menuConfig.bailsDisabledMessage().orElseGet(
                    () -> Messages.of(MessageKeys.BAIL_UNAVAILABLE)));
            return;
        }

        if (sender instanceof Player viewer) {
            BailMenu.open(plugin, menuConfig, viewer, prisonerId);
            return;
        }

        // Console cannot pay, so it just gets the quote.
        Messages.send(sender, MessageKeys.BAIL_HEADER, Messages.value("prisoner", prisonerName));
        Messages.send(sender, MessageKeys.BAIL_REMAINING, Messages.value("remaining", DurationUtil.format(remainingMs)));
        Messages.send(sender, MessageKeys.BAIL_PRICE, Messages.value("amount", amountText));
    }

    /** A prisoner with no jail row on record still gets a screen, with the fallbacks below. */
    private static @NotNull Map<String, String> buildPlaceholders(
            @NotNull String prisonerName,
            @NotNull String payerName,
            long remainingMs,
            @NotNull String amountText
    ) {
        return placeholders(prisonerName, payerName, remainingMs, amountText, "unknown", "N/A");
    }

    private static @NotNull Map<String, String> buildPlaceholders(
            @NotNull String prisonerName,
            @NotNull String payerName,
            long remainingMs,
            @NotNull String amountText,
            @NotNull SentenceSnapshot row
    ) {
        return placeholders(prisonerName, payerName, remainingMs, amountText,
                row.jailRegionIdentifier().orElse("unknown"), row.reason().orElse("N/A"));
    }

    static @NotNull Map<String, String> placeholders(
            @NotNull String prisonerName,
            @NotNull String payerName,
            long remainingMs,
            @NotNull String amountText,
            @NotNull String jailName,
            @NotNull String reason
    ) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", prisonerName);
        placeholders.put("%payer_name%", payerName);
        placeholders.put("%remaining_time%", DurationUtil.format(remainingMs));
        placeholders.put("%amount%", amountText);
        // No longer needed: %amount% carries the economy's own symbol. Bound to nothing so an old template reads cleanly.
        placeholders.put("%symbol%", "");
        placeholders.put("%jail_name%", jailName);
        placeholders.put("%reason%", reason);
        return placeholders;
    }

    private static @NotNull Optional<BailConfig> bailConfig(@NotNull JailHost plugin) {
        try {
            return Optional.of(plugin.bailConfig());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}
