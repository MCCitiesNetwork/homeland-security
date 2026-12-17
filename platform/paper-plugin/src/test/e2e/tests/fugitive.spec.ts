import type { Bot } from 'mineflayer';
import { test, expect, describe } from '@plugwright/runner';
import { press } from '../lib/dialogs.js';
import { follow, labels, open } from '../lib/files.js';
import { at, carrying, inJail, jail, walk, walkPast } from '../lib/jail.js';
import { chatLine, db, dbUntil, dbValue, leaksInDialog, leaksSeen, until, uuidOf, wait, watch } from '../lib/world.js';
import type { Seen } from '../lib/world.js';

/**
 * A prisoner who walks out and stays out. They have sixty seconds to come back; after that they
 * are a fugitive, wanted for it, and their sentence waits for them with their time at large added.
 * A test is stopped at thirty seconds, so the minute is spread over the first tests of the block.
 */

const inSolitary = (bot: Bot): boolean => { const p = at(bot); return p.x >= 60 && p.x <= 71 && p.z >= 20 && p.z <= 31; };

/** Every count the action bar has shown, in seconds left of the sixty. */
const countdown = (seen: Seen): number[] => seen.actionBars
    .map(line => Number(/Return to your cell\. You are marked a fugitive in (\d+) of 60 seconds\./.exec(line)?.[1]))
    .filter(count => !Number.isNaN(count));

