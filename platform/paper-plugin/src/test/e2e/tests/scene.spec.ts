import { test, expect, describe } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import type { Bot } from 'mineflayer';
import type { Block } from 'prismarine-block';
import type { Entity } from 'prismarine-entity';
import { Case, claim, clickCorpse, corpseSeenBy, goToScene, reportedMurder, statusUntil } from '../lib/cases.js';
import { forgetDialogs, nextDialog, press } from '../lib/dialogs.js';
import { follow, labels, open } from '../lib/files.js';
import { carrying, lookAtBlockToEast } from '../lib/jail.js';
import { chatLine, db, dbUntil, dbValue, leaksInDialog, leaksSeen, until, wait, watch } from '../lib/world.js';

/** The scanner the scene tests add, by where it stands: other specs may leave scanners of their own. */
const SCANNER_AT = 'xCoordinate = 9 AND yCoordinate = 99 AND zCoordinate = 8';

/**
 * A detective works a murder in the world: goes to the scene, searches the body, takes the
 * evidence to a scanner and solves the case. Each step moves the steps screen on, the action bar
 * says what is next, and the progress points add up.
 */

const steps = async (player: PlayerWrapper, murder: Case): Promise<string[]> => labels(await follow(player, await open(player, `/hs investigation ${murder.reference}`), 'My steps')).map(label => label.replace(/^\d+\/\d+ /, ''));
/** The scanner the detective stands beside: the block east of the one under their feet. */
const scannerBeside = (bot: Bot): Block => {
  const block = bot.blockAt(bot.entity.position.offset(1, -1, 0).floored());
  if (!block) throw new Error('there is no block beside the detective, where the scanner was put');
  return block;
};
const progress = (murder: Case) => Number(dbValue(`SELECT progress FROM InvestigationDetective WHERE investigationUniqueIdentifier = '${murder.id}'`));

