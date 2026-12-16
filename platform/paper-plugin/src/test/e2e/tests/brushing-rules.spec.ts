import { test, expect } from '@plugwright/runner';
import { claim, clickCorpse, corpseSeenBy, goToScene, reportedMurder, statusUntil, type Case } from '../lib/cases.js';
import { give, idOf } from '../lib/combat.js';
import { blockAt } from '../lib/combat-hazards.js';
import { forgetDialogs, nextDialog } from '../lib/dialogs.js';
import {
  brushedBy, brushFor, brushOut, buried, buriedAmong, cluesCarried, FULL_BRUSH_MS, itemClueIdsOf, lastCount, letGo, progressOf,
  rightClickTop, searchesListed, standToBrush, startSearch, twoKillerMurder,
} from '../lib/brushing.js';
import type { PlayerWrapper } from '@plugwright/runner';
import { chatLine, until, wait, watch } from '../lib/world.js';
import type { Seen } from '../lib/world.js';

/**
 * Rules of the clue search that a real brush showed the plugin had wrong, fixed since. Letting go
 * halfway paid for the clue; anybody could brush a detective's clue out and keep it, or dig it up
 * with a pickaxe; a second detective could start a second search of the case; and the last clue's
 * line came after the search had ended, with its clock back on the action bar.
 */

const CLUES = 2;
const itemCluesBrushed = (murder: Case, detective: string) => {
  const items = new Set(itemClueIdsOf(murder));
  return brushedBy(murder, detective).filter(id => items.has(id)).length;
};

test('letting go of the brush halfway pays nothing for the clue', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const murder = await twoKillerMurder(server, a, b, victim);
  await claim(player, victim.username);
  const seen = watch(player.bot);
  const clues = await startSearch(server, player, murder, seen);
  await give(server, player, 'minecraft:brush');
  await wait(1500);
  const before = progressOf(murder, idOf(player));

  // Three strokes of the ten, and let go.
  await standToBrush(server, player, clues[0]);
  rightClickTop(player, clues[0]);
  await wait(1800);
  letGo(player);
  await wait(2000);

  try {
    expect(await buried(server, clues[0])).toBe(true);
    expect(itemCluesBrushed(murder, idOf(player))).toBe(0);
    expect(progressOf(murder, idOf(player))).toBe(before);
  } finally {
    await server.execute(`hs admin minigame cancel ${player.username}`);
  }
});

test('somebody who is not on the case cannot brush its clue out of the ground', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), victim = await createPlayer(), passer = await createPlayer();
  await player.makeOp();
  await wait(400);
  const murder = await twoKillerMurder(server, a, b, victim);
  await claim(player, victim.username);
  const seen = watch(player.bot);
  const clues = await startSearch(server, player, murder, seen);
  await wait(1500);
  const before = progressOf(murder, idOf(player));
  await give(server, passer, 'minecraft:brush');

  await brushFor(server, passer, clues[0], FULL_BRUSH_MS);
  await wait(1500);

  try {
    // The evidence stays in the ground for the detective, and nobody else walks off with it.
    expect(await buried(server, clues[0])).toBe(true);
    expect(cluesCarried(passer.bot)).toEqual([]);
    // Nor is the detective told they recovered a clue they do not have, or paid for it.
    expect(seen.chat.filter(line => /Recovered/.test(line))).toEqual([]);
    expect(lastCount(seen)).toBe(`0/${CLUES}`);
    expect(progressOf(murder, idOf(player))).toBe(before);
  } finally {
    await server.execute(`hs admin minigame cancel ${player.username}`);
  }
});

test('a clue cannot be dug out of the ground with a pickaxe and lost', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), victim = await createPlayer(), digger = await createPlayer();
  await player.makeOp();
  await wait(400);
  const murder = await twoKillerMurder(server, a, b, victim);
  await claim(player, victim.username);
  const seen = watch(player.bot);
  const clues = await startSearch(server, player, murder, seen);
  await give(server, digger, 'minecraft:diamond_pickaxe');
  await server.execute(`gamemode survival ${digger.username}`);
  await standToBrush(server, digger, clues[0]);

  const block = blockAt(digger, clues[0].x, clues[0].y, clues[0].z);
  // In reach, so a dig that comes to nothing was refused by the server and not never sent.
  expect(digger.bot.canDigBlock(block)).toBe(true);
  // How the bot's dig ends is the client's business and not asserted; what the server did is, from the block the bot sees
  // and from the world.
  await digger.bot.dig(block, true).catch(() => undefined);
  await wait(1000);
  expect(blockAt(digger, clues[0].x, clues[0].y, clues[0].z)?.name).toBe(block.name);

  try {
    expect(await buried(server, clues[0])).toBe(true);
  } finally {
    await server.execute(`hs admin minigame cancel ${player.username}`);
  }
});

