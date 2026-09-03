# Testing HomelandSecurity

Two halves. `./gradlew build` covers what a machine can check; the rest needs a server and a person,
and this file says which is which so neither gets assumed.

## Automated

`./gradlew build` runs everything. Seconds, unless Docker is running.

| What | Covers |
|---|---|
| Rule tests | Who a case blames, whether a killing was self-defence, how a victim died, whether a stored row survives the round trip |
| `wiring/` | Dialog buttons, config keys, schema drift, migrations, permissions, soft-dependency class loading |
| `database/` | The migrations and the generated DDL against a real MySQL, via Testcontainers |

The `database/` tests **skip themselves when Docker is not running**. That is deliberate — the suite
stays usable on a machine without it — but it means a green local build does not prove the
migrations work. CI has Docker, so they run there.

## Manual

Some things no test will ever reach: packet-level brushable animation, NPC visibility, dialogs
actually rendering, Bedrock clients, and the combinations of ten optional plugins.

### Setting up

```
./gradlew runServer
```

This stages `game-config/` into `run/plugins/HomelandSecurity/` and accepts the EULA first. Without
that staging the server boots on defaults, and none of what you are testing is real — `game-config/`
is not in the jar.

You still need to supply by hand:

- **WorldGuard** and **packetevents** in `run/plugins/`. Both are hard dependencies; the plugin will
  not load without them.
- **A MySQL** reachable from `run/plugins/HomelandSecurity/config.yml`. `mysql.enabled: false` is not
  an escape hatch — the plugin disables itself.
- Whichever **optional** plugins the profile you are testing calls for.

### Profiles

The untested surface is which optional plugins are present, so vary that deliberately rather than
always testing the one arrangement you happen to have installed.

| Profile | Plugins | Proves |
|---|---|---|
| Minimal | WorldGuard + packetevents only | Every soft-dependency gate degrades instead of breaking |
| Full | All ten optional | The ordinary configuration |
| No economy | No Vault, no Treasury | Payouts and bail refuse cleanly rather than erroring |
| No PlaceholderAPI | Everything but PAPI | The class-loading guard around `registerPlaceholders()` |

`IntegrationResolverTest` covers which backing gets chosen for each of these. What it cannot cover is
whether the chosen one then works, which is what these profiles are for.

### Checklist

Ordered by consequence. Run 1–3 after any change near boot; the rest before a release.

1. **Boot.** Plugin reaches enabled. No `... is not initialized yet` in the log. All tables present,
   and `schema_version` holding the newest migration.
2. **Degraded boot.** Stop MySQL partway through startup. The fallback path should run, and — the
   important part — **a death must still produce exactly one investigation, not two.** There is a
   guard against double-registering `DeathInvestigationListener` and nothing automated reaches it.
   Two investigations per death is the failure it exists to prevent.
3. **Reload.** `/hs reload`, then confirm a config change actually takes effect. Several classes now
   receive a supplier rather than a config value precisely so a reload still reaches them; getting
   that wrong is silent, and this is the only thing that catches it.
4. **Dialogs.** Open all 36. No button should do nothing. `DialogWiringTest` proves each has an
   action wired; only a person can see whether the action is the right one, and whether a locked
   button explains itself instead of failing into a chat box the dialog is covering.
5. **Full loop.** Crime, crime scene, clue minigame, investigation, suspect, solve, wanted level,
   jail, bail or surrender, release.
6. **Packets.** Brushable block animation and restore. NPC visibility across a relog. Clicking a
   packet NPC.
7. **Scheduled work.** Sentence countdown, fugitive countdown, kill-limit decay, compass guidance —
   each over real elapsed time, not by reading the code.
8. **Bedrock.** One Floodgate client through a dialog-heavy flow.

### What is deliberately not automated

- **Booting the plugin under a mock server.** `onLoad` calls WorldGuard and packetevents statics that
  no mock provides, and `onEnable` disables the plugin without a database. Making that testable means
  restructuring startup on a live plugin, which is a larger bet than the coverage is worth.
- **The soft-dependency matrix.** Ten optional plugins is 1024 arrangements. The four profiles above
  are the reasonable slice.
- **CRUD for all 22 tables.** The repositories come from one generator; covering every table tests
  the generator.
