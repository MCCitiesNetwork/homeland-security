import { test, expect } from '@plugwright/runner';

test('a player can join and the plugin answers a command', async ({ player }) => {
  player.chat('/hs help');
  // The first line /hs help says, whole: a line that merely mentions /hs does not pass.
  await expect(player).toHaveReceivedMessage('POLICE » /hs commands', { strict: true });
});