test('a second detective on the case cannot start another search of it while one is running', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), victim = await createPlayer(), partner = await createPlayer();
  await player.makeOp();
  await partner.makeOp();
  await wait(400);
  const murder = await twoKillerMurder(server, a, b, victim);
  await claim(player, victim.username);
  await server.execute(`hs admin investigation detective ${murder.reference} add ${partner.username}`);
  const seen = watch(player.bot);
  await startSearch(server, player, murder, seen);

  await goToScene(server, partner.username, murder);
  const corpse = await corpseSeenBy(partner.bot, murder.spot);
  forgetDialogs(partner.bot);
  const offered = nextDialog(partner.bot, 5000);
  clickCorpse(partner.bot, corpse);
  const search = await offered;
  // Told who is searching, and offered no second search to start.
  expect(search.body[0]).toBe(`✘ ${player.username} is already searching this case.`);
  expect(search.buttons.map(button => button.label)).toEqual([]);
  await wait(1500);

  try {
    expect((await searchesListed(server)).match(/\[RUNNING\]/g)?.length).toBe(1);
  } finally {
    await server.execute(`hs admin minigame cancel ${player.username}`);
    await server.execute(`hs admin minigame cancel ${partner.username}`);
  }
});

test('the last clue found leaves no search clock on the action bar, and is told before the search ends', async ({ player, server, createPlayer }) => {
  const killer = await createPlayer(), victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const murder = await reportedMurder(server, killer, victim);
  await claim(player, victim.username);
  const seen = watch(player.bot);
  const clues = await startSearch(server, player, murder, seen);
  await give(server, player, 'minecraft:brush');

  await brushFor(server, player, clues[0], FULL_BRUSH_MS);
  await statusUntil(murder.id, 'SEARCHED');
  await chatLine(seen, /Every piece of evidence is secured\./);
  // The announcement runs two seconds; whatever it leaves behind is on screen by then.
  await wait(3000);

  const recovered = seen.chat.findIndex(line => /Recovered Chipped tooth\./.test(line));
  const secured = seen.chat.findIndex(line => /Every piece of evidence is secured\./.test(line));
  const ended = seen.actionBars.findIndex(line => /^Analyze Evidence/.test(line));
  expect({
    recoveredBeforeSecured: recovered >= 0 && recovered < secured,
    clockAfterTheEnd: seen.actionBars.slice(ended).filter(line => /^Time: /.test(line)),
  }).toEqual({ recoveredBeforeSecured: true, clockAfterTheEnd: [] });
});

/** Staff pause a search and resume it, and the detective's action bar says each. */
async function pausedAndResumed(server: { execute(command: string): Promise<string> }, detective: PlayerWrapper, seen: Seen): Promise<void> {
  await server.execute(`hs admin minigame pause ${detective.username}`);
  await until('the paused line', () => seen.actionBars.at(-1) === 'INVESTIGATION PAUSED', seen);
  const before = seen.actionBars.length;
  await server.execute(`hs admin minigame resume ${detective.username}`);
  await until('the clock again', () => seen.actionBars.slice(before).some(line => /^Time: \d\d:\d\d/.test(line)), seen);
}

test('a search that staff pause and resume says so to the detective every time, and a brush held while paused finds nothing', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const murder = await twoKillerMurder(server, a, b, victim);
  await claim(player, victim.username);
  const seen = watch(player.bot);
  const clues = await startSearch(server, player, murder, seen);
  await give(server, player, 'minecraft:brush');

  try {
    await pausedAndResumed(server, player, seen);
    await pausedAndResumed(server, player, seen);
    await server.execute(`hs admin minigame pause ${player.username}`);
    await until('the paused line', () => seen.actionBars.at(-1) === 'INVESTIGATION PAUSED', seen);
    await brushFor(server, player, clues[0], FULL_BRUSH_MS);
    expect(await buried(server, clues[0])).toBe(true);
    expect(lastCount(seen)).toBe(`0/${CLUES}`);
  } finally {
    await server.execute(`hs admin minigame cancel ${player.username}`);
  }
});

test('a search cancelled after one clue takes that clue back, and the body offers the search again from the start', async ({ player, server, createPlayer }) => {
  const a = await createPlayer(), b = await createPlayer(), victim = await createPlayer();
  await player.makeOp();
  await wait(400);
  const murder = await twoKillerMurder(server, a, b, victim);
  await claim(player, victim.username);
  const seen = watch(player.bot);
  const clues = await startSearch(server, player, murder, seen);
  await give(server, player, 'minecraft:brush');
  await brushOut(server, player, clues[0]);
  expect(lastCount(seen)).toBe(`1/${CLUES}`);
  expect(cluesCarried(player.bot).length).toBe(1);

  await server.execute(`hs admin minigame cancel ${player.username}`);

  await until('the clue taken back', () => cluesCarried(player.bot).length === 0, seen);
  await until('the call to search again', () => seen.actionBars.at(-1)?.startsWith('Start the minigame!') ?? false, seen);
  expect(await searchesListed(server)).toMatch(/No minigames are running/);

  const again = await startSearch(server, player, murder, seen);
  try {
    expect(again.length).toBe(CLUES);
    expect(await buriedAmong(server, again)).toHaveLength(CLUES);
    await until('the count from the start', () => lastCount(seen) === `0/${CLUES}`, seen);
  } finally {
    await server.execute(`hs admin minigame cancel ${player.username}`);
  }
});
