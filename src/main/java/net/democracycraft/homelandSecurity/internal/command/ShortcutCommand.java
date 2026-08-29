package net.democracycraft.homelandSecurity.internal.command;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * A top-level command that stands in for a subcommand of a {@link ParentCommand}.
 * <p>
 * Some commands are used often enough to deserve a name of their own: {@code /911} for
 * {@code /hs emergency submit}, {@code /cases} for {@code /hs emergency menu}, {@code /wanted} for
 * {@code /hs wanted}. Rather than each one carrying its own copy of the logic, they hand the sender
 * straight to {@link ParentCommand#dispatch}, so the short name and the long one are the same
 * command - same permissions, same checks, same behavior, forever. Completions are delegated the
 * same way, so a shortcut suggests exactly what the long form suggests.
 */
public class ShortcutCommand implements CommandExecutor, TabCompleter {

    private final @NotNull ParentCommand parent;
    private final @NotNull String[] subcommand;
    private final @NotNull String usage;
    private final boolean forwardArguments;

    /**
     * A shortcut for a subcommand that takes no arguments of its own.
     *
     * @param parent     the command owning the subcommand this stands in for
     * @param usage      the usage line shown when arguments are passed to a shortcut that takes none
     * @param subcommand the subcommand path to run, e.g. {@code "emergency", "menu"}
     */
    public ShortcutCommand(@NotNull ParentCommand parent, @NotNull String usage, @NotNull String @NotNull ... subcommand) {
        this(parent, usage, false, subcommand);
    }

    /**
     * @param forwardArguments whether whatever the player types is appended to the subcommand path.
     *                         Needed by shortcuts that stand in for a subcommand with arguments of
     *                         its own ({@code /wanted create Steve}); shortcuts for a bare
     *                         subcommand leave it off so a typo is answered with their own usage
     *                         line instead of the subcommand complaining about arguments the player
     *                         never typed.
     */
    public ShortcutCommand(
            @NotNull ParentCommand parent,
            @NotNull String usage,
            boolean forwardArguments,
            @NotNull String @NotNull ... subcommand
    ) {
        this.parent = Objects.requireNonNull(parent, "parent");
        this.usage = Objects.requireNonNull(usage, "usage");
        this.forwardArguments = forwardArguments;
        this.subcommand = Objects.requireNonNull(subcommand, "subcommand").clone();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String @NotNull [] args) {
        if (!forwardArguments && args.length > 0) {
            sender.sendMessage(Component.text("Usage: " + usage, NamedTextColor.RED));
            return false;
        }

        return parent.dispatch(sender, fullPath(args));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String @NotNull [] args) {
        if (!forwardArguments) {
            return List.of();
        }
        return parent.complete(sender, fullPath(args));
    }

    /**
     * The subcommand path with whatever the player typed appended, so the parent sees the command
     * exactly as if it had been written out in full.
     */
    private @NotNull String[] fullPath(@NotNull String @NotNull [] args) {
        if (!forwardArguments || args.length == 0) {
            return subcommand;
        }

        String[] path = Arrays.copyOf(subcommand, subcommand.length + args.length);
        System.arraycopy(args, 0, path, subcommand.length, args.length);
        return path;
    }
}
