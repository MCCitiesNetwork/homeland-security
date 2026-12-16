package com.minecraftcitiesnetwork.homelandsecurity.text;

import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.ParsingException;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.CommentedConfigurationNode;

import java.util.Optional;
import java.util.function.Supplier;
import java.util.logging.Logger;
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
 * Static like {@link com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues} and
 * {@link com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames}: configured once at boot and
 * read from everywhere.
 *
 * <h2>Runtime values</h2>
 * Bind them with {@link #value(String, String)}, which inserts them as literal text. Markup gets in
 * only through {@link #markup(String, ComponentLike)}, as an already-built component. Neither can
 * turn a name or a reason into a tag.
 */
public final class Messages {

    private static final @NotNull MessageContainer CONTAINER = new MessageContainer();

    /** The file the lines come from, in the jar and in the data folder. */
    public static final @NotNull String FILE = "messages.yml";

    /** Key of the shared prefix in {@code messages.yml}. */
    private static final @NotNull String PREFIX_KEY = "prefix";

    /** The {@code <prefix>} a chat line opens with, and the space after it. */
    private static final @NotNull Pattern LEADING_PREFIX = Pattern.compile("^\\s*<prefix>\\s*");

    private Messages() {
    }

    /**
     * Loads {@code messages.yml} for the lines the boot sends before its full config load, which
     * reads it again, reports what the file lacks and is what a reload swaps in. Says nothing about
     * the file itself.
     *
     * @return what is wrong with the file when it could not be read, and then nothing was loaded
     */
    public static @NotNull Optional<String> loadEarly(@NotNull Logger logger, @NotNull Supplier<BundledYaml> bundledYaml) {
        try {
            // Seeded from the jar when missing and kept complete like every config file, so a line
            // added in a new release reaches a server whose messages.yml predates it - instead of
            // rendering as its own key until somebody copies it in by hand.
            BundledYaml.Loaded loaded = bundledYaml.get().load(FILE);
            if (loaded.unreadable().isPresent()) {
                return loaded.unreadable();
            }
            apply(loaded.node());
        } catch (Exception failedToLoad) {
            // A missing message renders as its own key, so the plugin stays usable and the broken
            // file is obvious in game rather than only in the log.
            StyledLog.warn(logger, "Messages", "Could not read messages.yml, messages will render as their keys", failedToLoad);
        }
        return Optional.empty();
    }

    /**
     * Swaps in the lines of a parsed {@code messages.yml}. The container is a concurrent map that is
     * never observably empty during the swap, so this is safe from the thread that stores a reload.
     */
    public static void apply(@NotNull CommentedConfigurationNode lines) {
        CONTAINER.load(lines);
    }

    /**
     * The message for a key, or the key itself when it is missing.
     */
    public static @NotNull Component of(@NotNull String key, TagResolver @NotNull ... resolvers) {
        return CONTAINER.messageFor(key, resolvers);
    }

    /**
     * Sends the message for a key. The usual call: {@code Messages.send(player, JAIL_SENTENCE_SET,
     * Messages.value("prisoner", name))}.
     */
    public static void send(@NotNull Audience audience, @NotNull String key, TagResolver @NotNull ... resolvers) {
        audience.sendMessage(of(key, resolvers));
    }

    /** A template without the {@code <prefix>} it opens with, for a line shown in a dialog and not in chat. */
    public static @NotNull String withoutLeadingPrefix(@NotNull String template) {
        return LEADING_PREFIX.matcher(template).replaceFirst("");
    }

    /**
     * The message for a key without the shared prefix in front of it, for a line shown at the top of
     * a dialog rather than in chat. A missing key, or a line that cannot be parsed, renders as the key
     * itself, as {@link #of} does.
     */
    public static @NotNull Component withoutPrefix(@NotNull String key, TagResolver @NotNull ... resolvers) {
        String bare = LEADING_PREFIX.matcher(CONTAINER.miniMessageFormattedFor(key)).replaceFirst("");
        try {
            return MiniMessage.miniMessage().deserialize(bare, resolvers);
        } catch (ParsingException unparsable) {
            // The container does the same for a line it cannot parse: a broken operator edit is
            // visible in game as the key, and never throws on the main thread.
            return Component.text(key);
        }
    }

    /**
     * The shared prefix, already parsed.
     * <p>
     * {@code messages.yml} resolves {@code <prefix>} on its own, but the game-config templates are
     * rendered by {@link com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil},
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
     * The raw string of a key, for a plain fragment bound into another line as a
     * {@link #value(String, String)}, such as {@code the government}.
     * <p>
     * It is not parsed. A value a player can influence is bound with {@code value} and never
     * composed into a template.
     */
    public static @NotNull String template(@NotNull String key) {
        return CONTAINER.miniMessageFormattedFor(key);
    }

    /**
     * Binds {@code <name>} to literal text - a player's name, a reason, an amount, an error string.
     * Markup inside the value is not interpreted.
     * <p>
     * It binds {@code <name_s>} as well, the s of a plural for a count: nothing when the value is 1,
     * an s otherwise, so a line writes {@code <count> clue<count_s>} (see
     * {@link MiniMessageUtil#pluralOf(String)}).
     */
    public static @NotNull TagResolver value(@NotNull String name, @NotNull String text) {
        // The s is worked out only when a line asks for it: this runs for every value of every line.
        return TagResolver.resolver(
                MessageContainer.value(name, text),
                TagResolver.resolver(name + MiniMessageUtil.PLURAL_SUFFIX,
                        (arguments, context) -> Tag.selfClosingInserting(Component.text(MiniMessageUtil.pluralOf(text)))));
    }

    /**
     * Binds {@code <name>} to an already-built component, the only way to get formatting into a
     * slot.
     */
    public static @NotNull TagResolver markup(@NotNull String name, @NotNull ComponentLike component) {
        return MessageContainer.markup(name, component);
    }
}
