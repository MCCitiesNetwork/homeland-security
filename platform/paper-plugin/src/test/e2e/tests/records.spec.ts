import { test, expect, describe } from '@plugwright/runner';
import { follow, labels, open, voidAbout } from '../lib/files.js';
import { chatLine, db, dbUntil, dbValue, grant, leaksInDialog, leaksSeen, revoke, settle, until, uuidOf, wait, watch } from '../lib/world.js';

/**
 * Wanted points: filed by form and by command, read on the record, voided, reviewed, reinstated
 * and deleted. Whatever a player typed is shown as they typed it and never as markup.
 */

/** The charges on one player's record whose reason contains {@code reason}. */
const chargesFor = (criminal: string, reason: string) => db(`SELECT newWantedLevel - previousWantedLevel, sentenceMinutes, fineCents, actorIdentifier, reason FROM WantedLevelHistory WHERE criminalUniqueIdentifier = '${criminal}' AND reason LIKE '%${reason}%' AND removesChangeUuid IS NULL`);
const levelAfter = (reason: string) => dbValue(`SELECT c.wantedLevel FROM CriminalRecord c JOIN WantedLevelHistory w ON w.criminalUniqueIdentifier = c.playerUniqueIdentifier WHERE w.reason LIKE '%${reason}%' LIMIT 1`);

