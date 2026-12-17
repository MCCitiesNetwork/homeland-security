import { test, expect, describe } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { Case, caseAbout, corpseSeenBy, goToScene, referenceOf, statusUntil } from '../lib/cases.js';
import { brushOut, startSearch } from '../lib/brushing.js';
import { give } from '../lib/combat.js';
import { roomyPoint, settled, standAt } from '../lib/combat-hazards.js';
import { follow, labels, loaded, open } from '../lib/files.js';
import { carrying, inJail } from '../lib/jail.js';
import { press } from '../lib/dialogs.js';
import { armWith, cuff } from '../lib/tools.js';
import { OFFICER, bars, compassUntil, expected, place } from '../lib/tracking.js';
import { chatLine, dbUntil, gather, grant, hit, leaksInDialog, leaksSeen, respawn, until, wait, watch } from '../lib/world.js';
import type { Seen } from '../lib/world.js';

/**
 * One whole story, played with the same four bots from the killing to the release: a killing, the
 * call to 911, a detective who claims, searches and solves it, an officer who tracks, cuffs and
 * escorts the killer, the jail, and the release. The other specs each prove one stretch of this
 * with bots of their own; this is the one that proves each hand-off from one stretch to the next,
 * and that every player is told what the next one needs to hear.
 */

type Player = PlayerWrapper;

/** Unanswered calls, as the emergency calls list says them. */
const unansweredCalls = async (detective: Player): Promise<number> =>
  Number(/Unanswered calls: (\d+)/.exec((await open(detective, '/hs calls')).body.join('\n'))?.[1] ?? 0);

/** The number the Case Board button on Home says is waiting, or 0 when it says none. */
const waitingOnHome = async (detective: Player): Promise<number> => {
  const home = await open(detective, '/hs');
  return Number(/^Case Board · (\d+) waiting$/.exec(labels(home).find(label => label.startsWith('Case Board')) ?? '')?.[1] ?? 0);
};

