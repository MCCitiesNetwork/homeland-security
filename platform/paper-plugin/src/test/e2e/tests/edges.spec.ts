import { test, expect } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { reportedMurder } from '../lib/cases.js';
import { forgetDialogs, nextDialog, press, pressAndFollow, sendClick } from '../lib/dialogs.js';
import type { Dialog, DialogButton } from '../lib/dialogs.js';
import { casesInFile, follow, labels, loaded, open, pageWith, voidAbout } from '../lib/files.js';
import { inJail } from '../lib/jail.js';
import { LOADING_TITLE } from '../lib/style.js';
import { casesAboutUntil, chatLine, db, dbUntil, dbValue, gather, hit, leaksInDialog, leaksSeen, settle, until, uuidOf, wait, watch } from '../lib/world.js';
import type { Seen } from '../lib/world.js';

/**
 * What goes wrong at the edges: a button pressed twice, two people acting on one thing, a click on
 * a screen that is out of date, a click the server never offered, and text typed to break things.
 * None of these may do the thing twice, do it for the wrong person, or throw.
 */

const button = (dialog: Dialog, label: string): DialogButton => dialog.buttons.find(b => b.label === label)!;

test('a button pressed twice in a row does its thing once', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const form = await open(player, `/hs wanted create ${crook.username}`);
  const typed = { wanted_reason: `Twice ${crook.username}`, wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '0' };

  await press(player.bot, button(form, 'File Charges'), typed);
  await press(player.bot, button(form, 'File Charges'), typed);
  await press(player.bot, button(form, 'File Charges'), typed);
  await settle();

  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = 'Twice ${crook.username}'`)).toBe('1');
  expect(dbValue(`SELECT c.wantedLevel FROM CriminalRecord c JOIN WantedLevelHistory w ON w.criminalUniqueIdentifier = c.playerUniqueIdentifier WHERE w.reason = 'Twice ${crook.username}'`)).toBe('1');
});

test('once one button of a screen has been pressed, its other buttons are spent', async ({ player }) => {
  await player.makeOp();
  await wait(400);
  const home = await open(player, '/hs');
  const status = await follow(player, home, 'My Status');
  expect(status.title).toMatch(/^MY STATUS/);

  // Home was left by a press. Its other buttons belong to a screen that is no longer shown.
  forgetDialogs(player.bot);
  const following = nextDialog(player.bot, 2000).then(dialog => dialog.title, () => 'nothing');
  await press(player.bot, button(home, 'Settings'));
  expect(await following).toBe('nothing');
});

test('two detectives who both press Claim on one case: one gets it, the other is told', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const second = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await second.makeOp();
  await wait(400);
  const confirms = [];
  for (const detective of [player, second]) {
    const unclaimed = await pageWith(detective, await follow(detective, await open(detective, '/cases'), /^Unclaimed/), `${victim.username} Murder`);
    confirms.push(await follow(detective, unclaimed, new RegExp(`^${victim.username} Murder`)));
  }
  const seen = [watch(player.bot), watch(second.bot)];

  await Promise.all([press(player.bot, button(confirms[0], 'Claim case')), press(second.bot, button(confirms[1], 'Claim case'))]);
  await dbUntil('one detective', `SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] !== '0');
  await settle();

  expect(dbValue(`SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('1');
  const claimed = seen.filter(s => s.dialogs.some(dialog => dialog.body[0] === '✔ You claimed this case.')).length;
  expect(claimed).toBe(1);
  // The one too late is told on the screen, never in chat: a dialog covers the chat box.
  const refused = seen.filter(s => s.dialogs.some(dialog => dialog.body.some(line => line.includes('Another detective already has this case.')))).length;
  expect(refused).toBe(1);
});

test('two staff who both void one wanted point: one void is kept, the other is told there is nothing left', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  const second = await createPlayer();
  await player.makeOp();
  await second.makeOp();
  await wait(400);
  const reason = `Both ${crook.username}`;
  await follow(player, await open(player, `/hs wanted create ${crook.username}`), 'File Charges', { wanted_reason: reason, wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '0' });
  const forms = [];
  for (const staff of [player, second]) {
    const points = await follow(staff, await open(staff, `/hs player ${crook.username}`), 'Wanted Points');
    forms.push(await follow(staff, await follow(staff, points, labels(points)[0]), 'Void Charge'));
  }
  const seen = [watch(player.bot), watch(second.bot)];

  await Promise.all([
    press(player.bot, button(forms[0], 'Void charge'), { void_reason: `First void ${crook.username}` }),
    press(second.bot, button(forms[1], 'Void charge'), { void_reason: `Second void ${crook.username}` }),
  ]);
  await settle();

  expect(dbValue(`SELECT COUNT(*) FROM RecordVoid WHERE reason LIKE '% void ${crook.username}'`)).toBe('1');
  expect(dbValue(`SELECT c.wantedLevel FROM CriminalRecord c WHERE c.playerUniqueIdentifier = (SELECT criminalUniqueIdentifier FROM RecordVoidCharge WHERE reason = '${reason}' LIMIT 1)`)).toBe('0');
  const told = seen.flatMap(s => s.dialogs.map(dialog => dialog.body[0] ?? ''));
  expect(told.filter(line => line.startsWith('✔ Voided')).length).toBe(1);
  expect(told.filter(line => line.startsWith('✘')).length).toBe(1);
});

test('nothing can be changed from a case file left open after the case was deleted', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await wait(400);
  const unclaimed = await pageWith(player, await follow(player, await open(player, '/cases'), /^Unclaimed/), `${victim.username} Murder`);
  const file = await follow(player, await follow(player, unclaimed, new RegExp(`^${victim.username} Murder`)), 'Claim case');
  expect(file.title).toBe(`CASE #${murder.reference} » Case file`);

  await server.execute(`hs admin investigation delete ${murder.reference} confirm`);
  await dbUntil('the case gone', `SELECT COUNT(*) FROM Investigation WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] === '0');
  await wait(500);

  // Void is the strongest thing the screen offers. It must not go through, whatever it shows first.
  const voidsBy = `SELECT COUNT(*) FROM RecordVoid WHERE voidedByUniqueIdentifier = '${uuidOf(player.bot)}'`;
  const voidsBefore = dbValue(voidsBy);
  forgetDialogs(player.bot);
  const following = nextDialog(player.bot, 4000).catch(() => null);
  await press(player.bot, button(file, 'Void case'));
  const shown = await following;
  // The screen asks whether it may still change the case before it offers the void, so no void
  // confirmation opens: the case file comes back with the line that says why.
  expect(shown).not.toBe(null);
  expect(shown!.inputs).not.toContain('void_reason');
  expect(shown!.body[0]).toBe('✘ That case changed while this screen was open. It is shown as it stands now.');
  await settle();
  expect(dbValue(voidsBy)).toBe(voidsBefore);
  expect(dbValue(`SELECT COUNT(*) FROM Investigation WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('0');
  expect(leaksInDialog(shown!)).toEqual([]);
});

test('a click the server never offered does nothing', async ({ player, createPlayer }) => {
  const other = await createPlayer();
  const seen = watch(player.bot);
  for (const id of ['homelandsecurity:click', 'minecraft:custom', 'paper:click_callback', 'x'.repeat(200)]) {
    sendClick(player.bot, id, {
      uuid: { type: 'string', value: '00000000-0000-0000-0000-000000000000' },
      target: { type: 'string', value: other.username },
    });
  }
  await wait(1500);
  expect(seen.dialogs.map(dialog => dialog.title)).toEqual([]);
  // Still connected, and still answered.
  const home = await open(player, '/hs');
  expect(home.title).toBe(`HOME » ${player.username}`);
});

test('text typed to break things is stored as typed and breaks nothing', async ({ player, server, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const hostile = [
    `'); DROP TABLE Investigation; -- ${crook.username}`,
    `\${jndi:ldap://x/a} %s %n {0} ${crook.username}`,
    `日本語 ÅÄÖ ${crook.username}`,
    `<newline><br>\\n line ${crook.username}`,
  ];
  const cases = dbValue('SELECT COUNT(*) FROM Investigation');
  for (const reason of hostile) {
    const form = await open(player, `/hs wanted create ${crook.username}`);
    const file = await follow(player, form, 'File Charges', { wanted_reason: reason, wanted_victim: victim.username, wanted_jail_time: '1m', wanted_fine: '0' });
    expect(file.body[0]).toMatch(/^✔ Filed 1 wanted point against /);
  }
  await settle();
  const stored = db(`SELECT reason FROM WantedLevelHistory WHERE reason LIKE '%${crook.username}' ORDER BY changedAtEpochMs`).map(row => row[0]);
  expect(stored.length).toBe(hostile.length);
  // The table is still there, and holds what it held: nothing typed ran as SQL.
  expect(dbValue('SELECT COUNT(*) FROM Investigation')).toBe(cases);
  const points = await follow(player, await open(player, `/hs player ${crook.username}`), 'Wanted Points');
  expect(labels(points).filter(label => label.includes(crook.username) && !label.startsWith('Track')).length).toBe(hostile.length);
  expect(points.title).toBe(`RECORD ${crook.username} » Wanted Points`);
  // Off the wanted list again: the crawl of every screen reads these reasons as markup left unrendered.
  await server.execute(`hs admin wanted ${crook.username} clear`);
});

test('the character that starts a colour code is dropped from what was typed', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const form = await open(player, `/hs wanted create ${crook.username}`);
  // The vanilla client refuses this character in a text box. A modified one sends it, and the
  // client would draw what follows it as a colour, or as scrambled text, on every screen.
  const file = await follow(player, form, 'File Charges', { wanted_reason: `\u00a74\u00a7lred \u00a7kmagic ${crook.username}`, wanted_victim: victim.username, wanted_jail_time: '1m', wanted_fine: '0' });
  expect(file.body[0]).toMatch(/^✔ Filed 1 wanted point against /);
  await settle();
  expect(dbValue(`SELECT reason FROM WantedLevelHistory WHERE reason LIKE '%magic ${crook.username}'`)).toBe(`4lred kmagic ${crook.username}`);
});

test('a reason longer than the box allows is cut to the box, never stored whole and never an error', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const long = `Long ${crook.username} ` + 'x'.repeat(5000);
  const form = await open(player, `/hs wanted create ${crook.username}`);
  forgetDialogs(player.bot);
  const following = nextDialog(player.bot, 5000).catch(() => null);
  await press(player.bot, button(form, 'File Charges'), { wanted_reason: long, wanted_victim: victim.username, wanted_jail_time: '1m', wanted_fine: '0' });
  const first = await following;
  const shown = first ? await loaded(player.bot, first) : null;
  await settle();

  const stored = db(`SELECT CHAR_LENGTH(reason) FROM WantedLevelHistory WHERE reason LIKE 'Long ${crook.username}%'`);
  // The box holds 128 characters. A modified client can send more; the server keeps what fits.
  expect(stored).toEqual([['128']]);
  // Filed, cut to the box: the form lands on the file with its green line.
  expect(shown).not.toBe(null);
  expect(shown!.body[0]).toMatch(/^✔ Filed 1 wanted point against /);
  expect(leaksInDialog(shown!)).toEqual([]);
  const home = await open(player, '/hs');
  expect(home.title).toBe(`HOME » ${player.username}`);
});