describe.serial('three prisoners who walk out and stay out', () => {
  const names = { turnsIn: '', caught: '', dies: '' };
  const ids = { turnsIn: '', caught: '', dies: '' };
  const reason = (who: keyof typeof names) => `${who} ${names[who]}`;
  /** These three, as SQL: other specs' prisoners are no business of these tests. */
  const ours = () => `('${ids.turnsIn}', '${ids.caught}', '${ids.dies}')`;
  const fugitivesSql = () => `SELECT COUNT(*) FROM FugitiveStatus WHERE isFugitive = 1 AND playerUniqueIdentifier IN ${ours()}`;
  const fugitives = () => dbValue(fugitivesSql());
  const eventsOf = (who: keyof typeof names) => db(`SELECT eventType, reason FROM JailHistory j WHERE j.criminalUniqueIdentifier = (SELECT criminalUniqueIdentifier FROM JailHistory WHERE reason = '${reason(who)}') ORDER BY eventAtEpochMs`);

  test('all three are jailed and all three walk out of the jail', async ({ player, server, createPlayer }) => {
    const bots = { turnsIn: await createPlayer({ as: 'turnsIn' }), caught: await createPlayer({ as: 'caught' }), dies: await createPlayer({ as: 'dies' }) };
    for (const who of ['turnsIn', 'caught', 'dies'] as const) { names[who] = bots[who].username; ids[who] = uuidOf(bots[who].bot); }
    await player.makeOp();
    await wait(400);
    await server.execute(`give ${bots.caught.username} minecraft:gold_ingot 4`);
    await until('the gold', () => carrying(bots.caught.bot).length === 1);
    for (const who of ['turnsIn', 'caught', 'dies'] as const) {
      await server.execute(`tp ${bots[who].username} 0 100 0`);
      await jail(player, bots[who], '10m', reason(who));
    }
    // All three are watched before they walk: an action bar sent before the watch is not seen.
    const seen = { turnsIn: watch(bots.turnsIn.bot), caught: watch(bots.caught.bot), dies: watch(bots.dies.bot) };

    // Out of the jail and no further: the floor ends four blocks beyond its wall.
    await Promise.all([walk(bots.turnsIn.bot, 20, -6, 1600), walk(bots.caught.bot, 20, 0, 1600), walk(bots.dies.bot, 20, 6, 1600)]);
    // Where the server has them, not where the bot believes it is.
    for (const who of ['turnsIn', 'caught', 'dies'] as const) await walkPast(server, bots[who].bot, bots[who].username, 31.2, true);

    for (const who of ['turnsIn', 'caught', 'dies'] as const) {
      expect(inJail(bots[who].bot)).toBe(false);
      expect(at(bots[who].bot).y).toBeGreaterThan(99.5);
    }
    // Each of the three, so an escape the plugin did not see fails here, where it happened.
    for (const who of ['turnsIn', 'caught', 'dies'] as const) {
      await until(`the countdown of ${who}`, () => seen[who].actionBars.some(line => /Return to your cell\. You are marked a fugitive in \d+ of 60 seconds\./.test(line)), seen[who]);
    }
  });

  // Each wait below follows the server's own count on the action bar, not the wall clock. A test is
  // stopped at thirty seconds, so the sixty are split about evenly: 24 here, 24 more, the rest after.
  test('the countdown runs down while they stay out', async ({ createPlayer }) => {
    const caught = await createPlayer({ as: 'caught' });
    const c = watch(caught.bot);
    await until('the count at 36s or less', () => countdown(c).some(count => count <= 36), c, 27_000);
    const counts = countdown(c);
    expect(counts.length).toBeGreaterThan(10);
    expect(Math.min(...counts)).toBeLessThan(Math.max(...counts));
    expect(fugitives()).toBe('0');
  });

  test('and still runs', async ({ createPlayer }) => {
    const caught = await createPlayer({ as: 'caught' });
    const c = watch(caught.bot);
    await until('the count at 12s or less', () => countdown(c).some(count => count <= 12), c, 27_000);
    expect(Math.min(...countdown(c))).toBeGreaterThan(0);
    expect(fugitives()).toBe('0');
  });

  test('after a minute all three are fugitives, each wanted one more point for it, and the officers are told', async ({ player, createPlayer }) => {
    const caught = await createPlayer({ as: 'caught' });
    const c = watch(caught.bot), officer = watch(player.bot);

    await chatLine(c, /You've been marked as a fugitive\./, 25_000);
    await dbUntil('three fugitives', fugitivesSql(), rows => rows[0][0] === '3', 10_000);
    const charges = await dbUntil('the escape charges',
        `SELECT newWantedLevel - previousWantedLevel FROM WantedLevelHistory WHERE reason = 'Escaped custody while serving a sentence' AND criminalUniqueIdentifier IN ${ours()}`,
        rows => rows.length === 3);
    expect(charges).toEqual([['1'], ['1'], ['1']]);
    const told = (name: string) => officer.chat.some(line => line.includes(name) && /is now wanted at level 1 for Escaped custody while serving a sentence/.test(line));
    await until('the officers told of all three', () => told(names.turnsIn) && told(names.caught) && told(names.dies), officer);
    expect(leaksSeen(officer)).toEqual([]);
  });

  test('a fugitive\'s sentence does not run down while they are at large, and their file says they escaped', async ({ player }) => {
    const remaining = () => Number(dbValue(`SELECT remainingMs FROM JailHistory WHERE reason = '${reason('caught')}'`));
    await dbUntil('the sentence stopped', `SELECT serving FROM JailHistory WHERE reason = '${reason('caught')}'`, rows => rows[0][0] === '0', 8000);
    const before = remaining();
    await wait(5000);
    expect(remaining()).toBe(before);

    const file = await open(player, `/hs player ${names.caught}`);
    expect(file.body.join(' ')).toMatch(/Jail: escaped, \d+m \d+s left on the sentence/);
    expect(leaksInDialog(file)).toEqual([]);
  });

  test('a fugitive who walks into a processing room may turn themselves in, and goes to solitary', async ({ server, createPlayer }) => {
    const turnsIn = await createPlayer({ as: 'turnsIn' });
    const t = watch(turnsIn.bot);
    await server.execute(`tp ${turnsIn.username} 45 100 45`);
    await wait(800);

    const surrender = await open(turnsIn, '/hs surrender');
    expect(surrender.title).toBe('SURRENDER » Turn yourself in');
    expect(surrender.body).toContain('You are wanted at level 1.');
    expect(surrender.body).toContain('Outstanding: Escaped custody while serving a sentence');
    expect(surrender.body.join(' ')).toMatch(/You will serve \d+m \d+s\./);
    expect(leaksInDialog(surrender)).toEqual([]);
    await press(turnsIn.bot, surrender.buttons.find(button => button.label === 'Turn yourself in')!);

    await chatLine(t, /You turned yourself in\. Your record is settled\./);
    await chatLine(t, /Welcome to solitary confinement\./);
    await until('in solitary', () => inSolitary(turnsIn.bot), t, 8000);
    await dbUntil('two fugitives left', fugitivesSql(), rows => rows[0][0] === '2');
    expect(eventsOf('turnsIn').map(row => row[0])).toContain('RECAPTURE');
  });

  test('staff recapture a fugitive without typing a time, and their time at large is added', async ({ player, createPlayer }) => {
    const caught = await createPlayer({ as: 'caught' });
    const c = watch(caught.bot), officer = watch(player.bot);

    const form = await follow(player, await open(player, `/hs admin jail ${names.caught}`), 'e2ejail');
    // The sentence is the one they ran from: there is nothing to type but a reason.
    expect(form.inputs).toEqual(['jailing_reason']);
    expect(form.body.join(' ')).toMatch(/Fugitive: back to the sentence they escaped\.\s*\d+m \d+s left \+ \d+s at large = \d+m \d+s to serve/);
    expect(leaksInDialog(form)).toEqual([]);
    await press(player.bot, form.buttons.find(button => button.label === 'Send to jail')!, { jailing_reason: `Recaught ${names.caught}` });

    await until('in solitary', () => inSolitary(caught.bot), c, 8000);
    expect(await chatLine(officer, /goes back to the sentence they escaped, plus .* for their time at large/)).toContain(names.caught);
    await dbUntil('one fugitive left', fugitivesSql(), rows => rows[0][0] === '1');
    expect(eventsOf('caught').map(row => row[0])).toContain('RECAPTURE');
    // What they carried when they were first jailed is not handed back to somebody who ran.
    expect(carrying(caught.bot)).toEqual([]);
  });

  test('a fugitive who dies at large comes back in custody', async ({ server, createPlayer }) => {
    const dies = await createPlayer({ as: 'dies' });
    const d = watch(dies.bot);

    await server.execute(`kill ${names.dies}`);

    await until('back in a cell', () => inJail(dies.bot) || inSolitary(dies.bot), d, 8000);
    await dbUntil('no fugitives left', fugitivesSql(), rows => rows[0][0] === '0');
    expect(eventsOf('dies').map(row => row[1])).toContain('Recaptured after dying at large');
    expect(leaksSeen(d)).toEqual([]);
  });

  test('every recapture is in the jail history', async ({ player }) => {
    for (const name of [names.turnsIn, names.caught, names.dies]) {
      const history = await follow(player, await open(player, `/hs player ${name}`), 'Jail History');
      const events = labels(history).map(label => label.split(' ')[0]);
      expect(events).toContain('RECAPTURE');
      expect(events).toContain('JAIL');
      expect(leaksInDialog(history)).toEqual([]);
    }
  });
});
