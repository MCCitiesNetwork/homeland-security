# HomelandSecurity: presence filter design

**Date:** 2026-12-28
**Status:** Agreed (a hook in HomelandSecurity plus an adapter in Vanish)
**Scope:** the hook only. The Vanish side is in the Vanish repository,
`docs/superpowers/specs/2026-12-28-families-homelandsecurity-adapters-design.md`.

## Goal

A player hidden by another plugin, such as a vanished staff member, looks offline to every player who
cannot see them, and online to every player who can. HomelandSecurity learns nothing about Vanish.

## API (`api` module)

`api.presence.PresenceFilter` has `isHidden(UUID player)` and `canSee(UUID viewer, UUID target)`.
A hiding plugin registers its implementation with Bukkit's `ServicesManager`, and HomelandSecurity
asks every registered one each time.

Why not a getter on `HomelandSecurityApi`: that service is registered at the end of the boot chain,
while wanted players who join during the boot are already announced. A filter added through it would
come too late for them. The services manager exists before any plugin is enabled, and it drops a
disabled plugin's filter by itself. `HomelandSecurityApi` is unchanged.

## Rules

A player is **online to a viewer** when the server has them online and every filter lets the viewer
see them. One class in `core`, `Visibility`, holds the rule. The console sees everyone.

| Place | For a viewer who cannot see the player |
| --- | --- |
| Compass tracking | Cannot start: "offline". A running track is held with the usual "logged off" line, and picks up when they reappear |
| Wanted player joined | Officers who cannot see them are not told. `WantedPlayerJoinedEvent`, which feeds the Discord webhook, is not published for a hidden player, since a channel has no viewer to ask about |
| Wanted board, home menu count, player file | Counted and shown as offline |
| Sending somebody to jail from a file or `/hs admin jail` | Treated as offline |
| `/duel`, the duel screens, `/hs consent <player>` | The usual "not online" answer |
| Taser and pepper spray | Pass through |

Tab completion does not change: Vanish filters suggestions for every command.

## Testing

Test-first: `VisibilityTest`, then a test beside each class in the table, each with a viewer who can
see the player as its control. The one-line changes in `HomeMenu`, `PlayerFileMenu`,
`JailAdminCommand` and `IncomingDuelMenu` have none: they only ask `Visibility`, which is tested. `PresenceFilter` stands alone in the api, as `ConventionTest` requires.
Vanish's live test proves the two plugins together.

## Known limitations

- Officers are not told when a hidden wanted player reappears. The alert is about joining.
- What a hidden player does in the open is still announced: surrendering, being charged, dying.
- Becoming wanted is announced for hidden and offline players alike. It does not say who is online.
- A duel goes on when one of the two is hidden. Their opponent was fighting them and saw them go, and
  ending it would let a vanish decide a duel.
- A hidden prisoner's sentence reads as paused, but the time left shown beside it still runs down.