test('an officer may give a wanted point at most the jail time the server allows, and staff with the admin tools any', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  const typed = { wanted_reason: 'Long sentence', wanted_victim: victim.username, wanted_jail_time: '99999d', wanted_fine: '0' };

  await grant(server, player.username, 'wanted.create');
  const refused = await follow(player, await open(player, `/hs wanted create ${crook.username}`), 'File Charges', typed);
  expect(refused.body[0]).toBe('✘ Jail time: write 30m for minutes, 2h for hours or 1d for days, or 0 for none. Longest allowed: 72h.');
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = 'Long sentence' AND criminalUniqueIdentifier = '${uuidOf(crook.bot)}'`)).toBe('0');
  const allowed = await follow(player, refused, 'File Charges', { ...typed, wanted_jail_time: '72h' });
  expect(allowed.body[0]).toMatch(/^✔ Filed 1 wanted point against /);

  // Staff with the admin tools are not held to it, as the admin commands are not.
  await grant(server, player.username, 'admin.tools');
  const filed = await follow(player, await open(player, `/hs wanted create ${crook.username}`), 'File Charges', typed);
  expect(filed.body[0]).toMatch(/^✔ Filed 1 wanted point against /);
  await revoke(server, player.username, 'wanted.create', 'admin.tools');
});

test('the charge form refuses each thing left out or mistyped, names the field, and keeps the form open', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  let form = await open(player, `/hs wanted create ${crook.username}`);
  expect(form.title).toBe(`RECORD ${crook.username} » File Charges`);
  expect(form.inputs).toEqual(['wanted_reason', 'wanted_victim', 'wanted_jail_time', 'wanted_fine']);
  expect(form.exit?.label).toBe('Cancel');

  const refusals: [Record<string, string>, RegExp][] = [
    [{}, /^✘ Reason: write what the charges are for\.$/],
    [{ wanted_reason: 'Theft' }, /^✘ Victim: write the name or UUID of a player\.$/],
    [{ wanted_reason: 'Theft', wanted_victim: 'nobody_by_this_name', wanted_jail_time: '5m', wanted_fine: '0' }, /^✘ Victim: no account is named nobody_by_this_name\.$/],
    [{ wanted_reason: 'Theft', wanted_victim: victim.username, wanted_jail_time: 'abc', wanted_fine: '0' }, /^✘ Jail time: write 30m for minutes, 2h for hours or 1d for days, or 0 for none\.$/],
    [{ wanted_reason: 'Theft', wanted_victim: victim.username, wanted_jail_time: '-5m', wanted_fine: '0' }, /^✘ Jail time:/],
    [{ wanted_reason: 'Theft', wanted_victim: victim.username, wanted_jail_time: '', wanted_fine: '0' }, /^✘ Jail time:/],
    [{ wanted_reason: 'Theft', wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '-5' }, /^✘ Fine: write a whole number of dollars from 0 to 1000000, such as 420\.$/],
    [{ wanted_reason: 'Theft', wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '1.50' }, /^✘ Fine:/],
    [{ wanted_reason: 'Theft', wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: 'lots' }, /^✘ Fine:/],
    [{ wanted_reason: 'Theft', wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '1000001' }, /^✘ Fine:/],
    [{ wanted_reason: 'Theft', wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '99999999999999999999' }, /^✘ Fine:/],
    [{ wanted_reason: '   ', wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '0' }, /^✘ Reason:/],
  ];
  for (const [typed, refusal] of refusals) {
    form = await follow(player, form, 'File Charges', typed);
    expect(form.title).toBe(`RECORD ${crook.username} » File Charges`);
    expect(form.body[0]).toMatch(refusal);
    expect(leaksInDialog(form)).toEqual([]);
  }
  expect(chargesFor(uuidOf(crook.bot), 'Theft')).toEqual([]);
});

test('a charge filed on the form is one wanted point with its time and fine, and lands on the player\'s file', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const form = await open(player, `/hs wanted create ${crook.username}`);
  const reason = `Armed robbery of ${victim.username}`;

  const file = await follow(player, form, 'File Charges', { wanted_reason: reason, wanted_victim: victim.username, wanted_jail_time: '2h', wanted_fine: '250' });

  expect(file.title).toBe(`PLAYER ${crook.username} » File`);
  // The test server has no Treasury, but fines are on: the fine is owed, and collected once Treasury runs.
  expect(file.body[0]).toBe(`✔ Filed 1 wanted point against ${crook.username}: 2h 0m 0s of jail time and a 250.00 fine. They are now at wanted level 1.`);
  expect(file.body).toContain('Wanted level: 1. Outstanding wanted points: 1');
  expect(labels(file)).toContain('Clear Wanted Points');
  const rows = await dbUntil('the stored charge', `SELECT newWantedLevel - previousWantedLevel, sentenceMinutes, fineCents, actorIdentifier FROM WantedLevelHistory WHERE reason = '${reason}'`, r => r.length === 1);
  // Who filed it is written by account, so a rename does not leave a stale name behind.
  expect(rows[0]).toEqual(['1', '120', '25000', uuidOf(player.bot)]);
  expect(dbValue(`SELECT victimUniqueIdentifier IS NOT NULL FROM WantedLevelHistory WHERE reason = '${reason}'`)).toBe('1');
});

test('markup typed into a reason is shown as it was typed, on every screen and in chat', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const seen = watch(player.bot);
  const typed = `<red>bold</red> <click:run_command:'/op ${crook.username}'>click</click> %player% <prefix> ${crook.username}`;
  const form = await open(player, `/hs wanted create ${crook.username}`);
  const file = await follow(player, form, 'File Charges', { wanted_reason: typed, wanted_victim: victim.username, wanted_jail_time: '10m', wanted_fine: '0' });
  expect(file.body[0]).toMatch(/^✔ Filed 1 wanted point against /);

  // In chat the line is what was typed, letter for letter: nothing was parsed, nothing substituted.
  expect(await chatLine(seen, /is now wanted at level 1 for/)).toContain(typed);
  const points = await follow(player, file, 'Wanted Points');
  expect(labels(points)[0]).toContain(typed);
  const point = await follow(player, points, labels(points)[0]);
  expect(point.body.join('\n')).toContain(`Reason: ${typed}`);
  expect(dbValue(`SELECT reason FROM WantedLevelHistory WHERE criminalUniqueIdentifier = '${uuidOf(crook.bot)}' AND reason LIKE '%click%'`)).toBe(typed);
  // And nobody was made an operator by reading it.
  expect(seen.chat.filter(line => /server operator/.test(line))).toEqual([]);
  // Off the wanted list again: the crawl of every screen reads this reason as markup left unrendered.
  await server.execute(`hs admin wanted ${crook.username} clear`);
});

describe.serial('a wanted point, voided and reviewed', () => {
  const names = { crook: '', reason: '', voidReason: '' };

  test('a wanted point shows what it is worth and who filed it', async ({ player, createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    const victim = await createPlayer({ as: 'victim' });
    names.crook = crook.username; names.reason = `Burglary at the home of ${victim.username}`;
    names.voidReason = `Filed against the wrong player ${crook.username}`;
    await player.makeOp();
    await wait(400);
    const form = await open(player, `/hs wanted create ${crook.username}`);
    const file = await follow(player, form, 'File Charges', { wanted_reason: names.reason, wanted_victim: victim.username, wanted_jail_time: '30m', wanted_fine: '100' });
    const points = await follow(player, file, 'Wanted Points');
    expect(labels(points)[0]).toBe(`${names.reason} +1 30m 0s`);
    const point = await follow(player, points, labels(points)[0]);

    expect(point.title).toBe(`RECORD ${crook.username} » Wanted Point`);
    const text = point.body.join('\n');
    for (const line of [`Reason: ${names.reason}`, 'Case: None (filed by hand)', 'Worth: +1 wanted', 'Jail time: 30m 0s', 'Fine: 100.00', `Victim: ${victim.username}`, 'Status: Outstanding', `By: ${player.username}`]) {
      expect(text).toContain(line);
    }
    expect(labels(point)).toEqual(['Audit Charge', 'Void Charge', 'Delete Charge']);
    expect(leaksInDialog(point)).toEqual([]);
  });

  test('voiding it needs a reason', async ({ player }) => {
    const voidsBefore = dbValue('SELECT COUNT(*) FROM RecordVoid');
    const points = await follow(player, await open(player, `/hs player ${names.crook}`), 'Wanted Points');
    const point = await follow(player, points, labels(points)[0]);
    const confirm = await follow(player, point, 'Void Charge');
    expect(confirm.title).toBe(`PLAYER ${names.crook} » Void charge`);
    expect(confirm.inputs).toEqual(['void_reason']);
    expect(confirm.exit?.label).toBe('Cancel');

    const refused = await follow(player, confirm, 'Void charge');
    expect(refused.body[0]).toBe('✘ A reason is required to void a charge.');
    const blank = await follow(player, refused, 'Void charge', { void_reason: '   ' });
    expect(blank.body[0]).toBe('✘ A reason is required to void a charge.');
    await settle();
    expect(dbValue('SELECT COUNT(*) FROM RecordVoid')).toBe(voidsBefore);
    expect(levelAfter(names.reason)).toBe('1');
  });

  test('voiding it takes the point off the record and keeps the void for review', async ({ player }) => {
    const points = await follow(player, await open(player, `/hs player ${names.crook}`), 'Wanted Points');
    const point = await follow(player, points, labels(points)[0]);
    const confirm = await follow(player, point, 'Void Charge');
    const after = await follow(player, confirm, 'Void charge', { void_reason: names.voidReason });

    expect(after.title).toBe(`RECORD ${names.crook} » Wanted Points`);
    expect(after.body[0]).toBe(`✔ Voided ${names.reason} on ${names.crook}. They are now at wanted level 0. The void is kept for review.`);
    expect(after.body).toContain('No outstanding wanted points');
    const voids = await dbUntil('the stored void', `SELECT voidKind, reason, recordsErased, reviewedAtEpochMs FROM RecordVoid WHERE reason = '${names.voidReason}'`, r => r.length === 1 && r[0][2] === '1');
    expect(voids[0]).toEqual(['CHARGE', names.voidReason, '1', 'NULL']);
    expect(dbValue(`SELECT COUNT(*) FROM RecordVoidCharge c JOIN RecordVoid v ON v.voidUuid = c.voidUuid WHERE v.reason = '${names.voidReason}' AND c.reason = '${names.reason}'`)).toBe('1');
  });

  test('the Voided list opens on it, and its screen says what the void took off', async ({ player }) => {
    const list = await open(player, '/hs voided');
    expect(list.title).toBe('VOIDED » Voided List');
    expect(list.body[0]).toMatch(/^Showing \d+ of \d+ voids?$/);
    const detail = (await voidAbout(player, names.crook))!;

    const text = detail.body.join('\n');
    expect(text).toContain(`Players: ${names.crook}`);
    expect(text).toContain(`Voided by ${player.username}`);
    expect(text).toContain(`Reason: ${names.voidReason}`);
    expect(text).toContain(`${names.crook}: 1 wanted point, 30m 0s, fine 100.00, for ${names.reason}`);
    expect(labels(detail)).toEqual(['Mark Upheld', 'Reinstate']);
    expect(leaksInDialog(detail)).toEqual([]);
  });

  test('marking it upheld ends the review, once', async ({ player }) => {
    const detail = (await voidAbout(player, names.crook))!;
    const upheld = await follow(player, detail, 'Mark Upheld');

    expect(labels(upheld)).not.toContain('Mark Upheld');
    await dbUntil('the review time', `SELECT reviewedAtEpochMs IS NOT NULL, reviewedByUniqueIdentifier IS NOT NULL FROM RecordVoid WHERE reason = '${names.voidReason}'`, r => r[0][0] === '1' && r[0][1] === '1');
    // It has left the list of voids still to review, which is what the list opens on.
    expect(await voidAbout(player, names.crook)).toBeNull();
  });
});

test('reinstating a void files the point again and removes the void', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const reason = `Fraud against ${victim.username}`;
  const file = await follow(player, await open(player, `/hs wanted create ${crook.username}`), 'File Charges', { wanted_reason: reason, wanted_victim: victim.username, wanted_jail_time: '15m', wanted_fine: '50' });
  const points = await follow(player, file, 'Wanted Points');
  const confirm = await follow(player, await follow(player, points, labels(points)[0]), 'Void Charge');
  await follow(player, confirm, 'Void charge', { void_reason: `Voided ${reason}` });
  await dbUntil('the void', `SELECT recordsErased FROM RecordVoid WHERE reason = 'Voided ${reason}'`, r => r.length === 1 && r[0][0] === '1');

  const detail = (await voidAbout(player, crook.username))!;
  const ask = await follow(player, detail, 'Reinstate');
  expect(ask.exit?.label).toBe('Cancel');
  await follow(player, ask, labels(ask)[0]);

  await dbUntil('the void gone', `SELECT COUNT(*) FROM RecordVoid WHERE reason = 'Voided ${reason}'`, r => r[0][0] === '0');
  const back = await follow(player, await open(player, `/hs player ${crook.username}`), 'Wanted Points');
  expect(labels(back)[0]).toMatch(new RegExp(`^${reason} \\+1 15m 0s$`));
  const point = await follow(player, back, labels(back)[0]);
  expect(point.body.join('\n')).toContain(`Victim: ${victim.username}`);
  expect(point.body.join('\n')).toContain('Fine: 50.00');
});

test('a charge filed by command follows the same rules as the form', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  const seen = watch(player.bot);

  player.chat(`/hs admin wanted ${crook.username} add 0 5 0 Nothing`);
  await chatLine(seen, /A charge needs at least 1 wanted point/);
  player.chat(`/hs admin wanted ${crook.username} add 1 -5 0 Nothing`);
  await chatLine(seen, /A charge can't take time off a sentence/);
  expect(chargesFor(uuidOf(crook.bot), 'Nothing')).toEqual([]);

  player.chat(`/hs admin wanted ${crook.username} add 3 45 1200 Cmd ${crook.username} robbery`);
  expect(await chatLine(seen, /'s wanted level went from 0 to 3\./)).toContain(crook.username);
  const rows = await dbUntil('the charge', `SELECT newWantedLevel - previousWantedLevel, sentenceMinutes, fineCents FROM WantedLevelHistory WHERE reason = 'Cmd ${crook.username} robbery'`, r => r.length === 1);
  expect(rows[0]).toEqual(['3', '45', '120000']);
  expect(leaksSeen(seen)).toEqual([]);
});

test('deleting a charge by command lists them, shows what it would erase, and only then deletes', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  const seen = watch(player.bot);
  const reason = `Del${crook.username}`;
  await server.execute(`hs admin wanted ${crook.username} add 2 10 0 ${reason}`);
  await dbUntil('the charge', `SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = '${reason}'`, r => r[0][0] === '1');

  player.chat(`/hs admin wanted ${crook.username} delete`);
  await chatLine(seen, /Charges on .* record, newest first/);
  expect(seen.chat.some(line => line.includes(reason) && line.includes('+2'))).toBe(true);

  player.chat(`/hs admin wanted ${crook.username} delete no_such_charge`);
  expect(await chatLine(seen, /has no charge called/)).toContain('no_such_charge');

  player.chat(`/hs admin wanted ${crook.username} delete ${reason}`);
  expect(await chatLine(seen, /This can't be undone/)).toContain(reason);
  await chatLine(seen, /run it again with confirm/);
  await wait(600);
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = '${reason}'`)).toBe('1');

  player.chat(`/hs admin wanted ${crook.username} delete confirm ${reason}`);
  expect(await chatLine(seen, /Deleted .* from .* record\. Wanted level went from 2 to 0/)).toContain(reason);
  await dbUntil('the charge gone', `SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = '${reason}'`, r => r[0][0] === '0');
  expect(leaksSeen(seen)).toEqual([]);
});

