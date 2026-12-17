import type { PlayerWrapper } from '@plugwright/runner';
import { test, expect, describe } from '@plugwright/runner';
import { claim, statusUntil, type Case } from '../lib/cases.js';
import { give, idOf } from '../lib/combat.js';
import { blockAt, fill, roomyPoint } from '../lib/combat-hazards.js';
import { forgetDialogs, nextDialog, press } from '../lib/dialogs.js';
import { labels } from '../lib/files.js';
import { lookAtBlockToEast } from '../lib/jail.js';
import {
  type Block, brushedBy, brushFor, brushOut, buried, burstsSeen, cluesCarried, FULL_BRUSH_MS, isBlock, itemClueIdsOf, key, lastCount,
  eventually, letGo, progressOf, restoreSearchConfig, rightClickTop, searchesListed, setSearchConfig, standToBrush, startSearch, steps,
  twoKillerMurder,
} from '../lib/brushing.js';
import { caseAbout, referenceOf } from '../lib/cases.js';
import { chatLine, dbValue, gather, hit, leaksInDialog, leaksSeen, until, wait, watch, type Seen } from '../lib/world.js';

type Console = { execute(command: string): Promise<string> };

/**
 * The clue search played with a brush. A detective at the body starts the search, the server buries
 * each clue as a block of suspicious sand that every player is shown as the block it replaced, and
 * the detective brushes each one out: vanilla's brush, held on the block for ten strokes. Nothing
 * here ends a search with a staff command; staff commands only set a scene up or clear it away.
 *
 * Every murder here is two players' bare fists, so a case has two clues: a chipped tooth for each.
 */

const CLUES = 2;
const statusOf = (murder: Case) => dbValue(`SELECT status FROM Investigation WHERE investigationUniqueIdentifier = '${murder.id}'`);
/** How many of a case's item clues the progress tables say this detective brushed. */
const itemCluesBrushed = (murder: Case, detective: string) => {
  const items = new Set(itemClueIdsOf(murder));
  return brushedBy(murder, detective).filter(id => items.has(id)).length;
};
const recovered = (seen: Seen) => seen.chat.filter(line => /Recovered Chipped tooth\./.test(line)).length;

