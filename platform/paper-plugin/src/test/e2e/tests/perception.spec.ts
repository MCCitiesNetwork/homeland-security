import { test, expect, describe } from '@plugwright/runner';
import { Case, claim, reportedMurder, statusUntil } from '../lib/cases.js';
import { type Block, brushOut, startSearch, twoKillerMurder } from '../lib/brushing.js';
import { follow, open } from '../lib/files.js';
import { give } from '../lib/combat.js';
import { roomyPoint, settled, standAt } from '../lib/combat-hazards.js';
import { inJail, jail, walk, walkPast } from '../lib/jail.js';
import { perceive, type Perceived } from '../lib/perception.js';
import { armWith, cuff, restoreConfig, setConfig, uncuff } from '../lib/tools.js';
import { leaksSeen, until, wait, watch, type Seen } from '../lib/world.js';

/**
 * What a player is shown that is not a chat line: the sound a moment makes, the title across the
 * screen, the line above the hotbar. A bot cannot hear, but it is sent the sound, with its key,
 * volume and pitch, which is what a player's client plays.
 */

/** Whether a sound of this key was sent, at about this volume and pitch. */
const heard = (got: Perceived, key: string, volume: number, pitch: number): boolean =>
  got.sounds.some(sound => sound.key === key && Math.abs(sound.volume - volume) < 0.01 && Math.abs(sound.pitch - pitch) < 0.01);

/** How many sounds of this key were sent. */
const timesHeard = (got: Perceived, key: string): number => got.sounds.filter(sound => sound.key === key).length;

test('a detective who solves a case is shown the celebration: its sound and the line above the hotbar', async ({ player: detective, server, createPlayer }) => {
  const killer = await createPlayer();
  const victim = await createPlayer();
  await detective.makeOp();
  await wait(400);
  const heardBy = perceive(detective.bot), killerHeard = perceive(killer.bot);
  const seen = watch(detective.bot);
  const murder = await reportedMurder(server, killer, victim);
  await claim(detective, victim.username);
  // Staff stand in for the search and the analysis: the progress the last step asks for, and the
  // status the search leaves. The celebration is the detective's own, from the case file.
  const admin = await follow(detective, await open(detective, `/hs investigation ${murder.reference}`), 'Case admin');
  const form = await follow(detective, admin, `Set progress of ${detective.username}`);
  await follow(detective, form, 'Set Progress', { progress: '100' });
  await server.execute(`hs admin investigation status ${murder.reference} SEARCHED`);
  await statusUntil(murder.id, 'SEARCHED');

  await follow(detective, await open(detective, `/hs investigation ${murder.reference}`), 'Solve case');
  await statusUntil(murder.id, 'SOLVED');

  await until('the celebration sound', () => heard(heardBy, 'minecraft:ui.toast.challenge_complete', 0.7, 1), seen, 8000);
  const bar = await until('the celebration line', () => seen.actionBars.find(line => /^Case closed/.test(line)), seen, 8000);
  expect(bar).toBe(`Case closed: ${victim.username} Murder | Justice for ${victim.username}`);
  // The suspect is not shown the detective's celebration.
  expect(timesHeard(killerHeard, 'minecraft:ui.toast.challenge_complete')).toBe(0);
  expect(leaksSeen(seen)).toEqual([]);
});

test('cuffing is heard by the officer and the suspect, and so is taking the cuffs off', async ({ player, server, createPlayer }) => {
  const suspect = await createPlayer();
  const at = roomyPoint();
  await server.execute(`hs admin wanted ${suspect.username} add 1 10 0 Wanted ${suspect.username}`);
  await standAt(server, player, at.x, 100, at.z);
  await standAt(server, suspect, at.x + 1, 100, at.z);
  await settled(player);
  await settled(suspect);
  await armWith(server, player, 'handcuffs');
  const officerHeard = perceive(player.bot), suspectHeard = perceive(suspect.bot);
  const so = watch(player.bot);

  await cuff(player, suspect, so);
  await until('the cuff heard by both', () => heard(officerHeard, 'minecraft:block.chain.place', 1, 0.8) && heard(suspectHeard, 'minecraft:block.chain.place', 1, 0.8), so);

  await uncuff(player, suspect, so);
  await until('the uncuff heard by both', () => heard(officerHeard, 'minecraft:block.chain.break', 1, 1.2) && heard(suspectHeard, 'minecraft:block.chain.break', 1, 1.2), so);
  expect(timesHeard(suspectHeard, 'minecraft:block.chain.place')).toBe(1);
});

