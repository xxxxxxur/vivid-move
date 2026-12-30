# Built-in data and resource packs

The defaults are intentionally split into two always-enabled packs:

- `resourcepacks/vivid_move_default/` contains only client assets: player
  animations, animation rules, particles, textures and translations.
- `resourcepacks/vivid_move_combat/` is the built-in data pack. Its `data/`
  directory contains combat parameters and item tags.

Ordinary external data packs and resource packs can override files under the
same namespace.

Animation-only changes do not require Java or server-data edits: replace the matching
`assets/vivid_move/player_animations/*.json` file in a resource pack and reload
resources. Attack mechanics never name an animation or particle effect; the
client selects those independently from `assets/vivid_move/animation_rules.json`.
Combat mappings use the standard data-pack layout documented below.

## Sword trail resources

Path: `assets/vivid_move/sword_trails.json` inside a resource pack. This works on
Minecraft 1.21.1, 1.21.11, 26.2, and 26.3 with either Fabric or NeoForge. Use the normal
`pack.mcmeta` resource format for your Minecraft version. No server data pack is needed.

The built-in defaults are:

```json
{
  "defaults": {
    "enabled": true,
    "color": "edge",
    "alpha": 1.0,
    "lifetime_ticks": 4.0,
    "fade": true
  },
  "items": {}
}
```

`"edge"` samples an actual nontransparent silhouette pixel from the sprite used by
the rendered weapon/tool model (or the entity texture for a 3D trident). It chooses
the edge pixel nearest `sample_uv` in the working-edge area, keeps its exact RGB, and
ignores its alpha. Trail fragments are either fully present or discarded by the
binary-alpha 16×16 trail mask; no trail fragment is alpha blended. The mask advances
left-to-right over the configured lifetime when fading is enabled. Both sides use the
same RGB, multiplied by the same world lightmap sample unless emissive
trails are enabled; there is no directional face shading or separate shadow pass.
Client strength defaults to 100% and changes lifetime only. Merely replacing a weapon/tool texture changes its
trail color without needing a JSON override.

| Field | Meaning |
| --- | --- |
| `enabled` | Enable or disable trails; default `true`. |
| `color` | `"edge"` or a fixed `"#RRGGBB"` color. |
| `alpha` | Legacy compatibility field from `0.0` to `1.0`; `0` disables the trail and positive values use the opaque binary mask. |
| `lifetime_ticks` | History duration at 100% client strength, from `0.1` to `20.0` ticks. |
| `fade` | If `true`, advances through the trail mask with age; default `true`. Set `false` to keep sampling its full left edge until expiry. |
| `base`, `tip` | Blade endpoints in model coordinates, before the item's display transform; each coordinate accepts −16 to 16. Vanilla model JSON coordinates are divided by 16 here. Endpoints must differ. |
| `sample_uv` | Normalized texture coordinates, each from `0.0` to `1.0`; `[0, 0]` is top left. Move this toward the blade edge for differently arranged textures. |

Every field is optional. `defaults` applies to recognized weapons and tools, including
modded items recognized by animation rules or standard tool tags/names; `items` overrides individual item IDs.
Geometry and sampling defaults depend on the weapon: swords use the blade, axes/pickaxes
use the head, and spears use only the top-left tip of the in-hand texture. Maces and
tridents use the head. Trails also emit during the actual weapon/tool draw animation;
spear trails additionally emit for the held use/right-click session.
Omit `base`, `tip`, and `sample_uv` from global defaults to retain these per-type regions.
Trident endpoints use the special renderer's model coordinates after its item transforms:
base `[0, 0.125, 0]`, tip `[0, -0.25, 0]`, with the head sampled at `[0.046875, 0.0625]`.
The config keys `swordTrail`/`swordTrailStrength` and the resource filename remain unchanged for compatibility.
`swordTrailEmissive` selects full-bright pixels instead of world light and defaults to false.
The resource `alpha` field is retained for compatibility; trail fragments are never alpha blended. For example:

```json
{
  "defaults": { "color": "edge", "alpha": 1.0 },
  "items": {
    "minecraft:diamond_sword": { "color": "#58E7E7", "lifetime_ticks": 6.0 },
    "minecraft:wooden_sword": { "enabled": false },
    "examplemod:longsword": {
      "sample_uv": [0.5, 0.1],
      "base": [0.5, 0.3, 0.5],
      "tip": [0.5, 1.4, 0.5],
      "alpha": 0.8,
      "fade": true
    }
  }
}
```