describe.serial('a detective brushes every clue out of the ground', () => {
  let murder: Case;
  let clues: Block[] = [];
  let seen: Seen;

  test('the search tells the detective where each clue is, as the block that was there before', async ({ player, server, createPlayer }) => {
    const a = await createPlayer({ as: 'a' }), b = await createPlayer({ as: 'b' }), victim = await createPlayer({ as: 'victim' });
    await player.makeOp();
    await wait(400);
    murder = await twoKillerMurder(server, a, b, victim);
    await claim(player, victim.username);
    seen = watch(player.bot);

    clues = await startSearch(server, player, murder, seen);

    expect(clues.length).toBe(CLUES);
    // Sand on the server, and to the detective the stone floor it was dug into.
    for (const clue of clues) expect(blockAt(player, clue.x, clue.y, clue.z)?.name).toBe('stone');
    await until('the clock and the count', () => lastCount(seen) === `0/${CLUES}`, seen);
  });

  test('a clue brushed to the end comes out into the detective\'s hands and is counted', async ({ player, server }) => {
    const bursts = burstsSeen(player.bot);
    const before = progressOf(murder, idOf(player));
    await give(server, player, 'minecraft:brush');

    await brushOut(server, player, clues[0]);

    await chatLine(seen, /Recovered Chipped tooth\./);
    await until('the clue picked up', () => cluesCarried(player.bot).length === 1, seen);
    expect(cluesCarried(player.bot).map(item => item.name)).toEqual(['quartz']);
    await until('the count on the action bar', () => lastCount(seen) === `1/${CLUES}`, seen);
    expect(bursts.seen).toEqual([key(clues[0])]);
    bursts.stop();
    // Out of the ground: the sand is gone and the floor is back as it was.
    expect(await buried(server, clues[0])).toBe(false);
    expect(await isBlock(server, clues[0], 'minecraft:stone')).toBe(true);
    expect(await buried(server, clues[1])).toBe(true);
    await until('the progress for it', () => progressOf(murder, idOf(player)) > before, seen);
    expect(itemCluesBrushed(murder, idOf(player))).toBe(1);
    expect(await searchesListed(server)).toMatch(new RegExp(`${player.username} \\[RUNNING\\]`));
  });

  test('brushing the last clue ends the search by itself and unlocks the analysis', async ({ player, server }) => {
    await brushOut(server, player, clues[1]);

    await chatLine(seen, /Every piece of evidence is secured\./);
    await statusUntil(murder.id, 'SEARCHED');
    await until('both clues carried', () => cluesCarried(player.bot).length === CLUES, seen);
    await until('the next step on the action bar', () => seen.actionBars.some(line => new RegExp(`^Analyze Evidence \\| ${CLUES} retrieved`).test(line)), seen, 8000);
    expect(await buried(server, clues[1])).toBe(false);
    expect(await searchesListed(server)).toMatch(/No minigames are running/);
    expect(itemCluesBrushed(murder, idOf(player))).toBe(CLUES);
    expect(await steps(player, murder)).toEqual(['Visit the Scene Done', 'Search for Clues Done', 'Analyze Evidence In Progress', 'Solve the case! Locked']);
  });

  test('the brushed evidence is analysed at a scanner and the last step unlocks', async ({ player, server, cleanup }) => {
    const bot = player.bot;
    const at = roomyPoint();
    await server.execute(`tp ${player.username} ${at.x + 0.5} 100 ${at.z + 0.5}`);
    await wait(900);
    const look = () => lookAtBlockToEast(server, bot, player.username);
    await look();
    // Staff put a scanner down. That is the one staff command here, and it ends nothing.
    player.chat('/hs admin scanner add');
    await chatLine(seen, new RegExp(`Scanner added at ${at.x + 1}, 99, ${at.z}\\.`));
    cleanup(async () => {
      await look();
      player.chat('/hs admin scanner remove');
      await wait(800);
    });
    const before = progressOf(murder, idOf(player));
    await bot.equip(cluesCarried(bot)[0], 'hand');

    forgetDialogs(bot);
    const shown = nextDialog(bot, 5000);
    const scannerBlock = bot.blockAt(bot.entity.position.offset(1, -1, 0).floored());
    if (!scannerBlock) throw new Error('the scanner block is not loaded');
    await bot.activateBlock(scannerBlock);
    const scanner = await shown;
    expect(scanner.body.join(' ')).toContain(`Carrying ${CLUES} pieces of evidence`);
    expect(labels(scanner)).toEqual(['Analyse All Evidence']);
    expect(leaksInDialog(scanner)).toEqual([]);
    await press(bot, scanner.buttons[0]);

    await chatLine(seen, new RegExp(`You analysed ${CLUES} clues? for #[0-9A-F]{4}-[0-9A-F]{4} and earned \\+\\d+ progress\\. 0 had already been analysed\\.`), 20000);
    await until('more progress', () => progressOf(murder, idOf(player)) > before, seen);
    expect(cluesCarried(bot)).toEqual([]);
    expect(await steps(player, murder)).toEqual(['Visit the Scene Done', 'Search for Clues Done', 'Analyze Evidence Done', 'Solve the case! In Progress']);
  });

  test('nothing the detective was shown leaks', async () => {
    expect(leaksSeen(seen)).toEqual([]);
  });
});