describe.serial('a murder, worked at the scene', () => {
  let murder: Case;
  let corpse: Entity;
  const names = { killer: '', victim: '' };

  test('a detective far from the scene is pointed to it', async ({ player, server, createPlayer }) => {
    const killer = await createPlayer({ as: 'killer' });
    const victim = await createPlayer({ as: 'victim' });
    names.killer = killer.username; names.victim = victim.username;
    murder = await reportedMurder(server, killer, victim, [5, 100]);
    // Bare-handed throughout: an item picked up off the floor between the blows is a weapon, and
    // leaves a clue of its own.
    expect(killer.bot.inventory.items()).toEqual([]);
    await player.makeOp();
    await wait(400);
    await server.execute(`tp ${player.username} 45 100 45`);
    await wait(800);
    const seen = watch(player.bot);

    await claim(player, victim.username);

    await until('the way to the scene', () => seen.actionBars.some(line => /^Visit the Scene \| \d+m away/.test(line)), seen, 8000);
    expect(await steps(player, murder)).toEqual(['Visit the Scene In Progress', 'Search for Clues Locked', 'Analyze Evidence Locked', 'Solve the case! Locked']);
    expect(leaksSeen(seen)).toEqual([]);
  });

  test('arriving at the body finishes the visit and asks for the search', async ({ player, server }) => {
    const seen = watch(player.bot);
    await goToScene(server, player.username, murder);
    corpse = await corpseSeenBy(player.bot, murder.spot);

    await until('the call to search', () => seen.actionBars.some(line => /^Start the minigame! \| \d+m away \| \(Click the corpse\)/.test(line)), seen, 8000);
    expect(await steps(player, murder)).toEqual(['Visit the Scene Done', 'Search for Clues In Progress', 'Analyze Evidence Locked', 'Solve the case! Locked']);
    expect(progress(murder)).toBeGreaterThan(0);
  });

  test('clicking the body offers the search, and starting it begins the clock', async ({ player, server }) => {
    const seen = watch(player.bot);
    forgetDialogs(player.bot);
    const offered = nextDialog(player.bot, 5000);
    clickCorpse(player.bot, corpse);
    const search = await offered;
    expect(search.title).toBe(`CASE #${murder.reference} » Search the Body`);
    expect(labels(search)).toEqual(['Start Search']);
    expect(search.body.join(' ')).toContain(names.victim);
    expect(leaksInDialog(search)).toEqual([]);

    await press(player.bot, search.buttons[0]);
    await chatLine(seen, /The search has begun\./);
    await until('the clock', () => seen.actionBars.some(line => /^Time: \d\d:\d\d \| Clues: 0\/\d+/.test(line)), seen, 8000);
    expect((await server.execute('hs admin minigame list')).replace(/§./g, '')).toMatch(new RegExp(`${player.username} \\[RUNNING\\]`));
  });

  test('a player standing on the body is not hurt by the search', async ({ createPlayer }) => {
    const killer = await createPlayer({ as: 'killer' });
    await wait(2500);
    expect(killer.bot.health).toBe(20);
  });

  test('staff pause and resume the search, and the detective is shown both', async ({ player, server }) => {
    const seen = watch(player.bot);
    expect((await server.execute(`hs admin minigame pause ${player.username}`)).replace(/§./g, '')).toContain(`Paused the minigame for ${player.username}.`);
    await until('the paused line', () => seen.actionBars.some(line => line === 'INVESTIGATION PAUSED'), seen);
    expect((await server.execute('hs admin minigame list')).replace(/§./g, '')).toMatch(/\[PAUSED\]/);
    expect((await server.execute(`hs admin minigame pause ${player.username}`)).replace(/§./g, '')).toMatch(/isn't running|already/i);

    const before = seen.actionBars.length;
    expect((await server.execute(`hs admin minigame resume ${player.username}`)).replace(/§./g, '')).toContain(`Resumed the minigame for ${player.username}.`);
    await until('the clock again', () => seen.actionBars.slice(before).some(line => /^Time: \d\d:\d\d/.test(line)), seen);
  });

  test('a search that ends with every clue found marks the case searched and unlocks the analysis', async ({ player, server }) => {
    const seen = watch(player.bot);
    const before = progress(murder);

    await server.execute(`hs admin minigame win ${player.username}`);

    await chatLine(seen, /Every piece of evidence is secured\./);
    await statusUntil(murder.id, 'SEARCHED');
    await until('the next step on the action bar', () => seen.actionBars.some(line => /^Analyze Evidence \| 1 retrieved \| scanner/.test(line)), seen, 8000);
    expect(await steps(player, murder)).toEqual(['Visit the Scene Done', 'Search for Clues Done', 'Analyze Evidence In Progress', 'Solve the case! Locked']);
    // Ended by staff, the search earns the detective nothing: its points are for clues they brushed.
    expect(progress(murder)).toBe(before);
    expect((await server.execute('hs admin minigame list')).replace(/§./g, '')).toMatch(/No minigames are running/);
    // Ended by staff, the search still hands over what was buried: there is no playing it again.
    await until('the clue handed over', () => carrying(player.bot).length === 1);
    expect(leaksSeen(seen)).toEqual([]);
  });

  test('a scanner is added where staff are looking, once, and shows on the admin screen', async ({ player, server }) => {
    const bot = player.bot;
    const seen = watch(bot);
    await server.execute(`tp ${player.username} 8 100 8`);
    await wait(800);
    await lookAtBlockToEast(server, bot, player.username);

    player.chat('/hs admin scanner add');
    await chatLine(seen, /Scanner added at 9, 99, 8\./);
    player.chat('/hs admin scanner add');
    await chatLine(seen, /There's already a scanner there\./);
    expect(dbValue(`SELECT COUNT(*) FROM InvestigationScannerLocation WHERE ${SCANNER_AT}`)).toBe('1');
    await until('the scanner on the action bar', () => seen.actionBars.some(line => /scanner \d+m away/.test(line)), seen);

    const scanners = await follow(player, await follow(player, await open(player, '/hs'), 'Admin Tools'), /^Scanners \(1\)$/);
    expect(scanners.body[0]).toBe('Scanners: 1');
    expect(labels(scanners)).toContain('world 9, 99, 8');
  });

  test('a scanner used with nothing to analyse says so', async ({ player, server }) => {
    const bot = player.bot;
    await server.execute(`clear ${player.username}`);
    await until('empty hands', () => carrying(bot).length === 0);
    forgetDialogs(bot);
    const shown = nextDialog(bot, 5000);
    await bot.activateBlock(scannerBeside(bot));
    const scanner = await shown;
    expect(scanner.title).toBe('SCANNER » Evidence');
    expect(scanner.body).toContain('You are not carrying any evidence to analyse.');
    expect(labels(scanner)).toEqual([]);
  });

  test('the evidence is analysed at the scanner, used up, and the last step unlocks', async ({ player }) => {
    const bot = player.bot;
    const seen = watch(bot);
    const items = await follow(player, await follow(player, await open(player, `/hs investigation ${murder.reference}`), 'Case admin'), /^Item clues/);
    const given = await follow(player, items, 'Give Items');
    expect(given.body[0]).toBe('✔ Gave you 1 item clue.');
    await until('the clue in hand', () => carrying(bot).length === 1);
    await bot.equip(bot.inventory.items()[0], 'hand');
    const before = progress(murder);

    forgetDialogs(bot);
    const shown = nextDialog(bot, 5000);
    await bot.activateBlock(scannerBeside(bot));
    const scanner = await shown;
    expect(scanner.body.join(' ')).toContain(`Carrying 1 piece of evidence:\nChipped tooth from ${names.victim} Murder`);
    expect(labels(scanner)).toEqual(['Analyse All Evidence']);
    await press(bot, scanner.buttons[0]);

    await until('the analysis under way', () => seen.actionBars.some(line => /^Analysing 1 item\b/.test(line)), seen);
    await chatLine(seen, /You analysed 1 clue for .+ and earned \+\d+ progress\. 0 had already been analysed\./, 20000);
    await until('more progress', () => progress(murder) > before, seen);
    expect(carrying(bot)).toEqual([]);
    expect(await steps(player, murder)).toEqual(['Visit the Scene Done', 'Search for Clues Done', 'Analyze Evidence Done', 'Solve the case! In Progress']);
    const found = db(`SELECT c.discoveryType FROM InvestigationSessionClue c JOIN InvestigationProgressSession s ON s.sessionId = c.sessionId WHERE s.investigationId = '${murder.id}'`).map(row => row[0]);
    expect(found).toContain('BRUSHED');
    expect(found).toContain('SCANNED');
  });

  test('solving it from the case file closes it and charges the suspect', async ({ player }) => {
    const seen = watch(player.bot);
    const file = await open(player, `/hs investigation ${murder.reference}`);
    expect(labels(file)).toContain('Solve case');

    const after = await follow(player, file, 'Solve case');

    expect(after.title).toBe('CASES » Case board');
    expect(after.body[0]).toBe(`✔ You solved case #${murder.reference}.`);
    await statusUntil(murder.id, 'SOLVED');
    await dbUntil('the charge', `SELECT newWantedLevel - previousWantedLevel, actorIdentifier FROM WantedLevelHistory WHERE investigationUniqueIdentifier = '${murder.id}'`, rows => rows.length === 1);
    expect(await chatLine(seen, /is now wanted at level 1/)).toContain(names.killer);
    await chatLine(seen, /You were not paid for solving/);
    expect(leaksSeen(seen)).toEqual([]);
  });

  test('the scanner is removed where staff are looking', async ({ player, server }) => {
    const bot = player.bot;
    const seen = watch(bot);
    await lookAtBlockToEast(server, bot, player.username);
    player.chat('/hs admin scanner remove');
    await chatLine(seen, /Scanner removed at 9, 99, 8\./);
    expect(dbValue(`SELECT COUNT(*) FROM InvestigationScannerLocation WHERE ${SCANNER_AT}`)).toBe('0');
  });
});

test('a search that staff end as lost leaves the case open to search again', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await wait(400);
  await claim(player, victim.username);
  await goToScene(server, player.username, murder);
  const corpse = await corpseSeenBy(player.bot, murder.spot);
  const seen = watch(player.bot);
  forgetDialogs(player.bot);
  const offered = nextDialog(player.bot, 5000);
  clickCorpse(player.bot, corpse);
  await press(player.bot, (await offered).buttons[0]);
  await chatLine(seen, /The search has begun\./);

  await server.execute(`hs admin minigame lose ${player.username}`);
  await chatLine(seen, /An administrator forced a loss in your minigame\./);
  await wait(1500);

  expect(dbValue(`SELECT status FROM Investigation WHERE investigationUniqueIdentifier = '${murder.id}'`)).not.toBe('SEARCHED');
  expect((await server.execute('hs admin minigame list')).replace(/§./g, '')).toMatch(/No minigames are running/);
  expect(leaksSeen(seen)).toEqual([]);
});

test('somebody who is not the case\'s detective cannot start a search by clicking the body', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const passer = await createPlayer();
  const murder = await reportedMurder(server, killer, victim);
  await player.makeOp();
  await wait(400);
  await claim(player, victim.username);
  await goToScene(server, passer.username, murder);
  const corpse = await corpseSeenBy(passer.bot, murder.spot);
  const seen = watch(passer.bot);

  clickCorpse(passer.bot, corpse);
  await wait(2500);

  expect(seen.dialogs.filter(dialog => labels(dialog).includes('Start Search'))).toEqual([]);
  expect((await server.execute('hs admin minigame list')).replace(/§./g, '')).toMatch(/No minigames are running/);
});

