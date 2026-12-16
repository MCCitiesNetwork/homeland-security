import type { Bot } from 'mineflayer';
import type { PlayerWrapper } from '@plugwright/runner';
import nbt from 'prismarine-nbt';
import type { Compound } from 'prismarine-nbt';
import { LOADING_TITLE } from './style.js';

/** A dialog as a bot received it: what a player would read, and what each button sends. */
export interface Dialog {
    title: string;
    body: string[];
    buttons: DialogButton[];
    exit: DialogButton | null;
    /** The key of each input, in order. */
    inputs: string[];
    /** Each input in full: what kind it is, what it starts as, and what a choice offers. */
    fields: DialogField[];
}

/** What an input holds: a text box and a choice a string, a tick box true or false, a slider a number. */
export type InputValue = string | boolean | number;

export interface DialogField {
    key: string;
    /** `minecraft:text`, `minecraft:boolean`, `minecraft:single_option` or `minecraft:number_range`. */
    type: string;
    label: string;
    /** What it holds before anybody touches it: text, true or false, a number, or the chosen option's id. */
    initial: InputValue | null;
    /** For a choice: the id of each option, in order. */
    options: string[];
}

/** What a button sends when it is pressed, as the server wrote it. */
export interface ClickAction {
    /** The action's identifier, such as {@code minecraft:custom}. */
    id: string;
    /** The action's payload: the tags it carries, which typed inputs are added to. */
    additions: Compound['value'];
}

export interface DialogButton {
    label: string;
    tooltip: string;
    /** The colours the label is written in, in order, as the server named them. */
    colours: string[];
    /** Whether any part of the label is bold. */
    bold: boolean;
    /** Whether any part of the label is obfuscated: how a locked feature is drawn. */
    obfuscated: boolean;
    /** The click action as the server sent it, or null for a button that only closes. */
    action: ClickAction | null;
}

/**
 * The shapes below are what the protocol library hands over for a show_dialog packet: NBT that has
 * already been parsed into tags, nested by the server's own layout, and with no type of its own for
 * a dialog. Each is read as {@code unknown} and checked where it is used, never trusted as a type.
 */
type Loose = Record<string, unknown>;

function isLoose(value: unknown): value is Loose {
    return typeof value === 'object' && value !== null && !Array.isArray(value);
}

/** The value found by following {@code keys} down through nested objects, or undefined where the path ends. */
function dig(node: unknown, ...keys: string[]): unknown {
    return keys.reduce<unknown>((at, key) => (isLoose(at) ? at[key] : undefined), node);
}

function listOf(value: unknown): unknown[] {
    return Array.isArray(value) ? value : [];
}

/** The plain text of a text component as NBT: its own text and that of everything appended. */
function plain(node: unknown): string {
    if (node === null || node === undefined) return '';
    if (typeof node === 'string') return node;
    if (Array.isArray(node)) return node.map(plain).join('');
    if (!isLoose(node)) return '';
    if (node.type === 'string') return plain(node.value);
    if (node.type === 'list') return plain(dig(node, 'value', 'value'));
    if (node.type === 'compound') return plain(node.value);
    // A list of components holds compounds only, so a bare string among them is wrapped in a
    // compound under an empty key. Leaving that out drops every plain word between coloured ones.
    return plain(node['']) + plain(node.text) + plain(node.extra);
}

/** Every value of one style key in a text component and everything appended to it. */
function styles(node: unknown, key: string): unknown[] {
    if (Array.isArray(node)) return node.flatMap(child => styles(child, key));
    if (!isLoose(node)) return [];
    if (node.type === 'list') return styles(dig(node, 'value', 'value'), key);
    if (node.type === 'compound') return styles(node.value, key);
    const own = node[key] === undefined ? [] : [dig(node, key, 'value') ?? node[key]];
    return [...own, ...styles(node.extra, key), ...styles(node[''], key)];
}

/** Whether any part of a label sets this style on. */
function anyOn(label: unknown, key: string): boolean {
    return styles(label, key).some(value => value === 1 || value === true);
}