describe.serial('brushing that comes to nothing', () => {
  let murder: Case;
  let clues: Block[] = [];
  let seen: Seen;

  /** Right-clicks a clue's top with whatever is in hand, holds for as long as a whole brushing, and lets go. */
  async function hold(player: PlayerWrapper, server: Console, clue: Block, ms = FULL_BRUSH_MS) {
    await standToBrush(server, player, clue);
    rightClickTop(player, clue);
    await wait(ms);
    letGo(player);
    await wait(1500);
  }

  test('a right-click with an empty hand brushes nothing', async ({ player, server, createPlayer }) => {
    const a = await createPlayer({ as: 'a' }), b = await createPlayer({ as: 'b' }), victim = await createPlayer({ as: 'victim' });
    await player.makeOp();
    await wait(400);
    murder = await twoKillerMurder(server, a, b, victim);
    await claim(player, victim.username);
    seen = watch(player.bot);
    clues = await startSearch(server, player, murder, seen);
    await server.execute(`item replace entity ${player.username} weapon.mainhand with minecraft:air`);
    const before = progressOf(murder, idOf(player));
    const bursts = burstsSeen(player.bot);

    await hold(player, server, clues[0]);

    expect(await buried(server, clues[0])).toBe(true);
    expect(bursts.seen).toEqual([]);
    expect(lastCount(seen)).toBe(`0/${CLUES}`);
    expect(progressOf(murder, idOf(player))).toBe(before);
    expect(itemCluesBrushed(murder, idOf(player))).toBe(0);
    bursts.stop();
  });

  test('a right-click with a stick brushes nothing', async ({ player, server }) => {
    await give(server, player, 'minecraft:stick');
    const before = progressOf(murder, idOf(player));

    await hold(player, server, clues[0]);

    expect(await buried(server, clues[0])).toBe(true);
    expect(lastCount(seen)).toBe(`0/${CLUES}`);
    expect(cluesCarried(player.bot).map(item => item.name)).toEqual(['stick']);
    expect(progressOf(murder, idOf(player))).toBe(before);
  });

  test('letting go of the brush halfway leaves the clue in the ground and the count where it was', async ({ player, server }) => {
    await give(server, player, 'minecraft:brush');
    const bursts = burstsSeen(player.bot);

    // Three strokes of the ten.
    await hold(player, server, clues[0], 1800);

    expect(await buried(server, clues[0])).toBe(true);
    expect(bursts.seen).toEqual([]);
    expect(lastCount(seen)).toBe(`0/${CLUES}`);
    expect(recovered(seen)).toBe(0);
    expect(cluesCarried(player.bot)).toEqual([]);
    bursts.stop();
  });

  test('a clue let go of halfway can still be brushed out afterwards', async ({ player, server }) => {
    await brushOut(server, player, clues[0]);

    await chatLine(seen, /Recovered Chipped tooth\./);
    await until('the count on the action bar', () => lastCount(seen) === `1/${CLUES}`, seen);
    expect(await buried(server, clues[0])).toBe(false);
    expect(leaksSeen(seen)).toEqual([]);
  });

  test('a search ended by staff takes the clue back and puts the floor back', async ({ player, server }) => {
    await until('the clue picked up', () => cluesCarried(player.bot).length === 1, seen);
    await server.execute(`hs admin minigame cancel ${player.username}`);
    await until('the clue taken back', () => cluesCarried(player.bot).length === 0, seen);

    expect(await buried(server, clues[1])).toBe(false);
    expect(await isBlock(server, clues[1], 'minecraft:stone')).toBe(true);
    expect(statusOf(murder)).toBe('OPEN');
  });
});

test('somebody who is not on the case is told nothing while brushing at its scene', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), victim = await createPlayer(), passer = await createPlayer();
  await player.makeOp();
  await wait(400);
  const murder = await twoKillerMurder(server, a, b, victim);
  await claim(player, victim.username);
  const seen = watch(player.bot);
  const clues = await startSearch(server, player, murder, seen);
  const heard = watch(passer.bot);
  await give(server, passer, 'minecraft:brush');

  await brushFor(server, passer, clues[0], FULL_BRUSH_MS);
  await wait(1000);

  expect(heard.chat.filter(line => /POLICE|clue|search|evidence/i.test(line))).toEqual([]);
  expect(heard.actionBars.filter(line => line !== '')).toEqual([]);
  expect(progressOf(murder, idOf(passer))).toBe(0);
  expect(itemCluesBrushed(murder, idOf(passer))).toBe(0);
  await server.execute(`hs admin minigame cancel ${player.username}`);
});