/** Types each command that takes a player's name, with this name. */
function typeEachWith(player: PlayerWrapper, name: string): void {
  [`/hs player ${name}`, `/hs record criminal ${name}`, `/hs sentence ${name}`, `/hs admin wanted ${name} add 1 1 0 x${player.username}`, `/hs admin release ${name}`]
    .forEach(command => player.chat(command));
}

test('commands given names that are no names are refused in chat', async ({ player }) => {
  await player.makeOp();
  await wait(400);
  const seen = watch(player.bot);
  // Not a short name or a bare UUID: on this offline-mode server every such name is an account.
  const odd = ['x'.repeat(60), '../../etc', '@a', '@e[type=player]', '*', "o'brien", '%s', 'no~such*name', '<red>name'];
  for (const name of odd) {
    typeEachWith(player, name);
    await wait(350);
  }
  await wait(3000);
  expect(seen.dialogs.filter(dialog => dialog.title !== LOADING_TITLE).map(dialog => dialog.title)).toEqual([]);
  expect(leaksSeen(seen).filter(leak => !leak.includes('<red>name'))).toEqual([]);
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = 'x${player.username}'`)).toBe('0');
});

test('two killings at one spot at one moment are two cases, each naming only its own killer', async ({ player, server, createPlayer }) => {
  const killerOne = await createPlayer();
  const victimOne = await createPlayer();
  const killerTwo = await createPlayer();
  const victimTwo = await createPlayer();
  await gather(server, [killerOne.username, victimOne.username, killerTwo.username, victimTwo.username]);

  await Promise.all([
    server.execute(`damage ${victimOne.username} 100 minecraft:player_attack by ${killerOne.username}`),
    server.execute(`damage ${victimTwo.username} 100 minecraft:player_attack by ${killerTwo.username}`),
  ]);
  await casesAboutUntil(victimOne.username, 1);
  await casesAboutUntil(victimTwo.username, 1);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, killerOne.username)).toEqual([`${victimOne.username} Murder Suspect`]);
  expect(await casesInFile(player, killerTwo.username)).toEqual([`${victimTwo.username} Murder Suspect`]);
});

test('a brawl of four where one dies names only those who hit the one who died', async ({ player, server, createPlayer }) => {
  const a = await createPlayer();
  const b = await createPlayer();
  const c = await createPlayer();
  const d = await createPlayer();
  await gather(server, [a.username, b.username, c.username, d.username]);

  // Everybody is in one fight. Only a hits the one who dies.
  await hit(server, c.username, d.username, 3);
  await hit(server, d.username, c.username, 3);
  await hit(server, b.username, c.username, 3);
  await hit(server, a.username, b.username, 20);
  await casesAboutUntil(b.username, 1);

  await player.makeOp();
  await wait(400);
  expect(await casesInFile(player, a.username)).toEqual([`${b.username} Murder Suspect`]);
  expect(await casesInFile(player, c.username)).toEqual([]);
  expect(await casesInFile(player, d.username)).toEqual([]);
});

// concurrency runs this test ten times at once, each with a bot of its own: ten players, not one.
test('ten players opening Home at once each get their own', { concurrency: 10 }, async ({ player }) => {
  const home = await open(player, '/hs');
  expect(home.title).toBe(`HOME » ${player.username}`);
  const status = await follow(player, home, 'My Status');
  expect(status.title).toBe(`MY STATUS » ${player.username}`);
});

// ---------------------------------------------------------------- two at once, and a quitter mid-flow

/** The first body line of every dialog a bot was shown: where a status line lands. */
const statusLines = (seen: Seen): string[] => seen.dialogs.map(dialog => dialog.body[0] ?? '');

test('of two detectives who press Claim on one emergency call, the loser is told on the calls list and chat stays quiet', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const second = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await second.makeOp();
  await wait(400);
  const confirms = [];
  for (const detective of [player, second]) {
    const calls = await pageWith(detective, await open(detective, '/hs calls'), victim.username);
    confirms.push(await follow(detective, calls, new RegExp(`^${victim.username}`)));
  }
  const seen = [watch(player.bot), watch(second.bot)];

  await Promise.all([press(player.bot, button(confirms[0], 'Claim case')), press(second.bot, button(confirms[1], 'Claim case'))]);
  await dbUntil('one detective', `SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows[0][0] !== '0');
  await settle();

  expect(dbValue(`SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('1');
  const lines = seen.flatMap(statusLines);
  expect(lines.filter(line => line.startsWith('✔ You claimed this case.'))).toHaveLength(1);
  expect(lines.filter(line => line === '✘ Another detective already has this case.')).toHaveLength(1);
  const loser = seen.find(s => statusLines(s).includes('✘ Another detective already has this case.'))!;
  expect(loser.dialogs.at(-1)!.title).toBe('CASES » Emergency calls');
  expect(seen.flatMap(s => s.chat).filter(line => /already has this case/.test(line))).toEqual([]);
});

test('two reviewers who both press Mark Upheld: the void is upheld once and the other is told another action is running', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  const second = await createPlayer();
  await player.makeOp();
  await second.makeOp();
  await wait(400);
  const reason = `Upheld ${crook.username}`;
  await follow(player, await open(player, `/hs wanted create ${crook.username}`), 'File Charges', { wanted_reason: reason, wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '0' });
  const points = await follow(player, await open(player, `/hs player ${crook.username}`), 'Wanted Points');
  await follow(player, await follow(player, await follow(player, points, labels(points)[0]), 'Void Charge'), 'Void charge', { void_reason: `Void of ${reason}` });
  await dbUntil('the records cleared', `SELECT recordsErased FROM RecordVoid WHERE reason = 'Void of ${reason}'`, rows => rows[0]?.[0] === '1');
  const reviews = [await reviewOf(player, crook.username), await reviewOf(second, crook.username)];
  const seen = [watch(player.bot), watch(second.bot)];

  await Promise.all([press(player.bot, button(reviews[0], 'Mark Upheld')), press(second.bot, button(reviews[1], 'Mark Upheld'))]);
  await dbUntil('the review time', `SELECT COUNT(*) FROM RecordVoid WHERE reason = 'Void of ${reason}' AND reviewedAtEpochMs IS NOT NULL`, rows => rows[0][0] === '1');
  await settle();

  const lines = seen.flatMap(statusLines);
  // Voider actions run one at a time: the reviewer who lost the race is told so, in red, on the list. One
  // pressed after the first finished is told the void is already upheld, so either line is the refusal.
  expect(lines.filter(line => line === '✘ Another void is still running. Try again when it finishes.' || line === '✘ That void is already upheld.')).toHaveLength(1);
  expect(lines.filter(line => line.startsWith('✘'))).toHaveLength(1);
  expect(lines.filter(line => /^✔ Marked .* upheld\.$/.test(line))).toHaveLength(1);
  expect(seen.flatMap(s => s.chat).filter(line => /void/i.test(line))).toEqual([]);
  // Tried again, there is nothing left to review: the void left the list.
  expect(await voidAbout(second, crook.username)).toBeNull();
});

test('two officers who file charges on one player at once: both are filed, both are told, and the wanted level adds up', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  const second = await createPlayer();
  await player.makeOp();
  await second.makeOp();
  await wait(400);
  const forms = [];
  for (const officer of [player, second]) forms.push(await open(officer, `/hs wanted create ${crook.username}`));
  const seen = [watch(player.bot), watch(second.bot)];
  const typed = (reason: string) => ({ wanted_reason: `${reason} ${crook.username}`, wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '0' });

  await Promise.all([
    press(player.bot, button(forms[0], 'File Charges'), typed('First')),
    press(second.bot, button(forms[1], 'File Charges'), typed('Second')),
  ]);
  await dbUntil('both charges', `SELECT COUNT(*) FROM WantedLevelHistory WHERE reason LIKE '% ${crook.username}'`, rows => rows[0][0] === '2');
  await settle();

  // A record that was only ever told of one charge would read 1 under a history of two.
  expect(dbValue(`SELECT wantedLevel FROM CriminalRecord WHERE playerUniqueIdentifier = '${uuidOf(crook.bot)}'`)).toBe('2');
  const lines = seen.flatMap(statusLines);
  expect(lines.filter(line => line.startsWith('✔ Filed 1 wanted point against '))).toHaveLength(2);
  expect(lines.filter(line => line.startsWith('✘'))).toEqual([]);
});

test('two staff who both send one player to jail at once: he is jailed once, and the other is told he is already serving', async ({ player, createPlayer }) => {
  const prisoner = await createPlayer();
  const second = await createPlayer();
  await player.makeOp();
  await second.makeOp();
  await wait(400);
  const forms = [];
  for (const staff of [player, second]) forms.push(await follow(staff, await open(staff, `/hs admin jail ${prisoner.username}`), 'e2ejail'));
  const seen = [watch(player.bot), watch(second.bot)];

  await Promise.all([
    press(player.bot, button(forms[0], 'Send to jail'), { jailing_reason: `First ${prisoner.username}`, jail_time: '10m' }),
    press(second.bot, button(forms[1], 'Send to jail'), { jailing_reason: `Second ${prisoner.username}`, jail_time: '10m' }),
  ]);
  await until(`${prisoner.username} in the jail`, () => inJail(prisoner.bot), undefined, 8000);
  await settle();

  expect(dbValue(`SELECT COUNT(*) FROM JailHistory WHERE eventType = 'JAIL' AND criminalUniqueIdentifier = '${uuidOf(prisoner.bot)}'`)).toBe('1');
  expect(dbValue(`SELECT COUNT(*) FROM JailHistory WHERE eventType = 'JAIL' AND serving = 1 AND criminalUniqueIdentifier = '${uuidOf(prisoner.bot)}'`)).toBe('1');
  const refused = seen.flatMap(s => s.dialogs).filter(dialog => dialog.body[0]?.startsWith('✘'));
  expect(refused).toHaveLength(1);
  expect(refused[0].body.join(' ')).toMatch(/already/i);
  expect(refused[0].title).toMatch(/^JAIL /);
});

test('staff whose jail form is open when the player quits are told he is offline, and nobody is jailed', async ({ player, createPlayer }) => {
  const prisoner = await createPlayer();
  await player.makeOp();
  await wait(400);
  const form = await follow(player, await open(player, `/hs admin jail ${prisoner.username}`), 'e2ejail');
  const name = prisoner.username;
  prisoner.bot.quit();
  await until(`${name} gone from the list`, () => !(name in player.bot.players), undefined, 8000);

  const shown = await pressAndFollow(player.bot, form, 'Send to jail', { jailing_reason: `Gone ${name}`, jail_time: '10m' });
  await settle();

  expect(shown.title).toMatch(/^JAIL /);
  expect(shown.body[0]).toBe(`✘ ${name} is offline.`);
  expect(shown.buttons.map(b => b.label)).toContain('Send to jail');
  expect(dbValue(`SELECT COUNT(*) FROM JailHistory WHERE reason = 'Gone ${name}'`)).toBe('0');
  expect(leaksInDialog(shown)).toEqual([]);
});

test('a duel screen left open when the challenger quits offers no Accept, says why, and starts nothing', async ({ player, server, createPlayer }) => {
  const challenger = await createPlayer();
  const name = challenger.username;
  const seen = watch(player.bot);
  await gather(server, [player.username, name]);
  challenger.chat(`/duel ${player.username}`);
  await chatLine(seen, /challenged you to a duel/);
  const screen = await open(player, `/duel view ${name}`);
  expect(screen.title).toBe(`DUEL ${name} » Challenge`);
  expect(labels(screen)).toEqual(['Accept']);
  expect(screen.exit?.label).toBe('Decline');

  challenger.bot.quit();
  await until(`${name} gone from the list`, () => !(name in player.bot.players), undefined, 8000);
  const after = await pressAndFollow(player.bot, screen, 'Accept');
  await settle();

  expect(after.title).toBe(`DUEL ${name} » Challenge`);
  expect(after.body[0]).toMatch(new RegExp(`^✘ .*(${name} is no longer online|The challenge from ${name} is no longer open)`));
  expect(labels(after)).toEqual([]);
  expect(after.exit?.label).toBe('Close');
  expect(seen.chat.filter(line => /has started/.test(line))).toEqual([]);
  expect(leaksInDialog(after)).toEqual([]);
});

test('a detective who quits with the claim screen open leaves the case for the next one to claim', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const leaver = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await leaver.makeOp();
  await wait(400);
  const confirm = await open(leaver, `/hs investigation open ${murder.reference}`);
  expect(labels(confirm)).toEqual(['Claim case']);
  leaver.bot.quit();
  await until('the leaver gone', () => !(leaver.username in player.bot.players), undefined, 8000);
  await wait(500);

  const file = await follow(player, await open(player, `/hs investigation open ${murder.reference}`), 'Claim case');

  expect(file.body[0]).toBe('✔ You claimed this case.');
  expect(dbValue(`SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`)).toBe('1');
  expect(dbValue(`SELECT COUNT(*) FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}' AND detectiveUniqueIdentifier = '${uuidOf(player.bot)}'`)).toBe('1');
});

