# Pride Lasers

A client-side Mindustry mod that recolours laser, continuous laser and flame beams with pride flags. It is a standalone port of the **Pride Flag Lasers** feature from Eradication Client, rebuilt with a generic configuration system and no client-specific code.

The mod is visual only. It does not add units, blocks, items, bullets or any other content, and it does not change damage, healing or any gameplay value.

![Pride Lasers icon](src/main/resources/icon.png)
(credit to @stardust_origin)

## Features

- **Corvus and Vela** use the selected pride flag, or a random flag for each shot.
- **Every other laser / flame beam** uses a rainbow fallback by default, matching the original feature (for example Quasar, Eclipse, Lancer, Meltdown and Fuse beams).
- **Force projector shield backgrounds** are striped with the selected flag, with a dedicated opacity slider in the settings page.
- **Any unit can be configured** in the in-game Advanced JSON editor; Corvus and Vela are just the defaults.
- **All 12 flags from Eradication Client** are built in: rainbow, trans, lesbian, gay men, bisexual, pansexual, asexual, aromantic, non-binary, genderfluid, genderqueer and agender.
- **Custom flags** can be added or overridden with your own names and hex colours.
- **Charge effects and Corvus lightning arcs** are recoloured as well.
- **Settings controls** for enabling the mod, choosing the flag and adjusting shield opacity, plus an Advanced JSON editor.
- **June auto-enable** by default; the saved setting always wins once you change it.
- **Clean client-side installation**: no content is registered and the mod can be used on vanilla servers.

## Installation

1. Download `PrideLasers.jar` from the releases page (or build it yourself, see below).
2. Put it in your Mindustry `mods` folder.
3. Start Mindustry and enable **Pride Lasers** in the mods menu if it is not already enabled.

The settings page is at **Settings → Pride Lasers**. It includes controls for enabling Pride Lasers, choosing the flag and setting shield opacity.

## Configuration

Every preference is stored in Mindustry's `Core.settings`. Use **Settings → Pride Lasers → Advanced settings** to edit the JSON for custom policies and flags, then select **Apply** to use the changes immediately.

Example advanced settings:

```json
{
  "autoEnableInJune": true,
  "unitFlags": {
    "corvus": "selected",
    "vela": "selected"
  },
  "otherBeams": "rainbow",
  "forceProjectors": "selected",
  "flags": [
    {
      "id": "rainbow",
      "title": "Rainbow",
      "colors": ["e40303", "ff8c00", "ffed00", "008026", "004dff", "750787"]
    }
  ]
}
```

The enabled and flag controls are separate from this JSON. **Reset to Defaults** restores the entire category, including advanced settings.

### Fields

| Field | Description |
| --- | --- |
| `autoEnableInJune` | Enable by default during June. |
| `unitFlags` | Map of unit name → flag policy. All supported beam weapons on that unit use the policy. Unknown units are logged and skipped. |
| `otherBeams` | Policy for supported beams that do not belong to a listed unit. |
| `forceProjectors` | Policy for force projector shield backgrounds. Defaults to `selected`. |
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

- Built against **vanilla Mindustry v8 build 160.8**.
- Requires Java 17+.
- Client-side only. The mod registers no content, so it can be used while joining servers that do not have the mod installed. Only the local client sees the recoloured beams.
- Disabling the mod restores the original colour arrays and vanilla rendering immediately.

## Building

The project uses the Kotlin Gradle plugin and compiles against Mindustry's `dependencies.jar` from the matching GitHub release.

```bash
./gradlew build
```

If `libs/dependencies.jar` is missing, Gradle downloads it automatically from the Mindustry release named by `mindustryVersion` in `gradle.properties` (currently `160.8`). To update to another release, change that property and remove the existing JAR before building. You can also replace it manually:

```bash
curl -L -o libs/dependencies.jar \
  https://github.com/Anuken/Mindustry/releases/download/v160.8/dependencies.jar
```

The built mod is at `build/libs/PrideLasers.jar`.

## How it works

While enabled, the mod makes the vanilla beam colour arrays transparent and draws its own recoloured beams from a draw hook. This keeps all gameplay geometry, hit detection, healing and collision behaviour in the vanilla code; only the colours change. The original colour arrays, light colours and flame flare colours are saved and restored whenever the mod is disabled or a type is configured as `off`.

The green charge effects are handled by wrapping their vanilla renderers. Corvus lightning arcs are matched back to the active Corvus beam that produced them, so randomly selected flags stay consistent between a shot and its arcs.

Force projector shield fills are redrawn as flag stripes clipped to the live shield polygon. The **Shield flag opacity** slider controls how prominent the fill is (25% by default); the vanilla shield outline is left in place, so team colour and the world behind the shield remain visible.

## Bug Reporting
@theradioactivebanana on Discord. Or maybe create an issue, and perhaps I will look at it within 2 years.

## Credits
Idea by me, original in EradicationClient by me + GPT-6.1 Sol, mod port entirely by DeepSeek + Me and a few other models for polish.

## License
The mod is released into the public domain under the [Unlicense](LICENSE). Do whatever you want with it.