Files merge field by field from lower to higher resource-pack priority; omitted
fields retain lower-pack values. Item overrides take precedence over the merged
defaults. Invalid files are logged and skipped without partially applying them.
Reload with **F3+T** or change packs in the resource-pack screen. Reloading clears
sampled colors and old trails, including when only textures change or a pack is removed.

Color is cached per sprite and sample position, rather than scanning pixels each
render frame. Animated textures use the first frame reported by the sprite. Models
with multiple textures/layers use the first captured layer's first quad sprite
(or its particle sprite if there are no quads); use an explicit color for a model
whose blade uses another layer. An entirely transparent/missing sprite falls back
to white. Custom model shapes should set matching blade endpoints.

The client's **Visual → Sword attack trail** switch, strength slider, and emissive
toggle still apply. Strength `0` disables trails. The slider directly multiplies
the configured lifetime: 50% halves it, 100% preserves it, and 200% doubles it.
The resource pack still controls the baseline lifetime and whether the supplied mask fades.
These resource settings change visuals only, not sword recognition, attacks, or damage.

## Datapack format

Vivid Move separates reusable attack actions from weapon selection. Both layers reload atomically with `/reload`.

## 1. Attack action library

Path: `data/<namespace>/vivid_move/attack_actions/*.json`

```json
{
  "actions": {
    "sword_thrust": {
      "attack_attribute": "pierce",
      "damage_multiplier": 1.1,
      "knockback_multiplier": 1.6,
      "vertical_knockback": 0.0,
      "range": 4.0,
      "arc_degrees": 42.0,
      "max_targets": 4,
      "charge_freeze_tick": 0,
      "charge_ticks": 12,
      "charged_damage_multiplier": 1.6
    }
  }
}
```

`attack_attribute` is optional. Its only valid values are `blunt`, `pierce`, and `slash`. When omitted, the action inherits the weapon's default attribute.

`knockback_multiplier` scales vanilla horizontal knockback, including enchantment and sprint-attack knockback. `vertical_knockback` adds upward velocity after a successful hit and defaults to `0.0`.

## 2. Weapon definition

Path: `data/<namespace>/vivid_move/weapons/*.json`

```json
{
  "tag": "#minecraft:swords",
  "default_attack_attribute": "slash",
  "attacks": {
    "thrust": "vivid_move:sword_thrust",
    "uppercut": "vivid_move:sword_uppercut",
    "smash": "vivid_move:sword_smash",
    "sweep_left": "vivid_move:sword_slash_left",
    "sweep_right": "vivid_move:sword_slash_right"
  }
}
```

Use exactly one selector: `tag` or `item`. Tag selectors take priority over direct item selectors. `default_attack_attribute` is required and is always one value, never a weighted mixture.

The physical attack attribute is separate from Minecraft's `DamageType`; Vivid Move continues to use vanilla player attack damage sources.

## 3. Adding another weapon

Create an action file first. The file namespace becomes the default namespace of action IDs:

`data/my_pack/vivid_move/attack_actions/axes.json`

```json
{
  "actions": {
    "axe_chop": {
      "attack_attribute": "blunt",
      "damage_multiplier": 1.25,
      "knockback_multiplier": 1.4,
      "vertical_knockback": 0.0,
      "range": 3.2,
      "arc_degrees": 90.0,
      "max_targets": 4,
      "charge_freeze_tick": 3,
      "charge_ticks": 16,
      "charged_damage_multiplier": 1.6
    }
  }
}
```

Then map an item or item tag to actions:

`data/my_pack/vivid_move/weapons/axes.json`

```json
{
  "tag": "#minecraft:axes",
  "default_attack_attribute": "blunt",
  "attacks": {
    "default": "my_pack:axe_chop"
  }
}
```

For one specific modded weapon, replace `tag` with an item ID:

```json
{
  "item": "examplemod:steel_spear",
  "default_attack_attribute": "pierce",
  "attacks": {
    "default": "vivid_move:sword_thrust",
    "thrust": "vivid_move:sword_thrust",
    "uppercut": "vivid_move:sword_uppercut"
  }
}
```

Every attack type may be mapped separately. A `default` entry fills any missing type. Run `/reload` after changing server data. Also add the item to `data/vivid_move/tags/item/range_weapons.json` if it is not already covered by Vivid Move's input tag; otherwise the custom left-click controller will not claim the weapon.