test('a charge form given a time or a fine it cannot read comes back with everything as typed, and files nothing until it is fixed', async ({ player, createPlayer }) => {
  const crook = await createPlayer();
  const victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const reason = `Typos ${crook.username}`;
  const form = await open(player, `/hs wanted create ${crook.username}`);
  const typed = { wanted_reason: reason, wanted_victim: victim.username, wanted_jail_time: '5x', wanted_fine: '0' };

  const badTime = await follow(player, form, 'File Charges', typed);
  expect(badTime.body[0]).toMatch(/^✘ /);
  expect(initialsOf(badTime)).toMatchObject({ wanted_reason: reason, wanted_victim: victim.username, wanted_jail_time: '5x', wanted_fine: '0' });
  const badFine = await follow(player, badTime, 'File Charges', { ...typed, wanted_jail_time: '5m', wanted_fine: '12.50' });
  expect(badFine.body[0]).toMatch(/^✘ /);
  expect(initialsOf(badFine)).toMatchObject({ wanted_reason: reason, wanted_victim: victim.username, wanted_jail_time: '5m', wanted_fine: '12.50' });
  await settle();
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = '${reason}'`)).toBe('0');

  const filed = await follow(player, badFine, 'File Charges', { ...typed, wanted_jail_time: '5m', wanted_fine: '12' });
  expect(filed.body[0]).toMatch(/^✔ Filed 1 wanted point against /);
  await settle();
  expect(dbValue(`SELECT COUNT(*) FROM WantedLevelHistory WHERE reason = '${reason}'`)).toBe('1');
});

/** The review screen of the void about a player, or a failure that says what the Voided list showed instead. */
async function reviewOf(staff: PlayerWrapper, name: string): Promise<Dialog> {
  const found = await voidAbout(staff, name);
  if (found) return found;
  const list = await open(staff, '/hs voided');
  throw new Error(`no void about ${name} on the Voided list, which opened on: ${list.body.join(' / ')} | ${labels(list).join(' ; ')}`);
}

/** What each input of a dialog holds as it was drawn, by key. */
const initialsOf = (dialog: Dialog): Record<string, unknown> => Object.fromEntries(dialog.fields.map(f => [f.key, f.initial]));
