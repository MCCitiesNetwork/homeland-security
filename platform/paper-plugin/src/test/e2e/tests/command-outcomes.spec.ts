import { test, expect, describe } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { outcomeOf } from '../lib/outcomes.js';
import { firstWordsWhen } from '../lib/commands.js';
import { differences } from '../lib/snapshots.js';

/**
 * What each command does when it is run with nothing after it: the screen it opens, the line it
 * answers with, or nothing. None of these changes anything on the server. A command that needs
 * an argument answers with how to use it, and that is recorded too.
 */
const COMMANDS = [
  '/hs', '/hs help', '/hs me', '/hs settings', '/hs calls', '/hs debts', '/hs debt', '/hs player',
  '/hs record', '/hs sentence', '/hs bail', '/hs search', '/hs replay', '/hs performance', '/hs steps',
  '/hs consent', '/hs duel', '/hs surrender', '/hs processing', '/hs emergency', '/hs track', '/hs tool',
  '/hs investigation', '/hs admin', '/hs admin config', '/hs admin shots', '/hs admin scanner',
  '/hs admin minigame', '/hs admin debt', '/hs admin investigation', '/hs admin jail', '/hs admin release',
  '/hs admin sentence', '/hs admin wanted',
  '/homelandsecurity', '/cases', '/911', '/wanted', '/consent', '/duel', '/debt',
  // With arguments. <self> is the bot's own name; none of these changes anything.
  '/hs record criminal <self>', '/hs record police <self>', '/hs sentence <self>', '/hs bail <self>',
  '/hs player <self>', '/hs debt <self>', '/hs replay stop', '/hs track cancel', '/hs search suspect <self>',
  '/hs admin config Jailing', '/hs admin wanted <self> delete', '/hs admin sentence <self> set 10m',
  '/hs admin release <self>', '/hs admin wanted <self> add 1 0 abc', '/hs admin minigame list',
  '/hs investigation open F000-0000', '/hs record criminal nobody_by_this_name',
];

/** A test may run for 30 seconds, and each command is given a moment to answer. */
const PER_TEST = 12;

/** The commands cut into the runs one test makes, each with the name its test is known by. */
const BATCHES = Array.from({ length: Math.ceil(COMMANDS.length / PER_TEST) }, (_, index) =>
  COMMANDS.slice(index * PER_TEST, (index + 1) * PER_TEST));

/** What a role must be offered under /hs to be the role: staff are offered admin, a player is not. */
const OFFERED_ADMIN = { staff: true, player: false } as const;

/** Runs each command of one batch in turn, as this player, and records what it did. */
async function runBatch(player: PlayerWrapper, batch: string[], outcomes: Record<string, string>): Promise<void> {
  for (const command of batch) {
    outcomes[command] = await outcomeOf(player, command.split('<self>').join(player.username));
  }
}

function defineRole(role: keyof typeof OFFERED_ADMIN): void {
  describe.serial(role, () => {
    const outcomes: Record<string, string> = {};

    test(`${role} is the role the snapshot is of`, async ({ player }) => {
      if (role === 'staff') await player.makeOp();
      const first = await firstWordsWhen(player.bot, ['hs'], words => (words['/hs'] ?? []).includes('admin') === OFFERED_ADMIN[role]);
      expect(first.tree['/hs'] ?? []).toContain('me');
      expect((first.tree['/hs'] ?? []).includes('admin')).toBe(OFFERED_ADMIN[role]);
    });

    BATCHES.forEach(batch => {
      test(`runs ${batch[0]} to ${batch[batch.length - 1]} as ${role}`, ({ player }) => runBatch(player, batch, outcomes));
    });

    test(`each command does for ${role} what it did before`, async () => {
      expect(Object.keys(outcomes).length).toBe(COMMANDS.length);
      expect(differences(`command-outcomes-${role}`, outcomes).map(difference => difference.line)).toEqual([]);
    });
  });
}

defineRole('staff');
defineRole('player');
