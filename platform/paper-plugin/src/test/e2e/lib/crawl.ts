import type { PlayerWrapper } from '@plugwright/runner';
import { Dialog, DialogButton, forgetDialogs, loaded, nextDialog, press, openWith, untouched } from './dialogs.js';
import { PAGING_LABELS, styleValue } from './style.js';
import { leaksInDialog, wait } from './world.js';

export type Role = 'open' | 'row' | 'paging' | 'action' | 'setting' | 'irreversible' | 'locked';

const ACTION = styleValue('action-button-colour').toLowerCase();
const SETTING = styleValue('setting-button-colour').toLowerCase();
const IRREVERSIBLE = styleValue('irreversible-button-colour').toLowerCase();
/** A button that opens a screen may add how many wait on the player, in this colour, and is still white. */
const WAITING = styleValue('waiting-colour').toLowerCase();

/** What kind of button this is, read off how it is drawn: the style gives each role a colour. */
export function roleOf(button: DialogButton): Role {
    const colours = button.colours.map(colour => colour.toLowerCase());
    if (button.obfuscated) return 'locked';
    if (PAGING_LABELS.has(button.label)) return 'paging';
    if (colours.includes(IRREVERSIBLE)) return 'irreversible';
    if (colours.includes(ACTION)) return 'action';
    if (colours.includes(SETTING)) return 'setting';
    if (colours.every(colour => colour === 'white' || colour === '#ffffff' || colour === WAITING)) return 'open';
    return 'row';
}

const BACK_PREFIX = styleValue('back-label-prefix');
const CLOSE = styleValue('close-label');
const CANCEL = styleValue('cancel-label');

/**
 * What the crawl presses on a screen it has not seen: every button that opens a screen, and the
 * first row of a list, since rows of one list are the same screen for different things.
 */
function toPress(dialog: Dialog): string[] {
    const firstRow = dialog.buttons.find(button => roleOf(button) === 'row');
    return dialog.buttons.filter(button => roleOf(button) === 'open' || button === firstRow).map(button => button.label);
}

/** One screen as the crawl found it. */
export interface Screen {
    title: string;
    /** How it was reached: the command, then each label pressed. */
    path: string[];
    buttons: { label: string; role: Role }[];
    exit: string | null;
    inputs: string[];
}

interface Frame { dialog: Dialog; pending: string[]; path: string[] }

/**
 * Walks every screen a player can reach from one command, pressing only what opens a screen: a
 * white button, or the first row of a list. It never presses an action, a setting or anything that
 * cannot be undone. It returns the way a player does, with Back, and checks each Back lands on the
 * screen it names.
 *
 * A test may run for thirty seconds, so the walk is taken in steps: {@link advance} goes on for as
 * long as it is given and the next test carries on where it stopped.
 */
export class Crawl {
    readonly screens = new Map<string, Screen>();
    readonly problems: string[] = [];
    /** What each screen's children call it on their Back button. They should all agree. */
    private readonly backNames = new Map<string, Set<string>>();
    private readonly stack: Frame[] = [];
    private started = false;

    constructor(
        private readonly player: PlayerWrapper,
        private readonly command: string,
        /** Rewrites what changes from run to run, such as a bot's name. */
        private readonly anonymise: (text: string) => string = text => text,
        private readonly maxDepth = 7,
    ) {}

    get finished(): boolean { return this.started && this.stack.length === 0; }

    /** Goes on with the walk until it is done or the time is up. */
    async advance(budgetMs: number): Promise<void> {
        const deadline = Date.now() + budgetMs;
        if (!this.started) {
            this.started = true;
            let root: Dialog;
            try {
                root = await loaded(this.player.bot, await openWith(this.player, this.command));
            } catch {
                this.problems.push(`${this.anonymise(this.command)} opened no screen`);
                return;
            }
            this.enter(root, [this.command]);
        }
        while (this.stack.length > 0 && Date.now() < deadline) {
            await this.step();
        }
    }

    private key(dialog: Dialog): string {
        return this.anonymise(dialog.title + ' | ' + dialog.buttons.map(b => b.label).join(' ; '));
    }

    /** Records a screen and queues what to press on it. Returns false when it was seen before. */
    private enter(dialog: Dialog, path: string[]): boolean {
        this.check(dialog, path);
        const key = this.key(dialog);
        const known = this.screens.has(key);
        if (!known) {
            this.screens.set(key, {
                title: this.anonymise(dialog.title),
                path: path.map(this.anonymise),
                buttons: dialog.buttons.map(b => ({ label: this.anonymise(b.label), role: roleOf(b) })),
                exit: dialog.exit ? this.anonymise(dialog.exit.label) : null,
                inputs: dialog.inputs,
            });
        }
        const pending = known ? [] : toPress(dialog);
        if (pending.length > 0 && path.length > this.maxDepth) {
            // Left unwalked, a screen deeper than this is untested; it is said, so the depth is raised.
            this.problems.push(`${this.anonymise(dialog.title)} (via ${path.map(this.anonymise).join(' > ')}): deeper than ${this.maxDepth}, so its buttons were not walked`);
            pending.length = 0;
        }
        this.stack.push({ dialog, pending, path });
        return !known;
    }

