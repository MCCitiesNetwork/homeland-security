import type { PlayerWrapper } from '@plugwright/runner';
import { Dialog, loaded, openWith, pressAndFollow, pressButtonAndFollow } from './dialogs.js';
import { NEXT_PAGE, PAGING_LABELS } from './style.js';

export { loaded } from './dialogs.js';

type Player = PlayerWrapper;

/** Runs a command and returns the screen it ends on, past any loading screen. */
export async function open(player: Player, command: string): Promise<Dialog> {
    return loaded(player.bot, await openWith(player, command));
}

/** Presses the button whose label matches and returns the screen that follows. */
export async function follow(player: Player, dialog: Dialog, label: RegExp | string, typed: Record<string, string | boolean | number> = {}): Promise<Dialog> {
    const all = [...dialog.buttons, ...(dialog.exit ? [dialog.exit] : [])];
    const button = all.find(b => typeof label === 'string' ? b.label === label : label.test(b.label));
    if (!button) throw new Error(`"${dialog.title}" has no button like ${label}. It has: ${all.map(b => b.label).join(' ; ')}`);
    return loaded(player.bot, await pressAndFollow(player.bot, dialog, button.label, typed));
}

/**
 * The review screen of the void that took wanted points off a player, from the Voided list as it
 * opens (the voids still to review), or null when no row is about them. A row does not name its
 * player, its tooltip does, and rows of voids made in one minute read alike, so the row is told
 * by its tooltip and pressed itself, not by its label.
 */
export async function voidAbout(player: Player, name: string): Promise<Dialog | null> {
    let list = await open(player, '/hs voided');
    for (let page = 0; page < 20; page++) {
        const row = list.buttons.find(button => isVoidRow(button.label) && button.tooltip.includes(`Players: ${name}`));
        if (row) return loaded(player.bot, await pressButtonAndFollow(player.bot, list, row));
        if (!list.buttons.some(button => button.label === NEXT_PAGE)) return null;
        list = await follow(player, list, NEXT_PAGE);
    }
    return null;
}

/** A row of the Voided list, not one of the buttons around the rows. */
const isVoidRow = (label: string): boolean => !PAGING_LABELS.has(label);

/**
 * The page of a list that has a row beginning with some text, or its last page when none has.
 * Once every spec has run a list is several pages of other tests' rows, in no order a test can
 * count on, so a row is found by what it says and never by being on the first page.
 */
export async function pageWith(player: Player, list: Dialog, start: string): Promise<Dialog> {
    let page = list;
    for (let turns = 0; turns < 60; turns++) {
        if (page.buttons.some(button => button.label.startsWith(start))) return page;
        if (!page.buttons.some(button => button.label.startsWith('Next'))) return page;
        page = await follow(player, page, /^Next/);
    }
    return page;
}

/** The labels of a screen's buttons. */
export const labels = (dialog: Dialog) => dialog.buttons.map(button => button.label);

/**
 * The cases a player's file lists, as staff see them: one line per case, naming the case and the
 * part the player had in it, such as "Steve Murder Suspect".
 */
export async function casesInFile(staff: Player, name: string): Promise<string[]> {
    const file = await open(staff, `/hs player ${name}`);
    const cases = await follow(staff, file, /^Cases \(\d+\)$/);
    return labels(cases).filter(label => / (Suspect|Victim|Detective)$/.test(label));
}
