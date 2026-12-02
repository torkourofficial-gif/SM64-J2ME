# SM64-J2ME

A small Java ME / M3G prototype that puts Mario in a third-person 3D scene.

## Current prototype

- Uses the OBJ-derived Mario geometry and UVs, converted into compact embedded Java data; `mario.obj` remains the editable source model.
- Builds the articulated meshes at runtime with JSR-184 (M3G); there are no pre-generated `.m3g` files.
- Third-person camera follows Mario and stays behind his facing direction.
- Basic ground movement, turning, jumping and gravity.
- Articulated Mario rig (torso, head/cap, upper/lower arms, thighs, shins and shoes).
- Lightweight idle, walk, run, backward, turn, jump, fall and landing animations driven by the movement state.
- The game loop and scene live in `src/sm64/SM64MIDlet.java`; the compact model, articulated hierarchy and animation player live in `src/sm64/MarioModel.java`.

## Controls

| Key | Action |
| --- | --- |
| 8 / Up | Move forward |
| 2 / Down | Move backward |
| 4 / Left | Move left |
| 6 / Right | Move right |
| 5 / Fire / Space | Jump |

## Resources

Keep these files at the project root so they are available as MIDP resources:

- `mario.obj`
- `mariotex.png`

## Requirements

- Java ME MIDP 2.0 / CLDC 1.1 toolchain.
- A runtime or emulator with JSR-184 (Mobile 3D Graphics API / M3G).
- The M3G API jar available to the compiler.

The project is intentionally a minimal starting point, not a complete Super Mario 64 port. The current animation player uses compact SM64-style action poses on the adapted rig; exact playback of the original game's full keyframe tables is not included yet. Physics, collision, level geometry, sound and menus are still to be added.

## Building

The included Ant script expects a `build.properties` file in the project root. Copy `build.properties.example` to `build.properties` and set the paths for your Java ME MIDP and M3G API jars. Then run:

```sh
ant
```

If your NetBeans Mobility installation already manages the MIDP/M3G boot classpath, you can also add `src` as the source folder and keep the two resource files at the project root.


## Original SM64 animations

The player now reads the original compressed animation channels used by
[sm64js/sm64js](https://github.com/sm64js/sm64js), based on its
`src/actors/mario/marioAnimData.js` and Mario GeoLayout channel order.
The selected Java ME resource contains idle, walk, run, single-jump, fall,
landing and left/right sidestep cycles. Animation frames are decoded from
16-bit samples at runtime; the full JavaScript animation table is not loaded
or interpreted by the MIDlet.

The adapted OBJ rig uses the matching torso, head, arm, forearm, thigh, shin
and foot rotation channels. Static bind-pose orientation is removed per
animation so the existing OBJ geometry is not rotated twice. This is a
targeted port of the main gameplay actions, not yet every cinematic,
swimming, climbing, object-carrying or damage animation in the original table.