describe.serial('a prisoner who walks out is warned by sound as the minute runs down', () => {
  const grace = { bell: 'minecraft:block.bell.use', bass: 'minecraft:block.note_block.bass', bit: 'minecraft:block.note_block.bit', hat: 'minecraft:block.note_block.hat' };
  let heardBy: Perceived;
  let seen: Seen;

  test('leaving the jail rings a bell and starts the countdown', async ({ player, server, createPlayer }) => {
    const crook = await createPlayer({ as: 'crook' });
    await player.makeOp();
    await wait(400);
    await server.execute(`tp ${crook.username} 0 100 0`);
    await jail(player, crook, '10m', `Warned ${crook.username}`);
    // Half a minute of grace fits three tests of the thirty seconds a test may run. The count of a
    // countdown already running is not changed by a reload, so the file goes back at once.
    const original = await setConfig(server, 'jailing-config.yml', { 'fugitive-grace-seconds': 30 });
    try {
      heardBy = perceive(crook.bot);
      seen = watch(crook.bot);
      await walk(crook.bot, 20, 0, 1600);
      await walkPast(server, crook.bot, crook.username, 31.2, true);
      expect(inJail(crook.bot)).toBe(false);
      await until('the bell', () => heard(heardBy, grace.bell, 1, 1), seen, 8000);
      await until('the countdown on the action bar', () => seen.actionBars.some(line => /^Return to your cell\. You are marked a fugitive in \d+ of 30 seconds\.$/.test(line)), seen);
    } finally {
      await restoreConfig(server, 'jailing-config.yml', original);
    }
  });

  test('a third of the way through, a lower note', async () => {
    await until('the second warning', () => timesHeard(heardBy, grace.bass) > 0, seen, 20000);
    expect(timesHeard(heardBy, grace.bell)).toBe(1);
    expect(timesHeard(heardBy, grace.bit)).toBe(0);
  });

  test('two thirds of the way through, a third note', async () => {
    await until('the third warning', () => timesHeard(heardBy, grace.bit) > 0, seen, 20000);
    expect(timesHeard(heardBy, grace.bass)).toBe(1);
    expect(timesHeard(heardBy, grace.hat)).toBe(0);
  });

  test('on each of the last five seconds a tick, and then they are a fugitive', async () => {
    await until('five ticks', () => timesHeard(heardBy, grace.hat) >= 5, seen, 20000);
    await wait(1500);
    expect(timesHeard(heardBy, grace.hat)).toBe(5);
    await until('told they are a fugitive', () => seen.chat.some(line => /You've been marked as a fugitive/.test(line)), seen, 8000);
  });
});

describe.serial('a detective searching the scene is shown the search start, and told when it ends', () => {
  let murder: Case;
  let clues: Block[] = [];
  let heardBy: Perceived;
  let seen: Seen;

  test('starting the search puts a title across the screen and plays the start sound', async ({ player, server, createPlayer }) => {
    const a = await createPlayer({ as: 'a' }), b = await createPlayer({ as: 'b' }), victim = await createPlayer({ as: 'victim' });
    await player.makeOp();
    await wait(400);
    murder = await twoKillerMurder(server, a, b, victim);
    await claim(player, victim.username);
    heardBy = perceive(player.bot);
    seen = watch(player.bot);

    clues = await startSearch(server, player, murder, seen);

    await until('the title', () => heardBy.titles.includes('CRIME SCENE'), seen);
    expect(heardBy.subtitles).toContain('Secure all evidence before the timer ends.');
    expect(heardBy.sounds.map(sound => sound.key)).toContain('minecraft:entity.experience_orb.pickup');
  });

  test('a clue brushed out is heard being secured', async ({ player, server }) => {
    await give(server, player, 'minecraft:brush');
    await brushOut(server, player, clues[0]);
    await until('the clue sound', () => heardBy.sounds.some(sound => sound.key === 'minecraft:item.armor.equip_chain'), seen);
  });

  test('the last clue plays the completion sound and tells the detective the next step with a note', async ({ player, server }) => {
    await brushOut(server, player, clues[1]);
    await until('the completion sound', () => heard(heardBy, 'minecraft:ui.toast.challenge_complete', 1, 1.2), seen, 8000);
    const step = await until('the step notice', () => heardBy.lines.find(line => /Analyze Evidence/.test(line.text)), seen, 8000);
    expect(step.text).toMatch(/^POLICE » Analyze Evidence/);
    await until('the step sound', () => heard(heardBy, 'minecraft:block.note_block.pling', 0.5, 1.6), seen);
    expect(leaksSeen(seen)).toEqual([]);
  });
});
