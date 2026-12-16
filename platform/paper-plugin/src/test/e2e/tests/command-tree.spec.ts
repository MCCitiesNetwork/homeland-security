import { test, expect, describe } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { commandTree, firstWordsWhen, keysThatDisagree, walkAgain } from '../lib/commands.js';
import type { Node } from '../lib/commands.js';
import { differences, snapshotKeyCount, updating } from '../lib/snapshots.js';

/**
 * What a player can type, word by word, as the server completes it. The commands are being moved
 * from one command library to another; this is what must not change when they are.
 *
 * A suggestion the bot's own name stands in for any player argument, so the snapshot also covers
 * what follows one.
 */
const ROOTS = ['hs', 'homelandsecurity', 'cases', '911', 'wanted', 'consent', 'duel', 'debt'];

/** The walk is paced, and a test may run for 30 seconds, so the staff tree is walked in parts. */
const PARTS = 16;

/** A walk that found fewer paths than this share of the snapshot's has lost a part of the tree. */
const LEAST_OF_SNAPSHOT = 0.9;

describe.serial('staff', () => {
  const tree: Record<string, string[]> = {};
  let starts: Node[] = [];

  test('staff are offered the admin commands', async ({ player }) => {
    await player.makeOp();
    // The fixture: an operator is offered /hs admin, which a plain player is not.
    const first = await firstWordsWhen(player.bot, ROOTS, words => (words['/hs'] ?? []).includes('admin'));
    expect(first.tree['/hs']).toContain('admin');
    Object.assign(tree, first.tree);
    starts = first.starts;
  });

  for (let part = 0; part < PARTS; part++) {
    test(`walks what staff can type, part ${part + 1} of ${PARTS}`, async ({ player }) => {
      expect(starts.length).toBeGreaterThan(0);
      const mine = starts.filter((_, index) => index % PARTS === part);
      // The first word is recorded above, so one level less is left to walk.
      Object.assign(tree, await commandTree(player.bot, mine, 6));
    });
  }

  test('staff are offered the same commands and arguments as before', async ({ player }) => {
    await expectedWalk(player, 'command-tree-staff', tree);
  });
});

test('a player with no extra permissions is offered the same commands as before', async ({ player }) => {
  const first = await firstWordsWhen(player.bot, ROOTS, words => (words['/hs'] ?? []).includes('me'));
  // The fixture: a player is offered /hs me and not /hs admin.
  expect(first.tree['/hs']).toContain('me');
  expect(first.tree['/hs']).not.toContain('admin');
  const tree = { ...first.tree, ...(await commandTree(player.bot, first.starts, 6)) };

  await expectedWalk(player, 'command-tree-player', tree);
});

/**
 * Checks a walk against its snapshot. A part that differs is walked a second time first, since a
 * dropped completion reads as "nothing here". When the snapshot is being written, the whole walk is
 * made again and the two must agree, so that a dropped completion is not written down.
 */
async function expectedWalk(player: PlayerWrapper, snapshot: string, tree: Record<string, string[]>): Promise<void> {
  expect(Object.keys(tree).length).toBeGreaterThanOrEqual(Math.floor(snapshotKeyCount(snapshot) * LEAST_OF_SNAPSHOT));
  if (updating()) {
    expect(await keysThatDisagree(player.bot, tree)).toEqual([]);
  }
  const first = differences(snapshot, tree);
  if (first.length > 0) {
    await walkAgain(player.bot, tree, first.map(difference => difference.key));
  }
  expect(differences(snapshot, tree).map(difference => difference.line)).toEqual([]);
}
