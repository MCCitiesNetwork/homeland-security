import { test, expect, describe } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { Case, claim, corpseSeenBy, goToScene, reportedMurder, statusOf, statusUntil } from '../lib/cases.js';
import { follow, labels, open } from '../lib/files.js';
import type { Dialog } from '../lib/dialogs.js';
import { carrying, inJail, jail } from '../lib/jail.js';
import type { Seen } from '../lib/world.js';
import { chatLine, dbUntil, dbValue, leaksInDialog, leaksSeen, settle, until, wait, watch } from '../lib/world.js';

/**
 * What staff do to a case from its admin screen, and the life of a voided case: voided, opened for
 * review, reinstated, deleted. Each action lands back on a screen with a line saying what it did.
 */

const adminOf = async (player: PlayerWrapper, murder: Case): Promise<Dialog> => follow(player, await open(player, `/hs investigation ${murder.reference}`), 'Case admin');

describe.serial('a case, run from its admin screen', () => {
  let murder: Case;
  let helper = '';

  test('the admin screen shows the status and each detective with their progress', async ({ player, server, createPlayer }) => {
    const killer = await createPlayer({ as: 'killer' });
    const victim = await createPlayer({ as: 'victim' });
    helper = (await createPlayer({ as: 'helper' })).username;
    murder = await reportedMurder(server, killer, victim);
    await player.makeOp();
    await wait(400);
    await claim(player, victim.username);

    const admin = await adminOf(player, murder);
    expect(admin.title).toBe(`CASE #${murder.reference} » Case admin`);
    expect(admin.body.slice(0, 2)).toEqual(['Status: Open', 'Detectives: 1']);
    // Nothing done yet, or the visit to the scene: late in a full run the scene can be where this bot stands.
    expect(admin.body[2]).toMatch(new RegExp(`^Detective ${player.username}, progress (0|15)$`));
    expect(admin.fields.find(f => f.key === 'status')).toEqual({ key: 'status', type: 'minecraft:single_option', label: 'Status', initial: 'open', options: ['open', 'solved', 'reported', 'not_reported', 'cold', 'searched'] });
    expect(admin.exit?.label).toBe('« Back to Case file');
    expect(leaksInDialog(admin)).toEqual([]);
  });

  test('adding a detective needs a name, refuses one nobody has, and adds a real one once', async ({ player }) => {
    let admin = await adminOf(player, murder);
    admin = await follow(player, admin, 'Add detective');
    expect(admin.body[0]).toBe("✘ Type a player's name or UUID to add a detective.");

    admin = await follow(player, admin, 'Add detective', { add_detective: helper });
    expect(admin.body[0]).toBe(`✔ Added ${helper} to the case.`);
    expect(admin.body).toContain('Detectives: 2');
    expect(labels(admin)).toContain(`Remove ${helper}`);

    admin = await follow(player, admin, 'Add detective', { add_detective: helper });
    expect(admin.body[0]).toMatch(/^✘ /);
    expect(admin.body).toContain('Detectives: 2');
    expect(dbValue(`SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('2');
  });

  test('a detective\'s progress is set by typing a number, and anything else is refused', async ({ player }) => {
    const admin = await adminOf(player, murder);
    let form = await follow(player, admin, `Set progress of ${helper}`);
    expect(form.title).toBe(`CASE #${murder.reference} » Progress of ${helper}`);
    expect(form.exit?.label).toBe('Cancel');

    for (const bad of ['', 'abc', '-5', '1.5', '99999999999999999999']) {
      form = await follow(player, form, 'Set Progress', { progress: bad });
      expect(form.title).toBe(`CASE #${murder.reference} » Progress of ${helper}`);
      expect(form.body[0]).toMatch(/^✘ /);
    }
    const after = await follow(player, form, 'Set Progress', { progress: '40' });
    expect(after.title).toBe(`CASE #${murder.reference} » Case admin`);
    expect(after.body[0]).toBe(`✔ Set the progress of ${helper} from 0 to 40.`);
    await dbUntil('the stored progress', `SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}' AND progress = 40`, rows => rows[0][0] === '1');
  });

  test('removing a detective asks first and then takes them off', async ({ player }) => {
    const admin = await adminOf(player, murder);
    const ask = await follow(player, admin, `Remove ${helper}`);
    expect(ask.exit?.label).toBe('Cancel');
    expect(ask.body.join(' ')).toContain(helper);
    const after = await follow(player, ask, labels(ask)[0]);

    expect(after.title).toBe(`CASE #${murder.reference} » Case admin`);
    expect(after.body[0]).toMatch(/^✔ /);
    expect(after.body).toContain('Detectives: 1');
    await dbUntil('one detective left', `SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] === '1');
  });

  test('the status is saved from the list, and a value the list never offered changes nothing', async ({ player }) => {
    let admin = await adminOf(player, murder);
    admin = await follow(player, admin, 'Save status', { status: 'not_a_status' });
    expect(statusOf(murder.id)).toBe('OPEN');

    admin = await follow(player, admin.buttons.length ? admin : await adminOf(player, murder), 'Save status', { status: 'cold' });
    expect(admin.body[0]).toBe(`✔ Case #${murder.reference} is now Cold case.`);
    expect(admin.body).toContain('Status: Cold case');
    await statusUntil(murder.id, 'COLD');
  });

  test('a cold case can no longer be dropped, and its file says it is cold', async ({ player }) => {
    const file = await open(player, `/hs investigation ${murder.reference}`);
    expect(file.body).toContain('Status: Cold case');
    expect(labels(file)).not.toContain('Drop case');
    expect(labels(file)).toContain('Case admin');
  });
});

test('dropping a case hands it back for another detective and says so on the case board', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await wait(400);
  const file = await claim(player, victim.username);

  // Dropping asks first, as Void and Delete do: every detective on the case loses it, and their progress on it.
  const ask = await follow(player, file, 'Drop case');
  expect(ask.title).toBe(`CASE #${murder.reference} » Drop case`);
  expect(ask.body).toEqual([`Drop case #${murder.reference}?\nIt goes back to the reports queue for another detective to claim. Every detective on it, 1 now, loses it and their progress on it.`]);
  expect(ask.exit?.label).toBe('Cancel');
  expect(statusOf(murder.id)).toBe('OPEN');
  const after = await follow(player, ask, 'Drop case');

  expect(after.title).toBe('CASES » Case board');
  expect(after.body[0]).toBe(`✔ You dropped case #${murder.reference}.`);
  await dbUntil('no detective', `SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] === '0');
  await statusUntil(murder.id, 'REPORTED');
});

describe.serial('a voided case', () => {
  let murder: Case;
  let killer = '';

  test('voiding a solved case takes its wanted point off the suspect and keeps the case for review', async ({ player, server, createPlayer }) => {
    const k = await createPlayer({ as: 'killer' });
    const victim = await createPlayer({ as: 'victim' });
    killer = k.username;
    murder = await reportedMurder(server, k, victim);
    await player.makeOp();
    await wait(400);
    await server.execute(`hs admin investigation status ${murder.reference} SOLVED`);
    await dbUntil('the awarded point', `SELECT COUNT(*) FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] === '1');

    const file = await open(player, `/hs investigation ${murder.reference}`);
    const form = await follow(player, file, 'Void case');
    expect(form.title).toBe(`CASE #${murder.reference} » Void case`);
    expect(form.body.join('\n')).toContain(`Void case #${murder.reference}, the death of ${victim.username}?`);
    const refused = await follow(player, form, 'Void case');
    expect(refused.body[0]).toMatch(/^✘ .*reason/i);

    const after = await follow(player, refused, 'Void case', { void_reason: `A bug named ${killer}` });
    expect(after.body[0]).toBe(`✔ Voided case #${murder.reference}. It took 1 wanted point off 1 player and released 0 of them.`);
    // A voided case can be read and not changed.
    expect(labels(after)).not.toContain('Void case');
    expect(labels(after)).not.toContain('Case admin');
    await dbUntil('the void', `SELECT voidKind, recordsErased FROM RecordVoid WHERE reason = 'A bug named ${killer}'`, rows => rows.length === 1 && rows[0][1] === '1');
    expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${murder.id}' AND removesChangeUuid IS NULL AND newWantedLevel > previousWantedLevel`)).toBe('0');
    expect(dbValue(`SELECT COUNT(*) FROM Attack WHERE investigationUuid = '${murder.id}'`)).not.toBe('0');
  });

  test('it leaves the board, the search and the suspect\'s file', async ({ player }) => {
    const file = await open(player, `/hs player ${killer}`);
    expect(file.body).toContain('Wanted level: 0. Outstanding wanted points: 0');
    expect(labels(file)).toContain('Cases (0)');
    const seen = watch(player.bot);
    player.chat(`/hs investigation ${murder.reference}`);
    await chatLine(seen, new RegExp(`No case matches ${murder.reference}`));
  });

  test('the Voided list shows it with what it took off, and opens the case to read', async ({ player }) => {
    const list = await open(player, '/hs voided');
    const row = labels(list).find(label => label.startsWith(`Case #${murder.reference}`))!;
    const detail = await follow(player, list, row);
    expect(detail.title).toBe(`VOIDED » Case #${murder.reference}`);
    expect(detail.body.join('\n')).toContain(`Players: ${killer}`);
    expect(detail.body.join('\n')).toContain(`Reason: A bug named ${killer}`);
    expect(labels(detail)).toEqual(['Open Case', 'Mark Upheld', 'Reinstate', 'Delete Case']);

    const opened = await follow(player, detail, 'Open Case');
    expect(opened.title).toBe(`CASE #${murder.reference} » Case file`);
    expect(opened.exit?.label).toBe(`« Back to Case #${murder.reference}`);
    for (const forbidden of ['Void case', 'Drop case', 'Case admin', 'Claim case']) expect(labels(opened)).not.toContain(forbidden);
    expect([...leaksInDialog(detail), ...leaksInDialog(opened)]).toEqual([]);
  });

  test('reinstating it files the point again and brings the case back', async ({ player }) => {
    const list = await open(player, '/hs voided');
    const detail = await follow(player, list, labels(list).find(label => label.startsWith(`Case #${murder.reference}`))!);
    const ask = await follow(player, detail, 'Reinstate');
    expect(ask.title).toBe(`VOIDED » Reinstate #${murder.reference}`);
    expect(ask.body.join('\n')).toContain('This files 1 wanted point again, dated today, and deletes the void.');
    // The case was solved when it was voided, so the screen names that, not the general rule.
    expect(ask.body.join('\n')).toContain('The case comes back as Solved.');
    const after = await follow(player, ask, 'Reinstate');

    expect(after.title).toBe('VOIDED » Voided List');
    expect(after.body[0]).toBe(`✔ Reinstated the void of #${murder.reference}. It filed 1 wanted point again.`);
    await dbUntil('the void gone', `SELECT COUNT(*) FROM RecordVoid WHERE reason = 'A bug named ${killer}'`, rows => rows[0][0] === '0');
    const file = await open(player, `/hs player ${killer}`);
    expect(file.body).toContain('Wanted level: 1. Outstanding wanted points: 1');
    expect((await open(player, `/hs investigation ${murder.reference}`)).title).toBe(`CASE #${murder.reference} » Case file`);
  });
});