test('clearing a wanted level settles every charge and leaves the history', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  const seen = watch(player.bot);
  await server.execute(`hs admin wanted ${crook.username} add 2 10 0 First${crook.username}`);
  await server.execute(`hs admin wanted ${crook.username} add 1 10 0 Second${crook.username}`);
  await until('level 3', () => levelAfter(`First${crook.username}`) === '3');

  player.chat(`/hs admin wanted ${crook.username} clear`);
  expect(await chatLine(seen, /'s wanted level went from 3 to 0\./)).toContain(crook.username);
  await until('level 0', () => levelAfter(`First${crook.username}`) === '0');

  const points = await follow(player, await open(player, `/hs player ${crook.username}`), 'Wanted Points');
  expect(points.body).toContain('No outstanding wanted points');
  const past = await follow(player, points, /^Past Points/);
  // Both settled charges, and nothing else of theirs: a cleared point is a past one, not a new one.
  // The Track button names them too, and is not a point.
  expect(labels(past).filter(label => label.includes(crook.username) && !label.startsWith('Track')).map(label => label.split(' ')[0]).sort())
      .toEqual([`First${crook.username}`, `Second${crook.username}`]);
});

test('the Most Wanted board lists a wanted player with their level, and opens their file', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  await server.execute(`hs admin wanted ${crook.username} add 4 10 0 Board${crook.username}`);
  await until('level 4', () => levelAfter(`Board${crook.username}`) === '4');

  const board = await open(player, '/hs wanted');
  expect(board.title).toMatch(/^WANTED » Most Wanted \(\d+\)$/);
  const online = await follow(player, board, /^Online \(\d+\)$/);
  const row = labels(online).find(label => label.startsWith(crook.username))!;
  expect(row).toBe(`${crook.username} Wanted 4`);
  const file = await follow(player, online, row);
  expect(file.title).toBe(`PLAYER ${crook.username} » File`);
});
