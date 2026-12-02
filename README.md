# SM64-J2ME

A small Java ME / M3G prototype that puts Mario in a third-person 3D scene.

## Current prototype

- Mario's OBJ-derived geometry and UVs are embedded as compact Java data.
- Mario's body is split using the 12 actual disconnected triangle components found in the original `mario_body` OBJ object; the old arbitrary contiguous face ranges are no longer used.
- Each part's pivot is calculated from that component's embedded vertex bounds. Vertices stay in their original model-space positions at rest, using a matching local mesh offset and parent-relative joint translation.
- The articulated node tree follows the original SM64 GeoLayout: butt → torso → neck/arms, with both leg chains branching from the butt. Each animated joint has a separate translation pivot and rotation-only child, so applying an animation transform cannot erase its bind-pose position. The cap and gloves remain attached to their corresponding parts. The 470 body triangles are partitioned exactly once (no missing or duplicated faces).
- Animation poses are sampled from the original SM64 animation channel tables, converted into compact hexadecimal Java tables for CLDC. No `SkinnedMesh`, external DAT file, or runtime parser is used.
- Included original actions: idle (`0xC5`), walking (`0x48`), running (`0x72`), single jump (`0x4D`), jump landing (`0x4E`), general fall (`0x56`), and head turns (`0xC3` / `0xC4`). Backward movement replays the walking cycle in reverse.
- On an action change, the selected clip is baked into a reusable cache of per-frame M3G joint transforms. During normal updates the game only selects the 15 transforms for the current frame; it does not rebuild 45 rotations every tick. Original SM64 frame timing is retained without an invented easing filter.
- Third-person camera, basic movement, turning, jumping and gravity.

The game loop and scene live in `src/sm64/SM64MIDlet.java`; the compact mesh and articulated rig live in `src/sm64/MarioModel.java`; the converted animation tables live in `src/sm64/MarioAnimationData.java`.

## Controls

| Key | Action |
| --- | --- |
| 8 / Up | Move backward |
| 2 / Down | Move forward |
| 4 | Move right |
| 6 | Move left |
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

## Animation conversion notes

The source tables are taken from the SM64 animation data set and sampled with the original per-channel index/offset rules. The 15 body joints map to butt, torso, neck, left arm/forearm/hand, right arm/forearm/hand, left thigh/leg/foot and right thigh/leg/foot. The additional face and wing channels are intentionally not used by this model. Original per-joint XYZ rotations are retained; the root translation remains controlled by the game's movement controller. The GeoLayout parent/child topology is reproduced, while local pivot values stay in the converted OBJ coordinate space and still need visual calibration against the original model.

The converted source tables are stored as short hexadecimal string chunks so Java methods remain below the JVM bytecode size limit and no large resource parsing is required on the phone. A single 77-frame × 15-joint transform cache is reused when switching clips, keeping the runtime allocation bounded. The source data is from the [sm64js animation tables](https://github.com/sm64js/sm64js/blob/vanilla/src/actors/mario/marioAnimData.js) and the joint layout follows [Mario's original GeoLayout](https://github.com/n64decomp/sm64/blob/master/actors/mario/geo.inc.c).
