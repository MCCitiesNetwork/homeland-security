import type { PlayerWrapper } from '@plugwright/runner';
import { Dialog, DialogButton, forgetDialogs, press, readDialog } from './dialogs.js';
import type { InputValue } from './dialogs.js';
import { until, wait } from './world.js';

/** What the server did about one click: whether it took the dialog off the screen, and what it showed instead. */
export interface Clicked {
    cleared: boolean;
    shown: Dialog[];
}

/**
 * Presses a button and reports what came of it: the server's own "close the dialog" packet, and
 * every dialog it sent. A press that does nothing and a press that is dropped look the same to a
 * bot unless the close is read, so a lost permission is proved by the close and not by silence.
 */
export async function clickAndWatch(player: PlayerWrapper, pressed: DialogButton, typed: Record<string, InputValue> = {}): Promise<Clicked> {
    const client = player.bot._client;
    const result: Clicked = { cleared: false, shown: [] };
    const onClear = () => { result.cleared = true; };
    const onShow = (packet: unknown) => { result.shown.push(readDialog(packet)); };
    client.on('clear_dialog', onClear);
    client.on('show_dialog', onShow);
    forgetDialogs(player.bot);
    try {
        await press(player.bot, pressed, typed);
        await until(`the server to answer "${pressed.label}"`, () => result.cleared || result.shown.length > 0, undefined, 4000);
        // A close can follow a loading screen, and a dialog can follow a close: let the answer finish.
        await wait(400);
    } finally {
        client.removeListener('clear_dialog', onClear);
        client.removeListener('show_dialog', onShow);
    }
    return result;
}

/** The button with this label, on the dialog's buttons or in its exit slot. */
export function buttonLabelled(dialog: Dialog, label: RegExp | string): DialogButton {
    const all = [...dialog.buttons, ...(dialog.exit ? [dialog.exit] : [])];
    const found = all.find(b => typeof label === 'string' ? b.label === label : label.test(b.label));
    if (!found) throw new Error(`"${dialog.title}" has no button like ${label}. It has: ${all.map(b => b.label).join(' ; ')}`);
    return found;
}
