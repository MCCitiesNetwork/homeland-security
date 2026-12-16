# Playbook alignment, stage 3: configuration

## Goal

Bring how config files are read, held and reloaded in line with the playbook's `configuration`
skill. This stage changes one thing an operator sees: the plugin stops writing to their files.

The roadmap is in `2026-11-23-playbook-alignment-build-design.md`.

## Where it stands

Parts A to E are done. The table says what each rule was before the stage and what it is now.

| Rule | Before this stage | Now |
|---|---|---|
| Never write the operator's file again | `YamlKeyInserter` inserts a missing key as text, with its comment | Done. `BundledYaml` copies a missing file and writes nothing after that |
| Warn about missing keys | An info line says the keys were added | Done. One warning per file names the keys and the reference copy |
| One `AtomicReference` per record | 90 plain fields on the plugin class, each assigned by a reload task off the main thread | Done. Every config is a final `AtomicReference` on the plugin class |
| Reload loads everything, then swaps | Each file loads and swaps on its own; one failing leaves a mixed set | Done. `ConfigManager` stores nothing unless every file reads |
| A fatal startup failure disables the plugin | A config that fails at boot is reported and left unset | Done. The early reads disable the plugin with the reason |
| `@Required` on every non-null reference component | None. 1,039 components carry no nullability annotation | Done. Every reference-typed component is `@Required @NotNull`; a primitive carries neither |
| A default or a clamp goes in the compact constructor | About 45 config records keep it in a `getX()` beside the raw `x()` | Done. A component holds the value the plugin uses |
| Records are named `XSettings` | 87 are; 31 are named `XConfig` | Done. Every config record, and every interface one implements, is `XSettings`; `XConfig` is a class built from one |
| No `Duration` fields | None. Already true | Already true |
| Every file has a test that it parses | `ShippedConfigTest`. Already true | Already true. It now compares keys and comments in every section |

## Five parts

Each is its own branch and leaves the build green.

### Part A: stop writing the operator's file

`BundledYaml.load` still copies a missing file out of the jar and still rewrites the reference copy
under `defaults/`. It no longer inserts keys.

A key the shipped file has and the operator's lacks is **filled in memory** from the shipped file,
and reported once per file at warning level:

    game-config/duel-config.yml is missing 3 keys added in this version: end-when-interrupted,
    interrupted-grace-seconds, interrupted-grace-hits. Their shipped values are in use. Copy them
    from defaults/game-config/duel-config.yml to change them.

`YamlKeyInserter.insert` and what only it used are deleted. `contains` and `commentFor` stay: the
missing-key check and `/hs admin config` use them.

**Where this departs from the playbook's letter.** The skill says config files are not merged at
all, and that a missing key should arrive as a loud failure through `@Required`. Applied here, an
upgrade that adds one key to one of 121 files would stop that file loading on every server until
somebody edited it by hand. The reason behind the rule is that a key must never arrive silently as
`0` or `null`. Filling it from the shipped file and warning meets that reason: the value is the
shipped one, and the operator is told. `messages.yml` is filled the same way, which is what the
`localisation` skill asks for.

This is a behaviour change for operators, so it counts toward the major version.

### Part B: one reference per config, swapped together

- Each config field on the plugin class becomes an `AtomicReference`. The accessor reads it and
  still throws `IllegalStateException("... is not initialized yet.")` while it is empty, because
  code catches that to fall back to a default during boot.
- Consumers keep taking a `Supplier`. The playbook passes the reference itself; a `Supplier` of the
  accessor reads through the same reference at use time and keeps the "not initialized yet"
  failure that a bare `get()` would turn into a null. This rule is set aside, and its reason is met.
- `ConfigManager.reloadAll` reads every file first. If any fails, it logs each failure, swaps
  nothing, and completes with the failures. `/hs reload` tells the sender it failed and that the
  previous settings are still in force. If all read, every reference is set.
- `config.yml` is one of those files, registered hidden (the inspector never shows it, since it
  holds the database password). Its log level and display texts are applied in its store, so a
  reload that fails on another file applies none of it. Boot reads it once early and says nothing,
  for the log level, the switch for the database and the first lines' display texts; the full load
  reads it again and reports it.
