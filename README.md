# SM64-J2ME

A small Java ME / M3G prototype that puts Mario in a third-person 3D scene.

## Current prototype

- Uses the OBJ-derived Mario geometry and UVs, converted into compact embedded Java data; `mario.obj` remains the editable source model.
- Builds the articulated meshes at runtime with JSR-184 (M3G); there are no pre-generated `.m3g` files.
- Third-person camera follows Mario and stays behind his facing direction.
- Basic ground movement, turning, jumping and gravity.
- Articulated Mario rig (torso, neck/head, shoulder/upper-arm/forearm/hand joints, thighs, legs and feet).
- Original SM64 keyframe animations for idle, walk, run, jump, fall, landing and sidestep, driven by the movement state.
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

The project is intentionally a minimal starting point, not a complete Super Mario 64 port. Physics, collision, level geometry, sound and menus are still to be added.

## Building

The included Ant script expects a `build.properties` file in the project root. Copy `build.properties.example` to `build.properties` and set the paths for your Java ME MIDP and M3G API jars. Then run:

```sh
ant
```

If your NetBeans Mobility installation already manages the MIDP/M3G boot classpath, you can also add `src` as the source folder and keep the two resource files at the project root.


## Original SM64 animations

The player uses selected original compressed animation channels from
[sm64js/sm64js](https://github.com/sm64js/sm64js), extracted from
`src/actors/mario/marioAnimData.js`. The data is embedded in
`src/sm64/MarioAnimationData.java`; the MIDlet does not need a `.dat` file,
JSON parser or JavaScript runtime.

The animation player preserves each record's initial frame, loop window,
flags and indexed sample offsets. It follows the source frame direction and
no-loop behavior, and advances one source frame per game-area update. The rig follows the active normal-fist animated-part order in `mario_geo_body`:
root, butt, torso, neck, left shoulder/arm/forearm/hand, right
shoulder/arm/forearm/hand, then the left and right thigh/leg/foot chains.
The OBJ has separate fist meshes, so the hand nodes are animated rather than
folded into the forearms. The OBJ coordinate basis is converted from the SM64
model basis before applying Euler rotations.

Selected actions include idle (`0xC3`), walking (`0x48`), running (`0x72`),
single jump (`0x4D`), fall (`0x4E`), general landing (`0x57`) and sidesteps.
This remains a targeted port of the main gameplay actions, not every
cinematic, swimming, climbing, object-carrying or damage animation.
