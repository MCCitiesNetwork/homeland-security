import { test, expect } from '@plugwright/runner';
import { openWith, pressAndFollow } from '../lib/dialogs.js';

test('Home opens My Status, and Back returns to Home', async ({ player }) => {
  const home = await openWith(player, '/hs');
  expect(home.title).toBe(`HOME » ${player.username}`);
  expect(home.exit).not.toBeNull();
  expect(home.exit!.label).toBe('Close');

  const status = await pressAndFollow(player.bot, home, 'My Status');
  expect(status.title).toBe(`MY STATUS » ${player.username}`);
  expect(status.body).toContain('Wanted level: 0');
  // Back is named after the screen under it.
  expect(status.exit).not.toBeNull();
  expect(status.exit!.label).toBe('« Back to Home');

  const back = await pressAndFollow(player.bot, status, '« Back to Home');
  expect(back.title).toBe(`HOME » ${player.username}`);
});

test('a player without staff permissions is not offered the staff screens on Home', async ({ player }) => {
  const home = await openWith(player, '/hs');
  const labels = home.buttons.map(button => button.label);

  // Exactly these: a staff button, whatever its label, would show here.
  expect(labels).toEqual(['My Status', 'My Debts', 'Duel', 'Settings']);
});