test('a voided case can be deleted from its review screen, and then every row of it is gone', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await wait(400);
  const form = await follow(player, await claim(player, victim.username), 'Void case');
  await follow(player, form, 'Void case', { void_reason: `Delete ${victim.username}` });
  await dbUntil('the void', `SELECT recordsErased FROM RecordVoid WHERE reason = 'Delete ${victim.username}'`, rows => rows.length === 1 && rows[0][0] === '1');

  const list = await open(player, '/hs voided');
  const detail = await follow(player, list, labels(list).find(label => label.startsWith(`Case #${murder.reference}`))!);
  const ask = await follow(player, detail, 'Delete Case');
  expect(ask.exit?.label).toBe('Cancel');
  const after = await follow(player, ask, labels(ask)[0]);
  expect(after.body[0]).toMatch(/^✔ /);

  await dbUntil('the case gone', `SELECT COUNT(*) FROM Investigation WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] === '0');
  expect(dbValue(`SELECT COUNT(*) FROM RecordVoid WHERE reason = 'Delete ${victim.username}'`)).toBe('0');
  expect(dbValue(`SELECT COUNT(*) FROM Attack WHERE investigationUuid = '${murder.id}'`)).toBe('0');
});

test('the case search finds a case by its suspect, its victim and its detective, and by nobody else', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const stranger = await createPlayer();
  await reportedMurder(server, killer, victim);
  await player.makeOp();
  await wait(400);
  await claim(player, victim.username);

  const search = await open(player, '/hs search');
  expect(search.title).toBe('SEARCH » Case Search');
  const type = search.fields.find(f => f.key === 'type')!;
  for (const [role, name, expected] of [['suspect', killer.username, 1], ['victim', victim.username, 1], ['detective', player.username, 1], ['suspect', stranger.username, 0], ['victim', killer.username, 0]] as const) {
    const option = type.options.find(o => o.toLowerCase().includes(role))!;
    const results = await follow(player, await open(player, '/hs search'), 'Search', { player: name, type: option });
    const rows = labels(results).filter(label => label.includes(`${victim.username} Murder`));
    expect(rows.length).toBe(expected);
    expect(leaksInDialog(results)).toEqual([]);
  }
  const empty = await follow(player, await open(player, '/hs search'), 'Search', { player: '' });
  expect(empty.body[0]).toMatch(/^✘ /);
});

test('the audit lists what the blame rule no longer holds and changes nothing', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await wait(400);
  await server.execute(`hs admin investigation status ${murder.reference} SOLVED`);
  await dbUntil('the awarded point', `SELECT COUNT(*) FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] === '1');
  const seen = watch(player.bot);
  const before = dbValue('SELECT COUNT(*) FROM RecordVoid');

  player.chat('/hs admin audit');
  expect(await chatLine(seen, /Judged \d+ cases?\./, 15000)).toMatch(/Every wanted point still holds\.|Voided whole: \d+\. Wanted points voided on their own: \d+\./);
  await settle();
  expect(dbValue('SELECT COUNT(*) FROM RecordVoid')).toBe(before);
  // The killer struck the only blows: the rule still names them, so their point is not on the list.
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('1');
  expect(leaksSeen(seen)).toEqual([]);
});