function actionOf(node: unknown): ClickAction | null {
    const id = dig(node, 'id', 'value');
    if (typeof id !== 'string') return null;
    const additions = dig(node, 'additions', 'value');
    return { id, additions: isLoose(additions) ? (additions as Compound['value']) : {} };
}

function button(node: unknown): DialogButton {
    const value = dig(node, 'value') ?? node;
    const label = dig(value, 'label');
    return {
        label: plain(label),
        tooltip: plain(dig(value, 'tooltip')),
        colours: styles(label, 'color').map(String),
        bold: anyOn(label, 'bold'),
        obfuscated: anyOn(label, 'obfuscated'),
        action: actionOf(dig(value, 'action', 'value')),
    };
}

/** What an input holds before anybody touches it. A choice holds the option marked as chosen, or its first. */
function initialOf(input: unknown, type: string, options: unknown[]): InputValue | null {
    if (type.endsWith('boolean')) return dig(input, 'initial', 'value') === 1;
    if (type.endsWith('single_option')) {
        const chosen = options.find(option => dig(option, 'initial', 'value') === 1) ?? options[0];
        return chosen === undefined ? null : plain(dig(chosen, 'id'));
    }
    const initial = dig(input, 'initial');
    if (initial === undefined) return null;
    const value = dig(initial, 'value');
    return typeof value === 'number' ? value : plain(initial);
}

function field(input: unknown): DialogField {
    const options = listOf(dig(input, 'options', 'value', 'value'));
    const type = plain(dig(input, 'type'));
    return {
        key: plain(dig(input, 'key')),
        type,
        label: plain(dig(input, 'label')),
        initial: initialOf(input, type, options),
        options: options.map(option => plain(dig(option, 'id'))),
    };
}

/** Reads a show_dialog packet. */
export function readDialog(packet: unknown): Dialog {
    const root = dig(packet, 'dialog', 'data', 'value') ?? dig(packet, 'dialog', 'value') ?? {};
    const body = dig(root, 'body');
    const bodyEntries = dig(body, 'value', 'value') ?? (body ? [dig(body, 'value')] : []);
    const actions = listOf(dig(root, 'actions', 'value', 'value')).map(button);
    // A screen with no buttons of its own is a notice: its one button is the way out.
    const notice = dig(root, 'action') ? button(dig(root, 'action')) : null;
    const exit = dig(root, 'exit_action');
    return {
        title: plain(dig(root, 'title')),
        body: listOf(bodyEntries).map(entry => plain(dig(entry, 'contents') ?? entry)),
        buttons: actions,
        exit: exit ? button(exit) : notice,
        inputs: listOf(dig(root, 'inputs', 'value', 'value')).map(input => plain(dig(input, 'key'))),
        fields: listOf(dig(root, 'inputs', 'value', 'value')).map(field),
    };
}

/** Hands one dialog to whoever waits for it, and says whether it was the one they waited for. */
type Waiter = (dialog: Dialog) => boolean;

/** The dialogs one bot has been shown that nobody has read yet, and who is waiting for the next. */
interface Inbox {
    queue: Dialog[];
    waiters: Waiter[];
}

/**
 * Every dialog a bot has been shown and nobody has read yet. Dialogs can arrive a few milliseconds
 * apart - a loading screen and then what it loaded - so they are kept from the moment the bot is
 * first asked about, not from the moment somebody starts waiting.
 */
const unread = new WeakMap<object, Inbox>();

function inbox(bot: Bot): Inbox {
    const known = unread.get(bot._client);
    if (known) return known;
    const created: Inbox = { queue: [], waiters: [] };
    bot._client.on('show_dialog', (packet: unknown) => {
        const dialog = readDialog(packet);
        const waiter = created.waiters[0];
        if (!waiter) created.queue.push(dialog);
        else if (waiter(dialog)) created.waiters.shift();
    });
    unread.set(bot._client, created);
    return created;
}

