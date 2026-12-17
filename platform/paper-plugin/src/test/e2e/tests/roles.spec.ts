import { test, expect, describe } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { claim, reportedMurder } from '../lib/cases.js';
import { forgetDialogs, nextDialog, press } from '../lib/dialogs.js';
import { follow, labels, open, pageWith, voidAbout } from '../lib/files.js';
import { inJail } from '../lib/jail.js';
import { buttonLabelled, clickAndWatch } from '../lib/stale.js';
import { chatLine, dbUntil, dbValue, grant, hit, gather, leaksSeen, revoke, settle, uuidOf, wait, watch } from '../lib/world.js';

/**
 * What one permission node opens, and what it does not. Staff on the live server hold a few nodes
 * each, never all of them, so these players are given exactly one or two and no operator status.
 */

const homeButtons = async (player: PlayerWrapper): Promise<string[]> => labels(await open(player, '/hs')).map(label => label.replace(/[·(].*$/, '').trim());

test('a player with no node sees only their own screens on Home', async ({ player }) => {
  expect(await homeButtons(player)).toEqual(['My Status', 'My Debts', 'Duel', 'Settings']);
});

test('each node adds its own buttons to Home and no others', async ({ player, server }) => {
  const own = ['My Status', 'My Debts', 'Duel', 'Settings'];
  const added: Record<string, string[]> = {};
  for (const node of ['detective', 'investigation.list', 'emergency.view', 'wanted.view', 'record.criminal.other', 'debt.others', 'void.review', 'admin.tools', 'officer', 'police.jail', 'search', 'replay', 'audit', 'void', 'wanted.create']) {
    await grant(server, player.username, node);
    added[node] = (await homeButtons(player)).filter(button => !own.includes(button));
    await revoke(server, player.username, node);
  }
  expect(added).toEqual({
    // The calls list opens for a detective and for anybody given emergency.view.
    'detective': ['Case Board', 'Emergency Calls'],
    'investigation.list': ['Case Board'],
    'emergency.view': ['Emergency Calls'],
    'wanted.view': ['Most Wanted'],
    'record.criminal.other': ['Look Up a Player'],
    'debt.others': ['Outstanding Debts'],
    'void.review': ['Voided'],
    'admin.tools': ['Admin Tools'],
    'officer': [], 'police.jail': [], 'search': [], 'replay': [], 'audit': [], 'void': [], 'wanted.create': [],
  });
  expect(await homeButtons(player)).toEqual(own);
});

test('a player with no node is refused every staff command, in chat, without a screen', async ({ player, createPlayer }) => {
  const other = await createPlayer();
  const seen = watch(player.bot);
  for (const command of ['/cases', '/hs calls', '/hs wanted', '/hs debts', '/hs voided', '/hs search', `/hs player ${other.username}`,
                         `/hs record criminal ${other.username}`, `/hs sentence ${other.username}`, `/hs admin jail ${other.username}`,
                         `/hs admin wanted ${other.username} add 1 1 0`, '/hs reload', '/hs admin audit', `/hs wanted create ${other.username}`]) {
    player.chat(command);
  }
  await wait(2500);
  expect(seen.dialogs.map(dialog => dialog.title)).toEqual([]);
  // The two commands that would file a wanted point, and the one that would jail, did nothing to them.
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE criminalUniqueIdentifier = '${uuidOf(other.bot)}'`)).toBe('0');
  expect(dbValue(`SELECT COUNT(*) FROM JailHistory WHERE criminalUniqueIdentifier = '${uuidOf(other.bot)}'`)).toBe('0');
});

test('a detective claims a case, and a second detective is told it is no longer available', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const second = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await grant(server, player.username, 'detective');
  await grant(server, second.username, 'detective');

  const unclaimed = await pageWith(player, await follow(player, await open(player, '/cases'), /^Unclaimed/), `${victim.username} Murder`);
  const confirm = await follow(player, unclaimed, new RegExp(`^${victim.username} Murder`));
  const file = await follow(player, confirm, 'Claim case');
  expect(file.title).toBe(`CASE #${murder.reference} » Case file`);
  // A detective who is not staff has no admin screen, and cannot void.
  expect(labels(file)).not.toContain('Case admin');
  expect(labels(file)).not.toContain('Void case');
  expect(labels(file)).toContain('Drop case');

  const seen = watch(second.bot);
  second.chat(`/hs investigation open ${murder.reference}`);
  await chatLine(seen, /Another detective already has this case\./);
  second.chat(`/hs investigation ${murder.reference}`);
  await wait(1200);
  expect(seen.dialogs.map(dialog => dialog.title)).toEqual([]);
});

test('somebody who may only read the board opens an unclaimed case without being asked to claim it', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await grant(server, player.username, 'investigation.list');

  const unclaimed = await pageWith(player, await follow(player, await open(player, '/cases'), /^Unclaimed/), `${victim.username} Murder`);
  const opened = await follow(player, unclaimed, new RegExp(`^${victim.username} Murder`));

  expect(opened.title).toBe(`CASE #${murder.reference} » Case file`);
  expect(labels(opened)).not.toContain('Claim case');
  expect(labels(opened)).not.toContain('Drop case');
  expect(labels(opened)).not.toContain('Void case');
  expect(dbValue(`SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('0');
});

test('Claim pressed after the detective node was taken away claims nothing and says why', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await grant(server, player.username, 'detective');
  const unclaimed = await pageWith(player, await follow(player, await open(player, '/cases'), /^Unclaimed/), `${victim.username} Murder`);
  const confirm = await follow(player, unclaimed, new RegExp(`^${victim.username} Murder`));

  await revoke(server, player.username, 'detective');
  forgetDialogs(player.bot);
  const following = nextDialog(player.bot, 2500).catch(() => null);
  await press(player.bot, confirm.buttons.find(button => button.label === 'Claim case')!);
  const shown = await following;

  // The list it was opened from needs the node too, so the refusal lands on the confirmation itself,
  // shown again without its button and with the reason.
  expect(shown).not.toBeNull();
  expect(shown!.title).toBe(`CASE #${murder.reference} » Claim`);
  expect(labels(shown!)).not.toContain('Claim case');
  expect(shown!.body.join(' ')).toMatch(/aren't a detective/);
  expect(dbValue(`SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('0');
  expect(dbValue(`SELECT status FROM Investigation WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('REPORTED');
});

test('a button on a staff screen pressed after the node was taken away does nothing and closes the screen', async ({ player, server }) => {
  await grant(server, player.username, 'admin.tools');
  const tools = await follow(player, await open(player, '/hs'), 'Admin Tools');
  expect(tools.title).toBe('ADMIN » Admin Tools');

  await revoke(server, player.username, 'admin.tools');
  expect(tools.buttons.length).toBeGreaterThan(0);
  for (const button of tools.buttons) {
    forgetDialogs(player.bot);
    const following = nextDialog(player.bot, 2000).then(dialog => dialog.title, () => 'nothing');
    await press(player.bot, button);
    expect(await following).toBe('nothing');
  }
});

test('only an officer is told when somebody becomes wanted', async ({ player, server, createPlayer }) => {
  const officer = await createPlayer();
  const crook = await createPlayer();
  await grant(server, officer.username, 'officer');
  const o = watch(officer.bot), p = watch(player.bot), c = watch(crook.bot);

  await server.execute(`hs admin wanted ${crook.username} add 2 5 0 Shoplifting`);

  expect(await chatLine(o, /is now wanted at level 2/)).toContain(crook.username);
  await wait(800);
  expect(p.chat.filter(line => /wanted/i.test(line))).toEqual([]);
  expect(c.chat.filter(line => /wanted/i.test(line))).toEqual([]);
});

test('a player may read their own criminal record and nobody else\'s', async ({ player, createPlayer }) => {
  const other = await createPlayer();
  const own = await open(player, '/hs record criminal');
  expect(own.title).toBe(`RECORD ${player.username} » Criminal Record`);

  const seen = watch(player.bot);
  player.chat(`/hs record criminal ${other.username}`);
  // The command is theirs to run, for their own record, so it is the record that refuses them.
  await chatLine(seen, /You don't have permission to view this record\./);
  expect(seen.dialogs.map(dialog => dialog.title)).toEqual([]);
});

test('a player may duel and consent with no node at all', async ({ player, server, createPlayer }) => {
  const rival = await createPlayer();
  const a = watch(player.bot), b = watch(rival.bot);
  await gather(server, [player.username, rival.username]);
  player.chat(`/duel ${rival.username}`);
  await chatLine(b, /challenged you to a duel/);
  rival.chat(`/duel accept ${player.username}`);
  await chatLine(a, /has started/);
  await hit(server, player.username, rival.username, 100);
  await chatLine(a, /ended with a death/);
});

/**
 * A permission taken away while a dialog is open. Whatever the player presses then, the server shows
 * nothing and takes the dialog off the screen, and what the button would have done is not done. Each
 * test presses once on a screen opened for it, since a dialog's other buttons are spent by a press.
 */

const closedWithNothingShown = (clicked: { cleared: boolean; shown: { title: string }[] }) => {
  expect(clicked.shown.map(dialog => dialog.title)).toEqual([]);
  expect(clicked.cleared).toBe(true);
};

test('the charge form sent after wanted.create was taken away files nothing, and closes', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  const reason = `Lost node ${crook.username}`;
  const typed = { wanted_reason: reason, wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '0' };
  await grant(server, player.username, 'wanted.create');
  const form = await open(player, `/hs wanted create ${crook.username}`);

  await revoke(server, player.username, 'wanted.create');
  closedWithNothingShown(await clickAndWatch(player, buttonLabelled(form, 'File Charges'), typed));
  await settle();
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = '${reason}'`)).toBe('0');

  // The same form from a player who still has the node is filed, so the press above was refused for the node.
  await grant(server, player.username, 'wanted.create');
  const filed = await follow(player, await open(player, `/hs wanted create ${crook.username}`), 'File Charges', typed);
  expect(filed.body[0]).toMatch(/^✔ Filed 1 wanted point against /);
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = '${reason}'`)).toBe('1');
});

test('the jail list, pressed after the staff tools were taken away, jails nobody and closes', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await grant(server, player.username, 'admin.tools', 'admin.jail');
  const list = await open(player, `/hs admin jail ${crook.username}`);

  await revoke(server, player.username, 'admin.tools');
  closedWithNothingShown(await clickAndWatch(player, buttonLabelled(list, 'e2ejail')));
  await settle();
  expect(inJail(crook.bot)).toBe(false);
  expect(dbValue(`SELECT COUNT(*) FROM JailHistory WHERE criminalUniqueIdentifier = '${uuidOf(crook.bot)}'`)).toBe('0');
});

test('the jailing form, sent after the staff tools were taken away, jails nobody and closes', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  const reason = `Lost jail node ${crook.username}`;
  await grant(server, player.username, 'admin.tools', 'admin.jail');
  const form = await follow(player, await open(player, `/hs admin jail ${crook.username}`), 'e2ejail');

  await revoke(server, player.username, 'admin.tools');
  closedWithNothingShown(await clickAndWatch(player, buttonLabelled(form, 'Send to jail'), { jailing_reason: reason, jail_time: '10m' }));
  await settle();
  expect(inJail(crook.bot)).toBe(false);
  expect(dbValue(`SELECT COUNT(*) FROM JailHistory WHERE reason = '${reason}'`)).toBe('0');
});

test('Accept on a duel challenge, pressed after the duel node was taken away, starts no duel and closes', async ({ player, server, createPlayer, cleanup }) => {
  const rival = await createPlayer();
  const p = watch(player.bot), r = watch(rival.bot);
  await gather(server, [player.username, rival.username]);
  rival.chat(`/duel ${player.username}`);
  await chatLine(p, /challenged you to a duel/);
  const challenge = await open(player, `/hs duel view ${rival.username}`);
  expect(labels(challenge)).toContain('Accept');

  // A node every player holds by default is taken away by setting it false, as a permission plugin does.
  cleanup(async () => { await server.execute(`lp user ${player.username} permission unset homelandsecurity.duel`); });
  await server.execute(`lp user ${player.username} permission set homelandsecurity.duel false`);
  await wait(400);
  closedWithNothingShown(await clickAndWatch(player, buttonLabelled(challenge, 'Accept')));
  await settle();
  expect(r.chat.filter(line => /has started/.test(line))).toEqual([]);
  expect(p.chat.filter(line => /has started/.test(line))).toEqual([]);
});

test('Turn yourself in, pressed after the surrender node was taken away, jails nobody and closes', async ({ player, server, cleanup }) => {
  await server.execute(`hs admin wanted ${player.username} add 1 20 0 Lost surrender node ${player.username}`);
  await dbUntil('the charge', `SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = 'Lost surrender node ${player.username}'`, rows => rows[0][0] === '1');
  await server.execute(`tp ${player.username} 45 100 45`);
  await wait(800);
  const confirm = await open(player, '/hs surrender');

  cleanup(async () => { await server.execute(`lp user ${player.username} permission unset homelandsecurity.jail.surrender`); });
  cleanup(async () => { await server.execute(`hs admin wanted ${player.username} clear`); });
  await server.execute(`lp user ${player.username} permission set homelandsecurity.jail.surrender false`);
  await wait(400);
  closedWithNothingShown(await clickAndWatch(player, buttonLabelled(confirm, 'Turn yourself in')));
  await settle();
  expect(inJail(player.bot)).toBe(false);
  expect(dbValue(`SELECT COUNT(*) FROM JailHistory WHERE criminalUniqueIdentifier = '${uuidOf(player.bot)}'`)).toBe('0');
});

describe.serial('a record opened three screens deep, then the record node taken away', () => {
  const names = { crook: '', reason: '' };

  test('the file of a player, with its wanted points and one point, is opened by staff who hold the node', async ({ player, server, createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    names.crook = crook.username; names.reason = `Deep ${crook.username}`;
    await server.execute(`hs admin wanted ${crook.username} add 1 5 0 ${names.reason}`);
    await dbUntil('the charge', `SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = '${names.reason}'`, rows => rows[0][0] === '1');
    await grant(server, player.username, 'record.criminal.other');
    const points = await follow(player, await open(player, `/hs player ${crook.username}`), 'Wanted Points');
    expect(labels(points)[0]).toBe(`${names.reason} +1 5m 0s`);
  });

  test('Back from the third screen closes the dialog and does not draw the list again', async ({ player, server }) => {
    await grant(server, player.username, 'record.criminal.other');
    const points = await follow(player, await open(player, `/hs player ${names.crook}`), 'Wanted Points');
    const point = await follow(player, points, labels(points)[0]);
    expect(point.title).toBe(`RECORD ${names.crook} » Wanted Point`);

    await revoke(server, player.username, 'record.criminal.other');
    closedWithNothingShown(await clickAndWatch(player, buttonLabelled(point, /^« Back to/)));
  });

  test('a row of the list closes the dialog and opens nothing', async ({ player, server }) => {
    await grant(server, player.username, 'record.criminal.other');
    const points = await follow(player, await open(player, `/hs player ${names.crook}`), 'Wanted Points');

    await revoke(server, player.username, 'record.criminal.other');
    closedWithNothingShown(await clickAndWatch(player, buttonLabelled(points, labels(points)[0])));
  });

  test('a button on the file closes the dialog and opens nothing', async ({ player, server }) => {
    await grant(server, player.username, 'record.criminal.other');
    const file = await open(player, `/hs player ${names.crook}`);

    await revoke(server, player.username, 'record.criminal.other');
    closedWithNothingShown(await clickAndWatch(player, buttonLabelled(file, 'Wanted Points')));
  });
});

describe.serial('a button that needs a node of its own, on a screen the player may still see', () => {
  const names = { crook: '', reason: '' };

  test('a wanted point is filed for a player', async ({ server, createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    names.crook = crook.username; names.reason = `Own node ${crook.username}`;
    await server.execute(`hs admin wanted ${crook.username} add 1 5 0 ${names.reason}`);
    await dbUntil('the charge', `SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = '${names.reason}'`, rows => rows[0][0] === '1');
  });

  const pointFor = async (player: PlayerWrapper) => {
    const points = await follow(player, await open(player, `/hs player ${names.crook}`), 'Wanted Points');
    return follow(player, points, labels(points)[0]);
  };

  test('with void taken away the point shows no Void Charge, and a press of it made before closes the dialog and voids nothing', async ({ player, server }) => {
    await grant(server, player.username, 'record.criminal.other', 'void', 'audit');
    const point = await pointFor(player);
    expect(labels(point)).toEqual(['Audit Charge', 'Void Charge']);

    await revoke(server, player.username, 'void');
    closedWithNothingShown(await clickAndWatch(player, buttonLabelled(point, 'Void Charge')));
    await settle();
    expect(dbValue(`SELECT COUNT(*) FROM RecordVoid WHERE reason LIKE '%${names.reason}%'`)).toBe('0');
    // The same screen opened afterwards no longer offers it, and still offers what the player may use.
    expect(labels(await pointFor(player))).toEqual(['Audit Charge']);
  });

  test('with audit taken away, Audit Charge closes the dialog', async ({ player, server }) => {
    await grant(server, player.username, 'record.criminal.other', 'void', 'audit');
    const point = await pointFor(player);

    await revoke(server, player.username, 'audit');
    closedWithNothingShown(await clickAndWatch(player, buttonLabelled(point, 'Audit Charge')));
    expect(labels(await pointFor(player))).toEqual(['Void Charge']);
  });
});

describe.serial('the voided list, opened by a reviewer who then loses the review node', () => {
  const names = { crook: '', reason: '' };

  test('a charge is voided by staff', async ({ player, createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    const victim = await createPlayer({ as: 'victim' });
    names.crook = crook.username; names.reason = `Void lost node ${crook.username}`;
    await player.makeOp();
    await wait(400);
    const file = await follow(player, await open(player, `/hs wanted create ${crook.username}`), 'File Charges', { wanted_reason: names.reason, wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '0' });
    const points = await follow(player, file, 'Wanted Points');
    const confirm = await follow(player, await follow(player, points, labels(points)[0]), 'Void Charge');
    await follow(player, confirm, 'Void charge', { void_reason: `Voided ${names.reason}` });
    await dbUntil('the void', `SELECT recordsErased FROM RecordVoid WHERE reason = 'Voided ${names.reason}'`, r => r.length === 1 && r[0][0] === '1');
  });

  test('Mark Upheld, pressed after void.review was taken away, reviews nothing and closes', async ({ server, createPlayer }) => {
    // Staff made the void as an operator; the reviewer is somebody else, holding only the review node.
    const player = await createPlayer({ as: 'reviewer' });
    await grant(server, player.username, 'void.review');
    const detail = (await voidAbout(player, names.crook))!;
    expect(labels(detail)).toEqual(['Mark Upheld', 'Reinstate']);

    await revoke(server, player.username, 'void.review');
    closedWithNothingShown(await clickAndWatch(player, buttonLabelled(detail, 'Mark Upheld')));
    await settle();
    expect(dbValue(`SELECT reviewedAtEpochMs IS NULL FROM RecordVoid WHERE reason = 'Voided ${names.reason}'`)).toBe('1');
  });

  test('Back from a void to the list closes the dialog, and the void is still there to review', async ({ server, createPlayer }) => {
    // Staff made the void as an operator; the reviewer is somebody else, holding only the review node.
    const player = await createPlayer({ as: 'reviewer' });
    await grant(server, player.username, 'void.review');
    const detail = (await voidAbout(player, names.crook))!;

    await revoke(server, player.username, 'void.review');
    closedWithNothingShown(await clickAndWatch(player, buttonLabelled(detail, /^« Back to/)));
    expect(dbValue(`SELECT COUNT(*) FROM RecordVoid WHERE reason = 'Voided ${names.reason}' AND reviewedAtEpochMs IS NULL`)).toBe('1');
  });

  test('Reinstate, pressed after void.review was taken away, files nothing again and closes', async ({ server, createPlayer }) => {
    // Staff made the void as an operator; the reviewer is somebody else, holding only the review node.
    const player = await createPlayer({ as: 'reviewer' });
    await grant(server, player.username, 'void.review');
    const detail = (await voidAbout(player, names.crook))!;

    await revoke(server, player.username, 'void.review');
    closedWithNothingShown(await clickAndWatch(player, buttonLabelled(detail, 'Reinstate')));
    await settle();
    expect(dbValue(`SELECT COUNT(*) FROM RecordVoid WHERE reason = 'Voided ${names.reason}'`)).toBe('1');
  });
});

test('a player who lost a node after logging in gets the reply one who never had it gets, never a key or a trace', async ({ player, server, createPlayer }) => {
  const never = await createPlayer();
  const lost = player;
  const other = await createPlayer();
  const commands = ['/hs wanted', '/hs voided', '/hs search', '/hs calls', '/hs admin audit', '/hs reload', `/hs player ${other.username}`, `/hs wanted create ${other.username}`];
  await grant(server, lost.username, 'wanted.view', 'void.review', 'search', 'emergency.view', 'audit', 'admin.tools', 'record.criminal.other', 'wanted.create');
  // Their client's command list is drawn now, with all of it in.
  await revoke(server, lost.username, 'wanted.view', 'void.review', 'search', 'emergency.view', 'audit', 'admin.tools', 'record.criminal.other', 'wanted.create');
  const heard = async (who: PlayerWrapper) => {
    const seen = watch(who.bot);
    for (const command of commands) who.chat(command);
    await wait(2500);
    return seen;
  };

  const a = await heard(never), b = await heard(lost);
  expect(b.chat).toEqual(a.chat);
  expect(b.dialogs.map(dialog => dialog.title)).toEqual([]);
  expect(leaksSeen(b)).toEqual([]);
});

test('a detective who has not earned a part of a case is told how far they are, on the screen and never in chat', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await grant(server, player.username, 'detective');
  const file = await claim(player, victim.username);
  // The buttons drawn scrambled are the ones not yet earned.
  const locked = file.buttons.filter(button => button.obfuscated).map(button => button.label);
  expect(locked.length).toBeGreaterThan(0);
  const seen = watch(player.bot);

  for (const label of locked) {
    const caseFile = await open(player, `/hs investigation ${murder.reference}`);
    const notice = await follow(player, caseFile, label);
    expect(notice.title).toMatch(new RegExp(`^CASE #${murder.reference} » .+ locked$`));
    expect(notice.body.join(' ')).toMatch(/You have not unlocked the .+ yet\. Your progress is \d+ out of the \d+ required\./);
    const back = await follow(player, notice, /^« Back to/);
    expect(back.title).toBe(`CASE #${murder.reference} » Case file`);
  }
  expect(seen.chat.filter(line => /unlock|progress|locked/i.test(line))).toEqual([]);
});
