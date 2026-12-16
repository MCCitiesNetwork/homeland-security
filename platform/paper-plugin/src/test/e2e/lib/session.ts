import type { PlayerWrapper } from '@plugwright/runner';
import { Seen, until, wait, watch } from './world.js';

type Console = { execute(command: string): Promise<string> };

/** Whether the server lists a player as online. */
async function isOnline(server: Console, name: string): Promise<boolean> {
    const online = String(await server.execute('list')).split(':')[1] ?? '';
    return online.split(',').map(entry => entry.trim()).includes(name);
}

/**
 * A player logs out and, after a while, back in under the same name, as a person does. The old
 * bot is gone and the player has a new one, so what the caller watched before is over: this
 * returns a watch of the new session, started before the first thing the server sends.
 */
export async function relog(server: Console, player: PlayerWrapper, awayMs = 1500): Promise<Seen> {
    const name = player.username;
    player.bot.quit();
    for (let tries = 0; tries < 100 && await isOnline(server, name); tries++) await wait(100);
    if (await isOnline(server, name)) throw new Error(`${name} never left the server`);
    await wait(awayMs);
    return rejoin(player);
}

/** Joins a player who is offline again, watching from the moment the new bot exists. */
async function rejoin(player: PlayerWrapper): Promise<Seen> {
    let seen: Seen | undefined;
    const session = player.session;
    const make = session.createBot.bind(session);
    // The join's own lines (a prisoner's "resumed") arrive before rejoin() returns, so the watch
    // has to be on the bot before then.
    session.createBot = options => {
        const bot = make(options);
        seen = watch(bot);
        return bot;
    };
    try {
        await player.rejoin();
    } finally {
        session.createBot = make;
    }
    return await until('the new session to be watched', () => seen, undefined, 1000);
}