- At boot, a file that cannot be read at all disables the plugin, with the reason at SEVERE. A
  value of the wrong type is still replaced by the shipped value for that one key, as today.

### Part C: defaults into the compact constructor

For each config record with a `getX()` that applies a default or a clamp to component `x`: the
expression moves into the compact constructor, the getter is deleted, and callers read `x()`.
Afterwards a component always holds the value the plugin uses, which is what CLAUDE.md asks.

A getter whose value depends on anything but its own component is left for a hand decision and
listed in the commit.

### Part D: say what a file must carry

Every reference-typed component gets `@NotNull` and Configurate's `@Required`. After part A a key
cannot be absent once the shipped file has it, so `@Required` fires only when the shipped file
itself lacks a key, which `ShippedConfigTest` already refuses.

A key written with nothing after it is not missing: the loader reads it as the empty value of the type
the record reads it as (an empty string, list or map), so no component is ever null. A number, a switch
or an enum has no empty value and takes the shipped one, with a warning. `ShippedConfigTest` loads every
shipped file through the plugin's own path, so a component the file lacks fails it by name.

The exemption for config types in `SignatureConventionTest` is removed, and the methods on config
classes are annotated like the rest of the code.

### Part E: `XSettings`

Every `@ConfigSerializable` record that was named `XConfig` is renamed `XSettings`, and so are the interfaces a record implements (such as `SoundSettings`) and the nested config types. Where an `XSettings`
record already exists beside a wrapper class named `XConfig`, nothing changes: the record already
has the name, and the wrapper is not a config record.

Accessor names on the plugin class (`jailingConfig()`) are left. They name the thing an operator
edits, and renaming 90 accessors and every `Supplier` field buys nothing the rule asks for.

## Conventions that apply

`configuration`, `threading` (reload reads off the main thread, as today), `testing`,
`code-style`, and `release` for the operator-visible change.

## Error handling

- A missing key: filled and warned. Never a failure.
- A value of the wrong type: the shipped value for that key, with the existing warning.
- A file that is not YAML: at boot the plugin disables; on reload nothing is swapped.
- A reload that fails: the sender is told, in a message from `messages.yml`.

## Testing

- `BundledYamlTest`: the test that a new key is written becomes a test that the file's bytes do
  not change, the key reads with its shipped value, and it is reported as missing.
- `ConfigManagerTest`, new: with one unreadable file among two, a reload swaps neither; with both
  readable it swaps both.
- `ShippedConfigTest` covers parts C, D and E: its `gaps` walk checks the keys, and two rules check
  the names.
- `runServer` after part A with an operator file missing a key: the warning appears and the file
  is unchanged. Manual.

## Known limitations

- **Operators no longer get new keys written for them.** They get a warning naming the keys and
  the reference file. Chosen because the playbook asks for it.
- **Consumers take `Supplier`, not `AtomicReference`.** See part B.
- **Accessor names keep `Config`.** See part E.
- **Three published `api` signatures change their declared type.** `HomelandSecurityApi.brushableAdapterConfig()`
  and `emergencyTargetingConfig()` now return `BrushableAdapterSettings` and
  `EmergencyTargetingSettings`, and `InvestigationAccessHelper` names `InvestigationProgressSettings`.
  Code compiled against the api needs to be built again, so this counts toward the major version,
  as part A does.
- **A bare key is read from the YAML text.** The loader gives a key written with nothing after it the
  empty value of its declared type: an empty string, list or map. A bare number, switch or enum gets
  the shipped value, with a warning. To find such keys it reads the text of the file, so a bare key
  inside a flow map, such as `{a: , b: 1}`, is not seen.
- **A UTF-16 file with no byte-order mark and only ASCII content** is reported as invalid YAML, not
  as the wrong encoding, since its bytes decode as UTF-8 text full of NUL characters.
- **`/hs admin config`** only inspects a registered config: its syntax, each field and its parsed
  value. It writes nothing. The plugin never writes an operator's file once it exists.
