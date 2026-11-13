package net.democracycraft.homelandSecurity.internal.util.message;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigManager;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.BundledYaml;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Pattern;


/**
 * Every line this plugin says to a player.
 * <p>
 * Messages used to be built in Java, one {@code Component.text("...")} at a time, which meant the
 * wording could not be changed without a build, nothing shared a prefix, and the same idea was
 * phrased differently in different commands. They now live in {@code messages.yml} under dotted
 * keys, exactly as Realty's do, so a line reads the same across the network's plugins and is edited
 * rather than recompiled.
 * <p>
 * Static like {@link net.democracycraft.homelandSecurity.api.util.DisplayValues} and
 * {@link net.democracycraft.homelandSecurity.api.util.PlayerNames}: configured once at boot and
 * read from everywhere.
 *
 * <h2>Runtime values</h2>
 * Bind them with {@link #value(String, String)}, which inserts them as literal text. Markup gets in
 * only through {@link #markup(String, ComponentLike)}, as an already-built component. Neither can
 * turn a name or a reason into a tag.
 */
public final class Messages {

    private static final MessageContainer CONTAINER = new MessageContainer();

    /** Key of the shared prefix in {@code messages.yml}. */
    private static final String PREFIX_KEY = "prefix";

    /** The {@code <prefix>} a chat line opens with, and the space after it. */
    private static final Pattern LEADING_PREFIX = Pattern.compile("^\\s*<prefix>\\s*");

    private Messages() {
    }

    /**
     * Loads {@code messages.yml}, writing the shipped defaults first if the server has none.
     * Safe to call again for a reload: the container swaps its contents rather than emptying.
     */
    public static void load(@NotNull HomelandSecurity plugin) {
        try {
            // Seeded from the jar when missing and kept complete like every config file, so a line
            // added in a new release reaches a server whose messages.yml predates it - instead of
            // rendering as its own key until somebody copies it in by hand.
            BundledYaml.Loaded loaded = plugin.getBundledYaml().load("messages.yml");
            ConfigManager.report(plugin.getComponentLogger(), loaded);
            CONTAINER.load(loaded.node());
        } catch (Exception failedToLoad) {
            // A missing message renders as its own key, so the plugin stays usable and the broken
            // file is obvious in game rather than only in the log.
            StyledLog.warn(plugin.getComponentLogger(), Component.text(
                    "Could not read messages.yml, messages will render as their keys: " + failedToLoad.getMessage()));
        }
    }

    /**
     * The message for a key, or the key itself when it is missing.
     */
    public static @NotNull Component of(@NotNull String key, @NotNull TagResolver... resolvers) {
        return CONTAINER.messageFor(key, resolvers);
    }

    /**
     * Sends the message for a key. The usual call: {@code Messages.send(player, JAIL_SENTENCE_SET,
     * Messages.value("prisoner", name))}.
     */
    public static void send(@NotNull Audience audience, @NotNull String key, @NotNull TagResolver... resolvers) {
        audience.sendMessage(of(key, resolvers));
    }

    /**
     * The message for a key without the shared prefix in front of it, for a line shown at the top of
     * a dialog rather than in chat. A missing key renders as the key itself, as {@link #of} does.
     */
    public static @NotNull Component withoutPrefix(@NotNull String key, @NotNull TagResolver... resolvers) {
        String bare = LEADING_PREFIX.matcher(CONTAINER.miniMessageFormattedFor(key)).replaceFirst("");
        return MiniMessage.miniMessage().deserialize(bare, resolvers);
    }

    /**
     * The shared prefix, already parsed.
     * <p>
     * {@code messages.yml} resolves {@code <prefix>} on its own, but the game-config templates are
     * rendered by {@link net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil},
     * which has no message file to read it from. This is where it gets one, so a notification
     * written in {@code game-config/} looks like a line written here.
     * <p>
     * Empty when the file carries no prefix: putting the literal word "prefix" in front of a
     * notification would be worse than the missing decoration, which is the same call
     * {@code MessageContainer} makes for its own messages.
     */
    public static @NotNull Component prefix() {
        String raw = CONTAINER.miniMessageFormattedFor(PREFIX_KEY);
        // A missing key renders as the key itself, which is the only way this can come back
        // unparsed - there is no message whose text is its own name.
        return PREFIX_KEY.equals(raw) ? Component.empty() : CONTAINER.messageFor(PREFIX_KEY);
    }

    /**
     * The raw template for a key, unparsed, or the key itself when it is missing.
     * <p>
     * For the one thing binding cannot do: a MiniMessage tag argument is literal text, so a value
     * bound as a tag is invisible inside {@code <click:run_command:'...'>} and the command runs
     * with the word rather than the value. A template that carries a click therefore has to be
     * composed before it is parsed.
     * <p>
     * <strong>Compose only values that cannot be markup</strong> - a case reference, an id, a
     * number. Anything a player can influence goes through {@link #value(String, String)}, or the
     * injection hole this API exists to close is back.
     */
    public static @NotNull String template(@NotNull String key) {
        return CONTAINER.miniMessageFormattedFor(key);
    }

    /**
     * Binds {@code <name>} to literal text - a player's name, a reason, an amount, an error string.
     * Markup inside the value is not interpreted.
     */
    public static @NotNull TagResolver value(@NotNull String name, @Nullable String text) {
        return MessageContainer.value(name, text == null ? "" : text);
    }

    /**
     * Binds {@code <name>} to an already-built component, the only way to get formatting into a
     * slot.
     */
    public static @NotNull TagResolver markup(@NotNull String name, @NotNull ComponentLike component) {
        return MessageContainer.markup(name, component);
    }
}