    private check(dialog: Dialog, path: string[], shownAgain = false): void {
        const at = `${this.anonymise(dialog.title)} (via ${path.map(this.anonymise).join(' > ')})`;
        this.problems.push(...leaksInDialog(dialog).map(this.anonymise));
        if (!/^.+ » .+$/.test(dialog.title)) this.problems.push(`${at}: the title is not "AREA » Subject"`);
        if (!dialog.exit) { this.problems.push(`${at}: there is no way out`); return; }
        const parent = this.stack[this.stack.length - (shownAgain ? 2 : 1)];
        const exit = dialog.exit.label;
        if (!parent) {
            // A confirmation or a form opened straight from a command is left with Cancel.
            if (exit !== CLOSE && exit !== CANCEL) this.problems.push(`${at}: a root screen's exit reads "${exit}", not Close or Cancel`);
        } else if (exit.startsWith(BACK_PREFIX)) {
            // A screen says what it is called on Back; every screen opened from it should read the same.
            const parentKey = this.anonymise(parent.dialog.title);
            const names = this.backNames.get(parentKey) ?? new Set<string>();
            names.add(this.anonymise(exit));
            this.backNames.set(parentKey, names);
            if (names.size > 1) this.problems.push(`screens opened from ${parentKey} do not agree what Back is called: ${[...names].join(' / ')}`);
        }
        // Any other exit is the screen's own, as Surrender's "Not yet" is: recorded in the snapshot, not refused.
        // Rows are left out: two cases about one victim and one detective read alike, and that is the list's to answer for.
        const labels = dialog.buttons.filter(b => roleOf(b) !== 'row').map(b => b.label);
        const twice = labels.filter((label, i) => labels.indexOf(label) !== i);
        if (twice.length > 0) this.problems.push(`${at}: two buttons read "${this.anonymise(twice[0])}"`);
        for (const button of dialog.buttons) {
            if (button.label.trim() === '') this.problems.push(`${at}: a button has no label`);
            if (!button.action) this.problems.push(`${at}: "${this.anonymise(button.label)}" does nothing when pressed`);
        }
    }

    private async pressFor(dialog: Dialog, button: DialogButton): Promise<Dialog | null> {
        forgetDialogs(this.player.bot);
        const following = nextDialog(this.player.bot, 3000).catch(() => null);
        await press(this.player.bot, button, untouched(dialog));
        const next = await following;
        return next ? loaded(this.player.bot, next) : null;
    }

    private async step(): Promise<void> {
        const top = this.stack[this.stack.length - 1];
        const label = top.pending.shift();
        if (label === undefined) {
            this.stack.pop();
            const parent = this.stack[this.stack.length - 1];
            if (parent) await this.goBack(top, parent);
            return;
        }
        const button = top.dialog.buttons.find(b => b.label === label)!;
        const child = await this.pressFor(top.dialog, button);
        const where = `${this.anonymise(top.dialog.title)} > ${this.anonymise(label)}`;
        if (!child) {
            this.problems.push(`${where}: a button that opens a screen opened nothing`);
            await this.reopen();
            return;
        }
        if (child.title === top.dialog.title) {
            // The screen showed itself again: another page, or a form refusing what was not typed.
            // That is not a screen under it, and Back from it goes where Back went before.
            this.check(child, top.path, true);
            top.dialog = child;
            return;
        }
        this.enter(child, [...top.path, label]);
    }

    /** Leaves {@code child} the way a player would and checks where that lands. */
    private async goBack(child: Frame, parent: Frame): Promise<void> {
        const exit = child.dialog.exit;
        if (exit?.action && exit.label.startsWith(BACK_PREFIX)) {
            const landed = await this.pressFor(child.dialog, exit);
            if (landed && this.key(landed) === this.key(parent.dialog)) { parent.dialog = landed; return; }
            if (landed && landed.title === parent.dialog.title) { parent.dialog = landed; return; }
            this.problems.push(`${this.anonymise(child.dialog.title)}: Back landed on ${landed ? '"' + this.anonymise(landed.title) + '"' : 'nothing'}, not "${this.anonymise(parent.dialog.title)}"`);
        }
        await this.reopen();
    }

    /** Gets back to the top of the stack from the command, pressing the same labels again. */
    private async reopen(): Promise<void> {
        await wait(200);
        const frames = this.stack;
        if (frames.length === 0) return;
        let dialog = await loaded(this.player.bot, await openWith(this.player, this.command));
        frames[0].dialog = dialog;
        for (let i = 1; i < frames.length; i++) {
            const label = frames[i].path[frames[i].path.length - 1];
            const button = dialog.buttons.find(b => b.label === label);
            const next = button ? await this.pressFor(dialog, button) : null;
            if (!next) {
                this.problems.push(`could not get back to ${this.anonymise(frames[i].dialog.title)}: "${this.anonymise(label)}" is gone from ${this.anonymise(dialog.title)}`);
                frames.length = i;
                return;
            }
            dialog = next;
            frames[i].dialog = dialog;
        }
    }
}
