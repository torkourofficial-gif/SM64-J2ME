# SM64-J2ME

A small Java ME / M3G prototype that puts Mario in a third-person 3D scene.

## Current prototype

- Mario's OBJ-derived geometry and UVs are embedded as compact Java data.
- The complete character is rendered as **one M3G `SkinnedMesh`**, with one shared vertex buffer and separate material submeshes for the gloves, body and cap.
- A 15-joint hierarchy follows the original Mario body layout: pelvis, torso, neck, shoulder/elbow/wrist chains and hip/knee/ankle chains.
- Vertex weights are shared across adjacent bones at joints. Vertices near shoulders, elbows, hips and knees blend between the two connected bones instead of being rigidly split into independent meshes.
- Bone transforms preserve their bind translations and support rotation and non-uniform scale.
- Idle, walk, run, backward walk, jump, fall, landing and turn poses are procedurally animated from scratch. Transitions are eased between actions; no imported animation table or external animation resource is required.
- Third-person camera, basic movement, turning, jumping and gravity.

The game loop and scene live in `src/sm64/SM64MIDlet.java`; the compact mesh, skin, skeleton and procedural pose player live in `src/sm64/MarioModel.java`.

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
- A runtime or emulator with JSR-184 (Mobile 3D Graphics API / M3G), including `SkinnedMesh`.
- The M3G API jar available to the compiler.

The project is intentionally a minimal starting point, not a complete Super Mario 64 port. Physics, collision, level geometry, sound and menus are still to be added.

## Building

The included Ant script expects a `build.properties` file in the project root. Copy `build.properties.example` to `build.properties` and set the paths for your Java ME MIDP and M3G API jars. Then run:

```sh
ant
```

If your NetBeans Mobility installation already manages the MIDP/M3G boot classpath, you can also add `src` as the source folder and keep the two resource files at the project root.

## Skinning and animation notes

The embedded position buffer is an expanded triangle list (2,256 vertices). Joint pivots are measured from the contact zones between the actual torso/head, shoulder, elbow, wrist, hip, knee and ankle geometry. The 15-joint hierarchy is attached beneath the `SkinnedMesh`. Vertices near a join share weights with the neighboring bone, and every vertex has at most two active influences to remain friendly to low-end M3G implementations.

The pose player uses coordinated sinusoidal cycles and held poses rather than the original SM64 keyframe tables. It is designed to approximate the silhouette and timing of Mario's familiar idle, walk/run, jump, fall and landing actions while remaining compatible with this OBJ's proportions. Fine-tuning still requires checking the deformed character in a real M3G runtime.