test('a body nobody has reported is reported by whoever finds it, looks at it and calls it in', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  const v = watch(victim.bot);
  const { gather, hit } = await import('../lib/world.js');
  const at = await gather(server, [killer.username, victim.username]);
  await hit(server, killer.username, victim.username, 100);
  await chatLine(v, /You were killed/);
  const [x, y, z] = at.split(' ').map(Number);
  await server.execute(`tp ${player.username} ${x > 10 ? x - 2 : x + 2} ${y} ${z}`);
  await wait(1500);
  const bot = player.bot;
  const seen = watch(bot);
  const corpse = await corpseSeenBy(bot, at);

  // Looking away first: with no body in view there is nothing to report.
  await bot.lookAt(bot.entity.position.offset(5, 1.6, 0), true);
  player.chat('/911');
  await chatLine(seen, /You're not looking at a body/);

  await bot.lookAt(corpse.position.offset(0, 0.4, 0), true);
  await wait(300);
  player.chat('/911');
  expect(await chatLine(seen, /You reported .+'s corpse\. Detectives have been notified/)).toMatch(/Your reference is #[0-9A-F]{4}-[0-9A-F]{4}/);
  await dbUntil('the report', `SELECT status FROM Investigation WHERE titlePlainText LIKE '${victim.username} %'`, rows => rows[0]?.[0] === 'REPORTED');

  player.chat('/911');
  await chatLine(seen, /already been reported/);
});
