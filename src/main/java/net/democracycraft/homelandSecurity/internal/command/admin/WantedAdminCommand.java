package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.EnumParser;
import org.incendo.cloud.parser.standard.IntegerParser;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /hs admin wanted <player> add|remove|set <amount>} - adds, removes or sets a player's
 * wanted level.
 */
public record WantedAdminCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    private static final String PLAYER = "player";
    private static final String OPERATION = "operation";
    private static final String AMOUNT = "amount";

    /** How the amount is applied to the level the record already carries. */
    private enum Operation {
        ADD,
        REMOVE,
        SET;

        /** Lower case is what the player typed and what the audit reason records. */
        private @NotNull String label() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public WantedAdminCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("admin")
                .literal("wanted")
                .commandDescription(Description.of("Adds, removes or sets a player's wanted level"))
                .permission(HomelandSecurityPermission.ADMIN_TOOLS.getPermission())
                // A plain string rather than OfflinePlayerParser: the target may be offline or
                // never seen here, and PlayerTargetResolver reaches Mojang for it off the main
                // thread, where the Bukkit parser would block the server to do the same lookup.
                .required(PLAYER, StringParser.stringParser(), onlinePlayerSuggestions())
                .required(OPERATION, EnumParser.enumParser(Operation.class))
                // Unbounded, because a negative amount is a rule of the wanted system with its own
                // message, not a malformed argument.
                .required(AMOUNT, IntegerParser.integerParser())
                .handler(this::execute)
                .build();
    }

    private @NotNull SuggestionProvider<Source> onlinePlayerSuggestions() {
        return SuggestionProvider.blockingStrings((context, input) -> {
            String partial = input.peekString().toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(partial))
                    .toList();
        });
    }

    private void execute(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();

        String playerArg = context.get(PLAYER);
        Operation operation = context.get(OPERATION);
        int amount = context.get(AMOUNT);

        if (amount < 0) {
            Messages.send(sender, MessageKeys.ADMIN_WANTED_AMOUNT_NEGATIVE);
            return;
        }

        String actorIdentifier = sender instanceof Player playerSender
                ? "player:" + playerSender.getName()
                : "admin:console";

        resolvePlayerUuid(playerArg).thenAccept(uuid -> {
            if (uuid == null) {
                Messages.send(sender, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", playerArg));
                return;
            }

            plugin.getPlayerRecordManager().getOrCreateCriminalRecord(uuid)
                    // The wanted mutation fires WantedLevelChangedEvent, so it runs on the main thread.
                    .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                        int oldLevel = record.getWantedLevel();
                        int delta = switch (operation) {
                            case ADD -> amount;
                            case REMOVE -> -amount;
                            case SET -> amount - oldLevel;
                        };

                        record.recordWantedLevelChange(actorIdentifier, "Admin wanted " + operation.label(), null, delta);

                        int newLevel = record.getWantedLevel();

                        plugin.getPlayerRecordManager().saveCriminalRecord(record)
                                .thenRun(() -> Messages.send(sender, MessageKeys.ADMIN_WANTED_LEVEL_UPDATED,
                                        Messages.value("player", playerArg),
                                        Messages.value("from", String.valueOf(oldLevel)),
                                        Messages.value("to", String.valueOf(newLevel))))
                                .exceptionally(ex -> {
                                    Messages.send(sender, MessageKeys.ADMIN_WANTED_SAVE_FAILED, Messages.value("error", ex.getMessage()));
                                    return null;
                                });
                    }))
                    .exceptionally(ex -> {
                        Messages.send(sender, MessageKeys.ADMIN_WANTED_RECORD_LOAD_FAILED, Messages.value("error", ex.getMessage()));
                        return null;
                    });
        }).exceptionally(ex -> {
            Messages.send(sender, MessageKeys.COMMON_PLAYER_LOOKUP_FAILED, Messages.value("error", ex.getMessage()));
            return null;
        });
    }

    private @NotNull CompletableFuture<UUID> resolvePlayerUuid(@NotNull String playerArg) {
        return PlayerTargetResolver.resolve(plugin, playerArg)
                .thenApply(target -> target != null ? target.uniqueIdentifier() : null);
    }
}
