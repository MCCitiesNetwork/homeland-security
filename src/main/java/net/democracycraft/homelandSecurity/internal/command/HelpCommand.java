package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.Describable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.internal.data.config.game.HelpConfig;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.incendo.cloud.Command;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.component.CommandComponent;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.help.result.CommandEntry;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.permission.Permission;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * {@code /hs help} - every command the sender is allowed to use, one configured line each.
 * <p>
 * The old help walked a registry of command modules this plugin kept for itself. Cloud owns the
 * command tree now, so the list is read back out of the manager instead: whatever was registered
 * is what the help offers, and a command added tomorrow shows up without anyone remembering to
 * list it here.
 * <p>
 * The presentation does not change - {@link HelpRenderer} and {@code help-config.yml} still decide
 * how a line looks, so operators keep the screen they configured.
 */
public record HelpCommand(
        @NotNull HomelandSecurity plugin,
        @NotNull CommandManager<Source> manager
) implements HomelandSecurityCommandBean.Single {

    public HelpCommand {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(manager, "manager");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        // Deliberately unpermissioned, as the old help module was: the screen already shows only
        // what the reader may run, so gating it would hide the list from the very people it is
        // filtered for.
        return builder
                .literal("help")
                .commandDescription(Description.of("Shows every command you are allowed to use"))
                .handler(this::show)
                .build();
    }

    /** Sends the help to whoever ran the command. A bare {@code /hs} from the console comes here too. */
    void show(@NotNull CommandContext<Source> context) {
        Source source = context.sender();
        CommandSender sender = source.source();

        // The root this help belongs to, taken from the command actually being run rather than
        // assumed: the manager may hold other roots, and this screen speaks for one of them.
        CommandComponent<Source> root = context.command().rootComponent();

        HelpRenderer.render(sender, helpConfig(), displayLabel(root), entries(source, root));
    }

    /**
     * The commands under this root that the sender may run, in the order Cloud sorts them.
     * <p>
     * The filtering is Cloud's own help handler rather than a hand-rolled
     * {@code sender.hasPermission} loop. A Cloud permission may be a compound ({@code and} /
     * {@code or}) or a predicate, and a command also carries a sender type - a player-only command
     * is not something the console can run. Asking the manager is the only check that agrees with
     * what dispatch would allow, and a help screen that disagrees with dispatch discloses commands
     * its reader was never meant to see.
     */
    private @NotNull List<HelpRenderer.HelpEntry> entries(
            @NotNull Source source,
            @NotNull CommandComponent<Source> root
    ) {
        List<HelpRenderer.HelpEntry> entries = new ArrayList<>();

        for (CommandEntry<Source> entry : manager.createHelpHandler().queryRootIndex(source).entries()) {
            Command<Source> command = entry.command();
            if (!command.rootComponent().name().equals(root.name())) {
                continue;
            }

            List<CommandComponent<Source>> path = subcommandPath(command);
            entries.add(new HelpRenderer.HelpEntry(
                    fullCommand(source, root, path),
                    describable(path, command),
                    permissionDisplay(command.commandPermission())
            ));
        }

        return entries;
    }

    /**
     * Everything after the root literal, so the line can be printed under the short label players
     * actually type instead of the registered name.
     */
    private static @NotNull List<CommandComponent<Source>> subcommandPath(@NotNull Command<Source> command) {
        List<CommandComponent<Source>> components = command.components();
        return components.isEmpty() ? List.of() : components.subList(1, components.size());
    }

    /**
     * The whole command as a player would type it, arguments included - {@code /hs tool
     * <namespace> <key>}. Cloud's own formatter renders the arguments, so help spells a command
     * the same way its completions and error messages do.
     */
    private @NotNull String fullCommand(
            @NotNull Source source,
            @NotNull CommandComponent<Source> root,
            @NotNull List<CommandComponent<Source>> path
    ) {
        String label = displayLabel(root);
        if (path.isEmpty()) {
            return label;
        }
        return label + " " + manager.commandSyntaxFormatter().apply(source, path, null);
    }

    /**
     * The identity {@link HelpRenderer} prints: named after the literal path, described by the
     * command's own Cloud description. Cloud descriptions are plain strings, so the styling a
     * module description could carry as a component is now left to the configured line template.
     */
    private static @NotNull KeyedDescribable describable(
            @NotNull List<CommandComponent<Source>> path,
            @NotNull Command<Source> command
    ) {
        String name = path.stream()
                .filter(component -> component.type() == CommandComponent.ComponentType.LITERAL)
                .map(CommandComponent::name)
                .reduce((first, second) -> first + " " + second)
                .orElse("");

        return KeyedDescribable.of(
                new NamespacedKey("homelandsecurity", keyOf(name)),
                Describable.of(
                        Component.text(name),
                        Component.text(command.commandDescription().description().textDescription())
                )
        );
    }

    /**
     * A command literal is free-form where a {@link NamespacedKey} is not, and a help screen must
     * not fail to draw because one command was named awkwardly.
     */
    private static @NotNull String keyOf(@NotNull String name) {
        String key = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        return key.isEmpty() ? "root" : key;
    }

    private static @NotNull String permissionDisplay(@NotNull Permission permission) {
        return permission.isEmpty() ? "none" : permission.permissionString();
    }

    /**
     * The label the screen is written in. A root carries its full name and its aliases; the
     * shortest is the one players type, and the one the old help hard-coded as {@code /hs}.
     */
    private static @NotNull String displayLabel(@NotNull CommandComponent<Source> root) {
        return root.aliases().stream()
                .min(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()))
                .map(alias -> "/" + alias)
                .orElse("/" + root.name());
    }

    /** Null while the configs are still loading, which the renderer draws as its plain default. */
    private @Nullable HelpConfig helpConfig() {
        try {
            return plugin.getHelpConfig();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }
}