describe.serial('a killing, from the death to the release', () => {
  let killer: Player, victim: Player, officer: Player;
  let kSeen: Seen, vSeen: Seen, oSeen: Seen, dSeen: Seen;
  let murder: Case;
  let callsBefore = 0, waitingBefore = 0;

  test('the victim is told they were killed, respawns, and is told how to call for help', async ({ player, server, createPlayer }) => {
    killer = await createPlayer({ as: 'killer' });
    victim = await createPlayer({ as: 'victim' });
    officer = await createPlayer({ as: 'officer' });
    await player.makeOp();
    await wait(400);
    kSeen = watch(killer.bot); vSeen = watch(victim.bot); oSeen = watch(officer.bot); dSeen = watch(player.bot);
    callsBefore = await unansweredCalls(player);
    waitingBefore = await waitingOnHome(player);

    murder = { reference: '', id: '', victim: victim.username, killer: killer.username, spot: await gather(server, [killer.username, victim.username]) };
    await hit(server, killer.username, victim.username, 4);
    await hit(server, killer.username, victim.username, 100);

    expect(await chatLine(vSeen, /You were killed/)).toMatch(/in the next 2m 0s/);
    await respawn(victim.bot);
    const { id } = await caseAbout(victim.username);
    murder.id = id; murder.reference = referenceOf(id);
    // The killer is told nothing of a case, and the victim's death is not yet a call.
    expect(kSeen.chat.filter(line => new RegExp(murder.reference).test(line))).toEqual([]);
    // The kill counts toward the killer's limits, and they can read it.
    const record = await open(killer, '/hs me');
    expect(record.body).toContain('Kills in total: 1 of 15, one fewer every 1h 0m 0s');
    expect(record.body).toContain(`Kills of player ${victim.username}: 1 of 3, one fewer every 1h 0m 0s`);
    expect(leaksSeen(vSeen)).toEqual([]);
  });

  test('the victim calls 911, and the call is waiting on the detective\'s Home and on the emergency calls list', async ({ player }) => {
    victim.chat('/911');
    expect(await chatLine(vSeen, /You reported .+'s corpse\. Detectives have been notified/)).toMatch(/Your reference is #[0-9A-F]{4}-[0-9A-F]{4}\./);
    await statusUntil(murder.id, 'REPORTED');

    expect(await unansweredCalls(player)).toBe(callsBefore + 1);
    expect(await waitingOnHome(player)).toBe(waitingBefore + 1);
    const calls = await open(player, '/hs calls');
    expect(labels(calls).some(label => label.startsWith(victim.username))).toBe(true);
    expect(leaksInDialog(calls)).toEqual([]);
  });

  test('the detective claims the call from the list, which is theirs and no longer waiting', async ({ player, server }) => {
    // Far from the body, so the visit is still to do when the case is theirs.
    await server.execute(`tp ${player.username} 45 100 45`);
    await wait(800);
    const calls = await open(player, '/hs calls');
    const confirm = await follow(player, calls, new RegExp(`^${victim.username}`));
    expect(confirm.title).toBe(`CASE #${murder.reference} » Claim`);
    const file = await follow(player, confirm, 'Claim case');

    expect(file.body[0]).toBe('✔ You claimed this case.');
    expect(file.body).toContain('Status: Open');
    expect(await chatLine(dSeen, /You've taken case/)).toContain(murder.reference);
    await statusUntil(murder.id, 'OPEN');
    expect(await unansweredCalls(player)).toBe(callsBefore);
    expect(await waitingOnHome(player)).toBe(waitingBefore);
    expect(labels(await open(player, '/cases')).some(label => /^Your cases \(\d+\)$/.test(label))).toBe(true);
  });

  test('far from the scene the detective is pointed to it, and at the body is asked to search', async ({ player, server }) => {
    await until('the way to the scene', () => dSeen.actionBars.some(line => /^Visit the Scene \| \d+m away/.test(line)), dSeen, 8000);

    await goToScene(server, player.username, murder);
    await corpseSeenBy(player.bot, murder.spot);
    await until('the call to search', () => dSeen.actionBars.some(line => /^Start the minigame! \| \d+m away \| \(Click the corpse\)/.test(line)), dSeen, 8000);
  });

  test('the detective searches the body, brushes the clue out of the ground and the case is searched', async ({ player, server }) => {
    await give(server, player, 'minecraft:brush');
    const clues = await startSearch(server, player, murder, dSeen);
    expect(clues.length).toBe(1);

    await brushOut(server, player, clues[0]);

    await chatLine(dSeen, /Recovered Chipped tooth\./);
    await chatLine(dSeen, /Every piece of evidence is secured\./);
    await statusUntil(murder.id, 'SEARCHED');
    await until('the next step on the action bar', () => dSeen.actionBars.some(line => /^Analyze Evidence/.test(line)), dSeen, 8000);
    await until('the clue handed over', () => carrying(player.bot).some(item => item !== 'brush x1'));
  });

  test('the suspect list names the killer and nobody else, and solving the case pays them the wanted point', async ({ player }) => {
    const file = await open(player, `/hs investigation ${murder.reference}`);
    const suspects = await follow(player, file, /^Suspects \(1\)$/);
    expect(labels(suspects)).toEqual([killer.username]);

    const solved = await follow(player, await open(player, `/hs investigation ${murder.reference}`), 'Solve case');
    expect(solved.body[0]).toBe(`✔ You solved case #${murder.reference}.`);
    await statusUntil(murder.id, 'SOLVED');
    expect(await chatLine(dSeen, /is now wanted at level 1/)).toContain(killer.username);
    await dbUntil('the wanted point', `SELECT newWantedLevel - previousWantedLevel, sentenceMinutes FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows.length === 1);
  });

  test('the killer reads the wanted point on their own status, and the Most Wanted board lists them', async ({ player }) => {
    const status = await open(killer, '/hs me');
    expect(status.body).toContain('Wanted level: 1');
    expect(status.body).toContain('Outstanding wanted points: 1');
    expect(kSeen.chat.filter(line => /wanted/i.test(line))).toEqual([]);

    const board = await open(player, '/hs wanted');
    const online = await follow(player, board, /^Online \(\d+\)$/);
    expect(labels(online)).toContain(`${killer.username} Wanted 1`);
    expect(leaksInDialog(status)).toEqual([]);
  });

  test('an officer tracks the killer from the board and the compass follows them', async ({ server }) => {
    await grant(server, officer.username, ...OFFICER, 'wanted.view', 'police.jail');
    await place(server, officer, killer);
    await settled(officer);
    const officerBars = bars(officer.bot);

    const board = await open(officer, '/hs wanted');
    const online = await follow(officer, board, /^Online \(\d+\)$/);
    const file = await follow(officer, online, `${killer.username} Wanted 1`);
    const landed = await follow(officer, await follow(officer, file, 'Track'), 'Start Tracking');
    expect(landed.body[0]).toBe(`✔ Tracking ${killer.username}.`);

    const want = await expected(server, officer.username, killer.username);
    const compass = await compassUntil(officerBars, 'a compass bar on the killer', c => c.target === killer.username);
    expect(compass.heading).toBe(want.heading);
    // The killer is told nothing of it.
    expect(kSeen.chat.filter(line => new RegExp(officer.username).test(line))).toEqual([]);
  });

  test('the officer reaches the killer, cuffs them, and walks them into the processing room, where they are read their charges', async ({ server }) => {
    officer.chat('/hs track cancel');
    const at = roomyPoint();
    await standAt(server, officer, at.x, 100, at.z);
    await standAt(server, killer, at.x + 1, 100, at.z);
    await settled(officer); await settled(killer);
    await armWith(server, officer, 'handcuffs');
    await cuff(officer, killer, oSeen);

    // Further than the leash reaches, so the killer is brought in behind the officer.
    await server.execute(`tp ${officer.username} 45 100 45`);
    const rights = await chatLine(kSeen, /You are being charged with/, 8000);
    expect(rights).toContain(`Officer ${officer.username}`);
    // What they are charged with is the case the detective solved.
    expect(rights).toContain(`${victim.username} Murder`);
    const choose = await loaded(officer.bot, await until('the jail form', () => oSeen.dialogs.find(dialog => /^JAIL /.test(dialog.title)), oSeen));
    expect(choose.title).toBe(`JAIL ${killer.username} » Choose a jail`);
  });

  test('the officer jails them for the time they choose, and the killer is in the cell with their things in the property room', async ({ server }) => {
    await give(server, killer, 'minecraft:emerald', 'container.5', 4);
    const choose = oSeen.dialogs.filter(dialog => /^JAIL /.test(dialog.title)).at(-1)!;
    const form = await follow(officer, choose, 'e2ejail');
    await press(officer.bot, form.buttons.find(button => button.label === 'Send to jail')!, { jailing_reason: `Journey ${killer.username}`, jail_time: '10m' });

    await until('the killer in the jail', () => inJail(killer.bot), kSeen, 8000);
    await dbUntil('the jailing', `SELECT COUNT(*) FROM JailHistory WHERE reason = 'Journey ${killer.username}' AND serving = 1`, rows => rows[0][0] === '1');
    expect(await chatLine(kSeen, /Your belongings .* were logged into the property room until your release/)).toMatch(/1 stack/);
    expect(carrying(killer.bot)).toEqual([]);
    // The arrest is the officer's to hear of, and the cuffs are off the killer's action bar.
    await chatLine(oSeen, new RegExp(`for arresting ${killer.username}`));
    await until('the cuffs off the action bar', () => !/Cuffed by/.test(kSeen.actionBars.at(-1) ?? ''), kSeen);
    // The leash is off: the officer walking away leaves them where they are.
    await server.execute(`tp ${officer.username} 0 100 0`);
    await wait(1500);
    expect(inJail(killer.bot)).toBe(true);
    expect(leaksSeen(kSeen)).toEqual([]);
  });

  test('the jailing settled the wanted point, and the killer can neither bail out nor surrender from the cell', async () => {
    const status = await open(killer, '/hs me');
    expect(status.body).toContain('Wanted level: 0');
    expect(status.body).toContain('Outstanding wanted points: 0');
    const sentence = await open(killer, '/hs sentence');
    expect(sentence.body[0]).toBe('Status: Serving, held at e2ejail');
    expect(sentence.body[2]).toBe(`Committed to e2ejail. Reason: Journey ${killer.username}`);

    killer.chat('/hs bail');
    await chatLine(kSeen, /Bail is not available on this server/);
    killer.chat('/hs surrender');
    await chatLine(kSeen, /You have to be inside a police processing room to turn yourself in/);
    expect(inJail(killer.bot)).toBe(true);
  });

  test('staff release them, the killer is told why and given their things, and the file keeps both events', async ({ player }) => {
    player.chat(`/hs admin release ${killer.username} Journey over`);

    await chatLine(kSeen, /Released from e2ejail: Journey over/);
    expect(await chatLine(kSeen, /Signed out of the property room/)).toMatch(/1 stack/);
    await until('the things back', () => carrying(killer.bot).join() === 'emerald x4', kSeen);
    await dbUntil('the release', `SELECT eventType FROM JailHistory WHERE reason = 'Journey over'`, rows => rows.length === 1 && rows[0][0] === 'RELEASE');

    const history = await follow(player, await open(player, `/hs player ${killer.username}`), 'Jail History');
    expect(labels(history).map(label => label.split(' ')[0])).toEqual(['RELEASE', 'JAIL']);
    const status = await open(killer, '/hs me');
    expect(status.body).toContain('Wanted level: 0');
    expect(status.body).toContain('Sentence if jailed now: None');
    expect([...leaksSeen(kSeen), ...leaksSeen(oSeen), ...leaksSeen(dSeen)]).toEqual([]);
  });
});
