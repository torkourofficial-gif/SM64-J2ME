# SM64-J2ME

A small Java ME / M3G prototype that puts Mario in a third-person 3D scene.

## Current prototype

- Mario's OBJ-derived geometry and UVs are embedded as compact Java data.
- Mario is assembled from separate M3G meshes for the torso, head/cap, upper and lower arms, gloves, thighs, shins and shoes.
- Each mesh is attached to a hierarchy of `Group` pivots. Rotating a shoulder, elbow, hip or knee moves its child parts together without deforming the underlying vertex buffer.
- The gloves keep their separate white material; the remaining parts use Mario's texture.
- Idle, walk, run, backward walk, jump, fall, landing and turn poses are procedurally animated. Transitions are eased between actions; no imported animation table or external animation resource is required.
- Third-person camera, basic movement, turning, jumping and gravity.

The game loop and scene live in `src/sm64/SM64MIDlet.java`; the compact mesh, articulated part hierarchy and procedural pose player live in `src/sm64/MarioModel.java`.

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

## Articulation and animation notes

The character uses rigid, independently indexed mesh sections parented to pivot groups, rather than vertex skinning. This makes the joints predictable on M3G runtimes that do not correctly support `SkinnedMesh`. Upper and lower arms, thighs and shins rotate around their own pivots; the hands, gloves and shoes follow their respective child groups.

The pose player uses coordinated sinusoidal cycles and held poses to approximate Mario's familiar idle, walk/run, jump, fall and landing actions while remaining compatible with this OBJ's proportions. Fine-tuning still requires checking the character in the target M3G runtime.