/** Whether a body stands at the scene, as the bot sees it. */
const bodyAt = (player: PlayerWrapper, murder: Case): boolean => {
  const [x, , z] = murder.spot.split(' ').map(Number);
  return Object.values(player.bot.entities).some(entity => entity.name === 'mannequin' && Math.hypot(entity.position.x - (x + 0.5), entity.position.z - (z + 0.5)) < 1.2);
};

test('voiding a case that is still open takes its body off the scene, and reinstating it brings the case back cold', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await wait(400);
  await goToScene(server, player.username, murder);
  await corpseSeenBy(player.bot, murder.spot);
  const form = await follow(player, await claim(player, victim.username), 'Void case');

  await follow(player, form, 'Void case', { void_reason: `Body ${victim.username}` });

  await until('the body gone', () => !bodyAt(player, murder), undefined, 8000);

  const list = await open(player, '/hs voided');
  const detail = await follow(player, list, labels(list).find(label => label.startsWith(`Case #${murder.reference}`))!);
  const ask = await follow(player, detail, 'Reinstate');
  expect(ask.body.join('\n')).toContain('The case comes back cold: its scene, corpse and minigame are not rebuilt.');
  const after = await follow(player, ask, 'Reinstate');
  expect(after.body[0]).toMatch(/^✔ Reinstated the void of /);
  await statusUntil(murder.id, 'COLD');
  expect((await open(player, `/hs investigation ${murder.reference}`)).body).toContain('Status: Cold case');
});