/** Forgets every dialog shown so far, so the next one read is the answer to what happens next. */
export function forgetDialogs(bot: Bot): void {
    inbox(bot).queue.length = 0;
}

/**
 * Waits for the next dialog the server shows this bot, or takes the first one it was shown that
 * nobody has read. A loading screen is not the answer to anything, so it is waited past: the screen
 * it loads follows it. If nothing follows before the deadline, the loading screen is the answer,
 * since a load that fails stays on it with the reason.
 */
export function nextDialog(bot: Bot, timeoutMs = 5000): Promise<Dialog> {
    const box = inbox(bot);
    const read = box.queue.splice(0, box.queue.findIndex(dialog => dialog.title !== LOADING_TITLE) + 1);
    const answer = read.find(dialog => dialog.title !== LOADING_TITLE);
    if (answer) return Promise.resolve(answer);
    // Every unread dialog was a loading screen, and splice took none of them: they are passed over.
    let loading: Dialog | undefined = box.queue.at(-1);
    box.queue.length = 0;
    return new Promise((resolve, reject) => {
        const waiter: Waiter = dialog => {
            if (dialog.title === LOADING_TITLE) {
                loading = dialog;
                return false;
            }
            clearTimeout(timer);
            resolve(dialog);
            return true;
        };
        const timer = setTimeout(() => {
            box.waiters.splice(box.waiters.indexOf(waiter), 1);
            if (loading) resolve(loading);
            else reject(new Error(`no dialog was shown within ${timeoutMs}ms`));
        }, timeoutMs);
        box.waiters.push(waiter);
    });
}

function varint(value: number): Buffer {
    const bytes: number[] = [];
    let rest = value >>> 0;
    do {
        let byte = rest & 0x7f;
        rest >>>= 7;
        if (rest !== 0) byte |= 0x80;
        bytes.push(byte);
    } while (rest !== 0);
    return Buffer.from(bytes);
}

/** An object or an array, either of which a path can step into. */
const isIndexable = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null;

/**
 * A value inside the protocol data a bot speaks by, found by its path, or undefined when the path
 * leads nowhere. Mineflayer types none of it.
 */
export function protocolAt(bot: Bot, ...path: (string | number)[]): unknown {
    const registry: unknown = bot.registry;
    return path.reduce<unknown>((at, step) => (isIndexable(at) ? at[String(step)] : undefined),
        isIndexable(registry) ? registry.protocol : undefined);
}

/**
 * The id of the packet a button press is sent as, for the version this bot speaks. Looked up by
 * name: it is 0x41 on 1.21.11 and 0x44 on 26.1, where three packets were added before it, and a
 * press sent under the wrong one is some other packet, which the server drops without a word.
 */
function clickPacketId(bot: Bot): number {
    // The bot's own data for the version it speaks, which is where Mineflayer gets its packets.
    const mappings = protocolAt(bot, 'play', 'toServer', 'types', 'packet', 1, 0, 'type', 1, 'mappings');
    const found = isIndexable(mappings) ? Object.entries(mappings).find(([, name]) => name === 'custom_click_action') : undefined;
    if (!found) throw new Error(`Minecraft ${bot.version} has no custom_click_action packet for a bot to press a button with`);
    return Number(found[0]);
}

/**
 * Sends a dialog click as the client does, whether or not the server offered it.
 *
 * The bytes are written here, and not through the client's own `write('custom_click_action', ...)`,
 * because the library has this packet's layout wrong, on 1.21.11 and on 26.1 alike. It describes
 * the payload as "a yes-or-no byte, then the NBT". The server reads "a length, then the NBT":
 * ServerboundCustomClickActionPacket decodes it with `optionalTagCodec` inside `lengthPrefixed`.
 * Sent the library's way, the server takes the yes byte for a length of one, reads one byte of
 * NBT, and drops the press without a word. Tried on a live server: no next screen. So: the
 * action's id, then its payload as nameless NBT behind a length.
 */
