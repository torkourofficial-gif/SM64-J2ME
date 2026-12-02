# SM64-J2ME

A small Java ME / M3G prototype that puts Mario in a third-person 3D scene.

## Current prototype

- Loads the Mario OBJ model from `mario.obj` and maps `mariotex.png` using the OBJ UV coordinates.
- Builds the mesh at runtime with JSR-184 (M3G); there are no pre-generated `.m3g` files.
- Third-person camera follows Mario and stays behind his facing direction.
- Basic ground movement, turning, jumping and gravity.
- Articulated Mario rig (torso, head/cap, upper/lower arms, thighs, shins and shoes).
- Lightweight idle, walk, run, backward, turn, jump, fall and landing animations driven by the movement state.
- One Java source file by design: `src/sm64/SM64MIDlet.java`. The MIDlet, Canvas, game loop, controller, camera, scene setup and OBJ loader are inner classes / methods in that file.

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
