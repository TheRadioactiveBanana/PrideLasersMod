# Pride Lasers

A client-side Mindustry mod that recolours laser, continuous laser and flame beams with pride flags. It is a standalone port of the **Pride Flag Lasers** feature from Eradication Client, rebuilt with a generic configuration system and no client-specific code.

The mod is visual only. It does not add units, blocks, items, bullets or any other content, and it does not change damage, healing or any gameplay value.

![Pride Lasers icon](src/main/resources/icon.png)

## Features

- **Corvus and Vela** use the selected pride flag, or a random flag for each shot.
- **Every other laser / flame beam** uses a rainbow fallback by default, matching the original feature (for example Quasar, Eclipse, Lancer, Meltdown and Fuse beams).
- **Any unit can be configured** in `config.json`; Corvus and Vela are just the defaults.
- **All 12 flags from Eradication Client** are built in: rainbow, trans, lesbian, gay men, bisexual, pansexual, asexual, aromantic, non-binary, genderfluid, genderqueer and agender.
- **Custom flags** can be added or overridden with your own names and hex colours.
- **Charge effects and Corvus lightning arcs** are recoloured as well.
- **Live settings UI** for enabling the mod and choosing the flag, plus a config reload button.
- **June auto-enable** by default; the saved setting always wins once you change it.
- **Clean client-side installation**: no content is registered and the mod can be used on vanilla servers.

## Installation

1. Download `PrideLasers.jar` from the releases page (or build it yourself, see below).
2. Put it in your Mindustry `mods` folder.
3. Start Mindustry and enable **Pride Lasers** in the mods menu if it is not already enabled.

The settings page is at **Settings → Pride Lasers**.

## Configuration

The mod creates a readable `config.json` in its config folder the first time it runs. The exact path is shown in the mod's settings page and is usually:

```
<Mindustry data directory>/mods/pride-lasers/config.json
```

After editing the file, press **Reload config** in the settings page. The settings page's **Enable Pride Lasers** and **Flag** controls are stored in Mindustry's normal settings and override the corresponding defaults in `config.json`.

### Default configuration

The generated file includes all 12 built-in flags. A shortened version looks like this:

```json
{
  "enabled": null,
  "autoEnableInJune": true,
  "flag": "random",
  "unitFlags": {
    "corvus": "selected",
    "vela": "selected"
  },
  "otherBeams": "rainbow",
  "flags": [
    {
      "id": "rainbow",
      "title": "Rainbow",
      "colors": ["e40303", "ff8c00", "ffed00", "008026", "004dff", "750787"]
    }
  ]
}
```

### Fields

| Field | Description |
| --- | --- |
| `enabled` | `true`, `false`, or `null`. `null` means "use `autoEnableInJune`". The settings-page checkbox overrides this after it has been changed. |
| `autoEnableInJune` | Enable by default during June. |
| `flag` | Default flag selection. `"random"` or a flag id such as `"trans"`. The settings-page flag menu overrides this after it has been changed. |
| `unitFlags` | Map of unit name → flag policy. All supported beam weapons on that unit use the policy. Unknown units are logged and skipped. |
| `otherBeams` | Policy for supported beams that do not belong to a listed unit. |
| `flags` | Flag definitions. Entries with an existing id override the built-in flag; new ids add flags. Colours are 6- or 8-digit hex strings, with or without `#`. |

### Policies

A policy can be any of these values:

| Policy | Behaviour |
| --- | --- |
| `selected` | Use the flag selected in the settings UI. If the UI is set to random, choose randomly per shot. |
| `random` | Choose a random flag per shot, regardless of the UI selection. |
| `rainbow` | Always use the rainbow palette. |
| `off` | Leave the beam untouched, with its vanilla colours. |
| `<flag id>` | Always use that flag, e.g. `"trans"` or `"agender"`. |

Flag ids are matched case-insensitively. If an unknown policy or flag id is used, the mod logs a warning and falls back to `selected` for a unit entry or `rainbow` for `otherBeams`.

### Examples

Only recolour Corvus and Vela, leaving every other beam vanilla:

```json
{
  "unitFlags": {
    "corvus": "selected",
    "vela": "selected"
  },
  "otherBeams": "off"
}
```

Give a modded unit a fixed flag and apply the selected flag to everything else:

```json
{
  "unitFlags": {
    "corvus": "selected",
    "vela": "selected",
    "my-modded-unit": "trans"
  },
  "otherBeams": "selected"
}
```

Add a custom flag and use it for Vela:

```json
{
  "unitFlags": {
    "vela": "myFlag"
  },
  "flags": [
    {
      "id": "myFlag",
      "title": "My Flag",
      "colors": ["1a1a2e", "e94560", "f5f5f5"]
    }
  ]
}
```

### Which beams are supported?

The mod affects bullet types whose vanilla drawing code is:

- `LaserBulletType`
- `ContinuousLaserBulletType`
- `ContinuousFlameBulletType`

Subclasses are supported if they inherit the vanilla `draw` method. A modded subclass that overrides `draw` is deliberately left untouched, because replacing its custom rendering would be incorrect.

## Compatibility

- Built and tested against **vanilla Mindustry v8 build 160.7**.
- Requires Java 17+.
- Client-side only. The mod registers no content, so it can be used while joining servers that do not have the mod installed. Only the local client sees the recoloured beams.
- Disabling the mod restores the original colour arrays and vanilla rendering immediately.

## Building

The project uses the Kotlin Gradle plugin and compiles against Mindustry's `dependencies.jar` from the matching GitHub release.

```bash
./gradlew build
```

If `libs/dependencies.jar` is missing, Gradle downloads it automatically from the Mindustry release named by `mindustryVersion` in `gradle.properties` (currently `160.7`). To update to another release, change that property and run the build again. You can also download it manually:

```bash
curl -L -o libs/dependencies.jar \
  https://github.com/Anuken/Mindustry/releases/download/v160.7/dependencies.jar
```

The built mod is at `build/libs/PrideLasers.jar`.

Run the configuration tests with:

```bash
./gradlew test
```

## How it works

While enabled, the mod makes the vanilla beam colour arrays transparent and draws its own recoloured beams from a draw hook. This keeps all gameplay geometry, hit detection, healing and collision behaviour in the vanilla code; only the colours change. The original colour arrays, light colours and flame flare colours are saved and restored whenever the mod is disabled or a type is configured as `off`.

The green charge effects are handled by wrapping their vanilla renderers. Corvus lightning arcs are matched back to the active Corvus beam that produced them, so randomly selected flags stay consistent between a shot and its arcs.

## Credits

- Original **Pride Flag Lasers** feature and flag palette: Eradication Client contributors.
- Standalone mod, generic configuration and port: Ashley.

## License

The mod itself is released into the public domain under the [Unlicense](LICENSE). Do whatever you want with it.

The built jar bundles the Kotlin standard library and JetBrains annotations under the Apache License 2.0; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