test('a clue the scene has nowhere to bury is handed straight to the detective', async ({ player, server, createPlayer, cleanup }) => {
  const a = await createPlayer(), b = await createPlayer(), victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  // The victim dies in a glass shaft on a slab: no floor a clue may go in can be walked to from there.
  const p = roomyPoint();
  cleanup(async () => {
    await fill(server, p.x - 1, 100, p.z - 1, p.x + 1, 102, p.z + 1, 'minecraft:air');
    await fill(server, p.x - 1, 99, p.z - 1, p.x + 1, 99, p.z + 1, 'minecraft:stone');
  });
  await fill(server, p.x - 1, 99, p.z - 1, p.x + 1, 102, p.z + 1, 'minecraft:glass');
  await fill(server, p.x, 100, p.z, p.x, 102, p.z, 'minecraft:air');
  await server.execute(`setblock ${p.x} 99 ${p.z} minecraft:stone_slab`);
  const v = watch(victim.bot);
  await gather(server, [a.username, b.username], `${p.x + 3} 100 ${p.z}`);
  await server.execute(`gamemode survival ${victim.username}`);
  await server.execute(`tp ${victim.username} ${p.x + 0.5} 99.5 ${p.z + 0.5}`);
  await wait(800);
  await hit(server, a.username, victim.username, 10);
  await hit(server, b.username, victim.username, 10);
  await chatLine(v, /You were killed/);
  await wait(700);
  victim.chat('/911');
  await chatLine(v, /You reported .+'s corpse\. Detectives have been notified/);
  const { id } = await caseAbout(victim.username);
  const murder: Case = { reference: referenceOf(id), id, victim: victim.username, killer: b.username, spot: `${p.x} 100 ${p.z}` };
  await claim(player, victim.username);
  const seen = watch(player.bot);

  const clues = await startSearch(server, player, murder, seen);

  expect(clues).toEqual([]);
  await chatLine(seen, new RegExp(`${CLUES} clues out of reach went straight to your inventory\\.`));
  await until('the clues in hand', () => cluesCarried(player.bot).length === CLUES, seen);
  await chatLine(seen, /Every piece of evidence is secured\./);
  await statusUntil(murder.id, 'SEARCHED');
  expect(recovered(seen)).toBe(CLUES);
  await until('the progress for them', () => itemCluesBrushed(murder, idOf(player)) === CLUES, seen);
  expect(leaksSeen(seen)).toEqual([]);
});

describe.serial('a search that runs out of time, and the search after it', () => {
  let murder: Case;
  let clues: Block[] = [];
  let seen: Seen;

  test('a detective claims a murder to search', async ({ player, server, createPlayer }) => {
    const a = await createPlayer({ as: 'a' }), b = await createPlayer({ as: 'b' }), victim = await createPlayer({ as: 'victim' });
    await player.makeOp();
    await wait(400);
    murder = await twoKillerMurder(server, a, b, victim);
    await claim(player, victim.username);
    expect(statusOf(murder)).toBe('OPEN');
  });

  test('a search that runs out of time sends the case cold and takes back what was found', async ({ player, server }) => {
    const original = await setSearchConfig(server, { 'duration-seconds': '17' });
    try {
      seen = watch(player.bot);
      clues = await startSearch(server, player, murder, seen);
      await give(server, player, 'minecraft:brush');
      await brushOut(server, player, clues[0]);
      await until('the clue picked up', () => cluesCarried(player.bot).length === 1, seen);

      await chatLine(seen, /Search failed\. Time expired and the evidence you had gathered is lost\./, 16000);
    } finally {
      await restoreSearchConfig(server, original);
    }

    await statusUntil(murder.id, 'COLD');
    await chatLine(seen, /Murder has gone cold: clue search timed out/);
    expect(cluesCarried(player.bot)).toEqual([]);
    expect(await buried(server, clues[1])).toBe(false);
    expect(await isBlock(server, clues[1], 'minecraft:stone')).toBe(true);
    expect(await searchesListed(server)).toMatch(/No minigames are running/);
    expect(itemCluesBrushed(murder, idOf(player))).toBe(0);
  });

  test('a cold case staff open again is searched from the start', async ({ player, server }) => {
    expect((await server.execute(`hs admin investigation status ${murder.reference} OPEN`)).replace(/§./g, '')).toContain(`Case #${murder.reference} is now Open.`);
    // Back into the scene from outside it, which is when a body is shown.
    await server.execute(`tp ${player.username} 45 100 45`);
    await wait(1500);
    const again = watch(player.bot);

    const second = await startSearch(server, player, murder, again);

    // Buried afresh: the scene that went cold was put away, and the new one plans its own spots.
    expect(second.length).toBe(CLUES);
    await until('a count from nothing', () => lastCount(again) === `0/${CLUES}`, again);
    for (const clue of second) await brushOut(server, player, clue);
    await chatLine(again, /Every piece of evidence is secured\./);
    await statusUntil(murder.id, 'SEARCHED');
    await until('both clues carried', () => cluesCarried(player.bot).length === CLUES, again);
    await wait(1500);
    expect(leaksSeen(again)).toEqual([]);
  });
});

describe.serial('a detective who logs out mid-search', () => {
  let murder: Case;
  let clues: Block[] = [];
  let name = '';

  test('logging out ends the search, puts the floor back and leaves the case open', async ({ server, createPlayer }) => {
    const a = await createPlayer({ as: 'a' }), b = await createPlayer({ as: 'b' }), victim = await createPlayer({ as: 'victim' });
    const detective = await createPlayer();
    await detective.makeOp();
    await wait(400);
    murder = await twoKillerMurder(server, a, b, victim);
    await claim(detective, victim.username);
    const seen = watch(detective.bot);
    clues = await startSearch(server, detective, murder, seen);
    await give(server, detective, 'minecraft:brush');
    await brushOut(server, detective, clues[0]);
    await until('the clue picked up', () => cluesCarried(detective.bot).length === 1, seen);
    name = detective.username;

    detective.bot.quit();

    await eventually('the search over', async () => /No minigames are running/.test(await searchesListed(server)));
    expect(await buried(server, clues[1])).toBe(false);
    expect(await isBlock(server, clues[1], 'minecraft:stone')).toBe(true);
    expect(statusOf(murder)).toBe('OPEN');
  });

  test('back online, the clue they brushed is gone and the search starts over', async ({ server, createPlayer }) => {
    const detective = await createPlayer({ username: name });
    await wait(1500);
    expect(cluesCarried(detective.bot)).toEqual([]);
    const seen = watch(detective.bot);

    const again = await startSearch(server, detective, murder, seen);

    expect(again.map(key).sort()).toEqual(clues.map(key).sort());
    await until('a count from nothing', () => lastCount(seen) === `0/${CLUES}`, seen);
    await server.execute(`hs admin minigame cancel ${name}`);
  });
});

test('walking far from the scene mid-search leaves the search running and the clues in the ground', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const murder = await twoKillerMurder(server, a, b, victim);
  await claim(player, victim.username);
  const seen = watch(player.bot);
  const clues = await startSearch(server, player, murder, seen);

  await server.execute(`tp ${player.username} 45 100 45`);
  await wait(4000);

  expect(await searchesListed(server)).toMatch(new RegExp(`${player.username} \\[RUNNING\\]`));
  for (const clue of clues) expect(await buried(server, clue)).toBe(true);
  const time = () => [...seen.actionBars].reverse().map(line => /^Time: (\d\d):(\d\d)/.exec(line)).find(Boolean);
  const away = time()!;
  await wait(2200);
  expect(Number(time()![1]) * 60 + Number(time()![2])).toBeLessThan(Number(away[1]) * 60 + Number(away[2]));

  // And back to brush one out.
  await give(server, player, 'minecraft:brush');
  await brushOut(server, player, clues[0]);
  await until('the count on the action bar', () => lastCount(seen) === `1/${CLUES}`, seen);
  await server.execute(`hs admin minigame cancel ${player.username}`);
});

test('another detective on the case cannot brush out the clue the searcher is looking for', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), victim = await createPlayer(), partner = await createPlayer();
  await player.makeOp();
  await partner.makeOp();
  await wait(400);
  const murder = await twoKillerMurder(server, a, b, victim);
  await claim(player, victim.username);
  await server.execute(`hs admin investigation detective ${murder.reference} add ${partner.username}`);
  const seen = watch(player.bot);
  const clues = await startSearch(server, player, murder, seen);
  await give(server, partner, 'minecraft:brush');
  await give(server, player, 'minecraft:brush');

  await brushFor(server, partner, clues[0], FULL_BRUSH_MS);
  await wait(1000);
  expect(await buried(server, clues[0])).toBe(true);
  expect(cluesCarried(partner.bot)).toEqual([]);

  // Still there for the one searching.
  await brushOut(server, player, clues[0]);
  await chatLine(seen, /Recovered Chipped tooth\./);
  await until('the clue picked up', () => cluesCarried(player.bot).length === 1, seen);
  await server.execute(`hs admin minigame cancel ${player.username}`);
});
