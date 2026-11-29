# SkRagdoll

A [Skript](https://github.com/SkriptLang/Skript) addon for Paper servers that spawns physics-driven
ragdolls — optionally wearing a real player's skin — using [Libbulletjme](https://github.com/stephengold/Libbulletjme)
for the joint physics.

No resource pack is required: the head always renders the owner's real skin via a vanilla
player-head item, and each limb falls back to a block colored to match that player's skin until
its name is packed into a custom resource pack with `build skragdoll resourcepack from` (see
below) — the resource pack is only needed for limbs to show the actual skin texture instead of a
block, and only for names you've explicitly packed. This per-limb fallback is also per-viewer: even
for a packed name, only players who actually have the resource pack loaded (per Minecraft's own
resource-pack status, tracked server-side) see the real skin texture — everyone else just sees the
block, never a broken/missing-texture model. If every limb shows blocks even for players you know
have the pack, double check they actually got prompted and accepted it this session — the status
is read live from Paper (`Player#hasResourcePack()`), so it only reflects what that player's client
most recently reported.

## Requirements

- Paper 1.21.x (api-version `1.21`)
- [Skript](https://github.com/SkriptLang/Skript) 2.16.2+ (hard dependency)
- Java 25

## Installation

1. Download `SkRagdoll.jar` from the [Releases](../../releases) page.
2. Drop it in your server's `plugins/` folder alongside Skript.
3. Start the server once to generate `plugins/SkRagdoll/config.yml`.

## Skript syntax

### Summon a ragdoll

```
summon ragdoll at %location%
summon [a] [persistent] ragdoll at %location% [with skin of %offlineplayer%] [as %object%]
```

Spawns a physics ragdoll at a location. With `with skin of <player>`, the ragdoll resolves and
wears that player's real Minecraft skin (resolved from Mojang and cached to disk); without it, the
ragdoll uses a default block-colored skin. Store the handle in a variable with `as {_ragdoll}` so
it can be killed or deleted later. `persistent` ragdolls aren't auto-despawned over time.

```
summon ragdoll at player's location with skin of player as {_ragdoll}
spawn persistent ragdoll at {_loc}
delete {_ragdoll}
```

### Launch a ragdoll

```
launch ragdoll %object% with velocity %vector%
```

Applies an impulse to a previously spawned ragdoll handle.

```
launch ragdoll {_ragdoll} with velocity vector(0, 1.5, 0)
```

### Kill a ragdoll

```
kill ragdoll %object%
despawn ragdoll %object%
```

Removes a ragdoll immediately (equivalent to `delete`, but doesn't require a variable change
handler).

```
kill ragdoll {_ragdoll}
```

### Build the resource pack

```
build skragdoll resourcepack from %string%
```

Admin-only, run-once setup: resolves each listed player name's real skin from Mojang and bakes
custom limb models for it into a resource pack zip (`plugins/SkRagdoll/skragdoll-resourcepack.zip`).
Run this whenever the roster of names you plan to use with `skin of` changes — not from the throw
path, since it's a slow, network-bound operation (runs asynchronously regardless).

```
build skragdoll resourcepack from "Notch, jeb_, Dinnerbone"
```

## Commands

| Command | Permission | Description |
|---|---|---|
| `/skragdoll reload` | `skragdoll.admin` | Reloads `config.yml` and re-applies the ragdoll physics settings without a restart. |

## Configuration

`config.yml`:

```yaml
ragdoll:
  # How much bigger the real-skin/block limb models render vs. their collision box (which stays
  # tight for stable physics). 1.0 = exact collision-box size.
  limb-visual-scale: 1.15

  # Vertical nudge (in blocks) applied only to the head model, since it renders anchored at the
  # vanilla head model's own pivot rather than recentered like every other part. Negative pulls
  # it down toward the neck.
  head-y-offset: -0.25

  # Joint swing/twist limits in radians (see com.jme3.bullet.joints.ConeJoint#setLimit). Lower
  # values keep the ragdoll's general body shape on impact; higher values let it flail more.
  joints:
    head: { swing1: 0.5, swing2: 0.35, twist: 0.4 }
    arm:  { swing1: 1.1, swing2: 0.7,  twist: 0.4 }
    leg:  { swing1: 0.7, swing2: 0.4,  twist: 0.2 }
```

## Building from source

```
gradle build
```

The shaded jar (with Libbulletjme bundled) is produced at `build/libs/SkRagdoll.jar`.