export function sendClick(bot: Bot, id: string, payload: Compound['value']): void {
    const named = nbt.writeUncompressed({ type: 'compound', name: '', value: payload }, 'big');
    // A named root is the tag id, a two-byte name length, then the body. On the wire it is nameless.
    const nameless = Buffer.concat([named.subarray(0, 1), named.subarray(3)]);
    const identifier = Buffer.from(id, 'utf8');
    bot._client.writeRaw(Buffer.concat([
        varint(clickPacketId(bot)), varint(identifier.length), identifier, varint(nameless.length), nameless,
    ]));
}

/** Longer than a server tick, with room for a slow one. */
const ONE_TICK_MS = 150;

/**
 * Presses a dialog button, as the client would, and resolves once the press is sent.
 *
 * It waits a tick first. The server makes a dialog's buttons clickable on the tick after it sends
 * the dialog; a bot answers within the same tick, which no person can, and a press that early is
 * dropped without a word.
 */
export async function press(bot: Bot, pressed: DialogButton, typed: Record<string, InputValue> = {}): Promise<void> {
    if (!pressed.action) {
        throw new Error(`"${pressed.label}" has no click action to send`);
    }
    await new Promise(resolve => setTimeout(resolve, ONE_TICK_MS));
    const payload: Compound['value'] = { ...pressed.action.additions };
    // A text box and a choice send a string, a tick box a byte, a slider a float: as the client does.
    for (const [key, value] of Object.entries(typed)) {
        payload[key] = typeof value === 'boolean' ? { type: 'byte', value: value ? 1 : 0 }
            : typeof value === 'number' ? { type: 'float', value }
            : { type: 'string', value };
    }
    sendClick(bot, pressed.action.id, payload);
}

/** What a client sends for a dialog nobody typed in: every input, holding what it started as. */
export function untouched(dialog: Dialog): Record<string, InputValue> {
    return Object.fromEntries(dialog.fields.map(f => [f.key, f.initial ?? '']));
}

/**
 * Starts waiting for a dialog, runs {@code act}, and returns what was waited for. The wait starts
 * first, since the dialog can arrive before {@code act} has finished. If {@code act} fails, the wait
 * is left to run out unobserved: its rejection is handled here so that it cannot end the process, and
 * the failure of {@code act} is what the caller sees.
 */
async function followed(bot: Bot, act: () => void | Promise<void>): Promise<Dialog> {
    forgetDialogs(bot);
    const following = nextDialog(bot);
    following.catch(() => undefined);
    await act();
    return following;
}

/** Presses the button with this label and returns the dialog that follows. */
export function pressAndFollow(bot: Bot, dialog: Dialog, label: string, typed: Record<string, InputValue> = {}): Promise<Dialog> {
    const pressed = [...dialog.buttons, ...(dialog.exit ? [dialog.exit] : [])].find(b => b.label === label);
    if (!pressed) {
        return Promise.reject(new Error(`"${dialog.title}" has no button "${label}". It has: ${dialog.buttons.map(b => b.label).join(', ')}`));
    }
    return pressButtonAndFollow(bot, dialog, pressed, typed);
}

/** Presses this very button, for rows that share a label, and returns the dialog that follows. */
export function pressButtonAndFollow(bot: Bot, dialog: Dialog, pressed: DialogButton, typed: Record<string, InputValue> = {}): Promise<Dialog> {
    return followed(bot, () => press(bot, pressed, { ...untouched(dialog), ...typed }));
}

/** A screen that has to load shows Loading first; this returns what it loaded. */
export async function loaded(bot: Bot, dialog: Dialog): Promise<Dialog> {
    let current = dialog;
    for (let i = 0; i < 3 && current.title === LOADING_TITLE; i++) current = await nextDialog(bot, 6000);
    return current;
}

/** Runs a command and returns the dialog it opens. */
export function openWith(player: PlayerWrapper, command: string): Promise<Dialog> {
    return followed(player.bot, () => player.chat(command));
}
