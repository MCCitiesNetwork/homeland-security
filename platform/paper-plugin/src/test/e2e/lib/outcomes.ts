import type { Bot } from 'mineflayer';
import type { PlayerWrapper } from '@plugwright/runner';
import { readDialog } from './dialogs.js';

/** How long a command is given to answer before it is called silent. */
const ANSWER_MS = 1500;

/** How long a command called silent is given the second time it is run. */
const RETRY_MS = 5000;

/**
 * How long to go on listening after the last thing the command said. A screen that has to load
 * shows its loading dialog at once and the screen it loads after, so the first dialog is not the
 * answer; this is long enough for a database read.
 */
const QUIET_MS = 500;

/**
 * The least time between two chat lines or commands from one bot. The server counts each one as 20
 * against a limit of 200 and takes 1 off every tick, so a bot that sends more than one a second,
 * even briefly, is kicked for spamming. A command that answers quicker than this still waits.
 */
const CHAT_GAP_MS = 1050;

const lastSent = new WeakMap<Bot, number>();

async function keepChatGap(bot: Bot): Promise<void> {
    const wait = (lastSent.get(bot) ?? 0) + CHAT_GAP_MS - Date.now();
    if (wait > 0) await new Promise(resolve => setTimeout(resolve, wait));
    lastSent.set(bot, Date.now());
}

interface Heard {
    titles: string[];
    lines: string[];
    /** For each line, the part of it shown in underline. */
    underlined: string[];
}

/** What the server puts after the place it stopped reading a command it could not parse. */
const MARKER = '<--[HERE]';

/** What the server puts in front of the end of a command it shows cut short. */
const ELLIPSIS = '...';

/** The text of {@code part} and every part inside it that is underlined, itself or by inheritance. */
function underlinedText(part: unknown, inherited: boolean): string {
    if (typeof part !== 'object' || part === null) return '';
    const fields = part as { text?: unknown; underlined?: unknown; extra?: unknown };
    const underlined = fields.underlined === undefined ? inherited : fields.underlined === true || fields.underlined === 1;
    const own = underlined && typeof fields.text === 'string' ? fields.text : '';
    const extra = Array.isArray(fields.extra) ? fields.extra : [];
    return own + extra.map(child => underlinedText(child, underlined)).join('');
}

/**
 * The server answers a command it could not parse with the error and, on a line under it, the end
 * of what was typed followed by the marker: up to ten characters before the place it stopped
 * reading, after "..." when more came before them, and the rest underlined. Those ten characters are cut from wherever they fall, which on
 * some runs is inside the bot's own name. So the line is written again from the whole command, with
 * the marker at the place the server stopped, which is what shows a moved argument boundary.
 *
 * @param unread the underlined part: what was typed after the place it stopped
 */
function echoLine(command: string, echo: string, unread: string): string {
    const input = command.startsWith('/') ? command.slice(1) : command;
    const shown = echo.slice(0, echo.length - MARKER.length);
    const tail = shown.startsWith(ELLIPSIS) ? shown.slice(ELLIPSIS.length) : shown;
    // A tail that is not the end of the command cannot be rebuilt, and the raw echo depends on the
    // bot's name, so it is never written down as an outcome.
    if (!input.endsWith(tail) || !input.endsWith(unread)) {
        throw new Error(`Cannot rebuild the server's echo of '${command}': it showed '${echo}', underlined '${unread}'.`);
    }
    const stopped = input.length - unread.length;
    return input.slice(0, stopped) + MARKER + input.slice(stopped);
}

/**
 * Listens to {@code bot} until it has heard something and then gone quiet, or until
 * {@code deadlineMs} has passed with nothing heard. Listening has started when this returns, so
 * what the command says next is not missed.
 */
function listen(bot: Bot, deadlineMs: number): Promise<Heard> {
    return new Promise(resolve => {
        const heard: Heard = { titles: [], lines: [], underlined: [] };
        let quiet: NodeJS.Timeout | undefined;
        const finish = () => {
            clearTimeout(deadline);
            clearTimeout(quiet);
            bot._client.removeListener('show_dialog', onDialog);
            bot.removeListener('message', onMessage);
            resolve(heard);
        };
        const deadline = setTimeout(finish, deadlineMs);
        const afterSomething = () => {
            clearTimeout(quiet);
            quiet = setTimeout(finish, QUIET_MS);
        };
        const onDialog = (packet: unknown) => {
            heard.titles.push(readDialog(packet).title);
            afterSomething();
        };
        const onMessage = (message: { toString(): string }) => {
            heard.lines.push(message.toString());
            heard.underlined.push(underlinedText(message, false));
            afterSomething();
        };
        bot._client.on('show_dialog', onDialog);
        bot.on('message', onMessage);
    });
}

async function runOnce(player: PlayerWrapper, command: string, deadlineMs: number): Promise<string> {
    const name = player.username;
    await keepChatGap(player.bot);
    const listening = listen(player.bot, deadlineMs);
    player.chat(command);
    const { titles, lines, underlined } = await listening;
    // A count, in a title or a chat line, is whatever the tests before this one left behind.
    const anonymous = (text: string) => text.split(name).join('<player>').replace(/\(\d+\)/g, '(n)');
    // The last screen: a load shows "Loading" first and then what it loaded.
    if (titles.length > 0) return 'screen: ' + anonymous(titles[titles.length - 1]);
    // The first message, whole: a command the server could not parse is answered with two lines,
    // the error and where it stopped reading.
    if (lines.length > 0) {
        const whole = lines[0].split('\n')
            .map(line => line.endsWith(MARKER) ? echoLine(command, line, underlined[0]) : line)
            .join('\n');
        return 'chat: ' + anonymous(whole);
    }
    return 'nothing';
}

/**
 * What running {@code command} does, as a player would describe it: the screen it opens, or the
 * first message it says in chat, or nothing. The bot's own name is written {@code <player>}.
 *
 * A command that said nothing is run once more with longer to answer, since a slow tick reads as
 * silence. None of these commands changes anything on the server, so running one twice is safe.
 */
export async function outcomeOf(player: PlayerWrapper, command: string): Promise<string> {
    const first = await runOnce(player, command, ANSWER_MS);
    return first === 'nothing' ? runOnce(player, command, RETRY_MS) : first;
}