describe.serial('voiding a case whose killer is already in jail for it', () => {
  let murder: Case;
  let killer: PlayerWrapper;
  let victimName = '';
  let k: Seen;

  test('voiding it frees the killer, who is told they may go and is handed back what they carried', async ({ player, server, createPlayer }) => {
    killer = await createPlayer({ as: 'killer' });
    const victim = await createPlayer({ as: 'victim' });
    victimName = victim.username;
    murder = await reportedMurder(server, killer, victim);
    await player.makeOp();
    await wait(400);
    await goToScene(server, player.username, murder);
    await corpseSeenBy(player.bot, murder.spot);
    await server.execute(`hs admin investigation status ${murder.reference} SOLVED`);
    await dbUntil('the awarded point', `SELECT COUNT(*) FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] === '1');
    await until('the body taken away with the solved case', () => !bodyAt(player, murder), undefined, 8000);
    await server.execute(`clear ${killer.username}`);
    await server.execute(`give ${killer.username} minecraft:emerald 2`);
    await until('the emeralds', () => carrying(killer.bot).length === 1);
    await jail(player, killer, '30m', `Voided ${killer.username}`);
    k = watch(killer.bot);

    const form = await follow(player, await open(player, `/hs investigation ${murder.reference}`), 'Void case');
    const after = await follow(player, form, 'Void case', { void_reason: `Wrong person ${killer.username}` });

    expect(after.body[0]).toBe(`✔ Voided case #${murder.reference}. It took 1 wanted point off 1 player and released 1 of them.`);
    await chatLine(k, /You're free to go\. What you were jailed for was taken off your record\./);
    expect(await chatLine(k, /Signed out of the property room/)).toMatch(/1 stack/);
    await until('the emeralds back', () => carrying(killer.bot).join() === 'emerald x2', k);
    // The jailing was for the case, so it goes with it.
    await dbUntil('the jailing erased', `SELECT COUNT(*) FROM JailHistory WHERE reason = 'Voided ${killer.username}'`, rows => rows[0][0] === '0');
    expect(leaksSeen(k)).toEqual([]);
  });

  test('the freed killer is free to leave the cell and has no wanted point, and the case is gone from the case search', async ({ player, server }) => {
    await server.execute(`tp ${killer.username} 0 100 0`);
    await wait(1500);
    expect(inJail(killer.bot)).toBe(false);
    expect(k.chat.filter(line => /Escape blocked/.test(line))).toEqual([]);
    const status = await open(killer, '/hs me');
    expect(status.body).toContain('Wanted level: 0');

    const search = await open(player, '/hs search');
    const option = search.fields.find(f => f.key === 'type')!.options.find(o => o.toLowerCase().includes('suspect'))!;
    const results = await follow(player, search, 'Search', { player: killer.username, type: option });
    expect(labels(results).filter(label => label.includes(`${victimName} Murder`))).toEqual([]);
  });

  test('marking the void upheld ends its review: it leaves the list to review and shows under the upheld ones', async ({ player }) => {
    const list = await open(player, '/hs voided');
    const detail = await follow(player, list, labels(list).find(label => label.startsWith(`Case #${murder.reference}`))!);
    const after = await follow(player, detail, 'Mark Upheld');
    expect(after.body[0]).toBe(`✔ Marked Case #${murder.reference} upheld.`);

    expect(labels(after).some(label => label.startsWith(`Case #${murder.reference}`))).toBe(false);
    const upheld = await follow(player, after, 'Show', { showing: 'upheld', find: murder.reference });
    expect(labels(upheld).some(label => label.startsWith(`Case #${murder.reference}`))).toBe(true);
  });

  test('reinstating it files the point again and leaves a solved case solved, and the killer stays out of the cell', async ({ player }) => {
    const list = await follow(player, await open(player, '/hs voided'), 'Show', { showing: 'upheld', find: murder.reference });
    const detail = await follow(player, list, labels(list).find(label => label.startsWith(`Case #${murder.reference}`))!);
    const after = await follow(player, await follow(player, detail, 'Reinstate'), 'Reinstate');

    expect(after.body[0]).toBe(`✔ Reinstated the void of #${murder.reference}. It filed 1 wanted point again.`);
    expect(statusOf(murder.id)).toBe('SOLVED');
    const status = await open(killer, '/hs me');
    expect(status.body).toContain('Wanted level: 1');
    expect(inJail(killer.bot)).toBe(false);
    expect((await open(player, `/hs investigation ${murder.reference}`)).body).toContain('Status: Solved');
  });
});

test('voiding a case whose jailing also covered another wanted point frees the killer when the case\'s time was all that was left, and says so', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer({ as: 'killer' });
  const victim = await createPlayer({ as: 'victim' });
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await wait(400);
  await goToScene(server, player.username, murder);
  await corpseSeenBy(player.bot, murder.spot);
  // The solved case files its point with 15 minutes, as investigation-lifecycle.yml ships.
  await server.execute(`hs admin investigation status ${murder.reference} SOLVED`);
  await dbUntil('the awarded point', `SELECT COUNT(*) FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] === '1');
  await until('the body taken away with the solved case', () => !bodyAt(player, murder), undefined, 8000);
  const other = `Other point ${killer.username}`;
  await server.execute(`hs admin wanted ${killer.username} add 1 5 0 ${other}`);
  await dbUntil('the other point', `SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = '${other}'`, rows => rows[0][0] === '1');
  // Ten minutes, less than the case's fifteen, so taking the case's time off leaves nothing.
  const reason = `Amended ${killer.username}`;
  await jail(player, killer, '10m', reason);
  const k = watch(killer.bot);

  const form = await follow(player, await open(player, `/hs investigation ${murder.reference}`), 'Void case');
  const after = await follow(player, form, 'Void case', { void_reason: `Wrong person ${killer.username}` });

  expect(after.body[0]).toMatch(new RegExp(`^✔ Voided case #${murder.reference}`));
  await chatLine(k, /You're free to go\. Time was taken off your sentence, and none is left to serve\./);
  expect(k.chat.filter(line => /taken off your record/.test(line))).toEqual([]);
  // The jailing answered for the other point too, so it stays on the record.
  await dbUntil('the jailing kept, with nothing left', `SELECT remainingMs, serving FROM JailHistory WHERE reason LIKE '${reason}%'`, rows => rows.length === 1 && rows[0][0] === '0' && rows[0][1] === '0');
  expect(leaksSeen(k)).toEqual([]);
});
