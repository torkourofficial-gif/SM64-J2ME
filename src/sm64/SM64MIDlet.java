package sm64;

import java.io.InputStream;
import java.util.Vector;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Image;
import javax.microedition.m3g.*;

/**
 * Tiny Super Mario 64-style Java ME prototype.
 * Keep the game in one source file on purpose: MIDlet, game loop,
 * controls, camera, scene and OBJ loader are inner classes.
 */
public final class SM64MIDlet extends javax.microedition.midlet.MIDlet {
    private Game game;

    public void startApp() {
        if (game == null) {
            game = new Game();
        }
        Display.getDisplay(this).setCurrent(game);
        game.start();
    }

    public void pauseApp() {
        if (game != null) game.pause();
    }

    public void destroyApp(boolean unconditional) {
        if (game != null) game.stop();
        game = null;
    }

    private final class Game extends Canvas implements Runnable {
        private Thread thread;
        private boolean running;
        private boolean paused;
        private boolean up, down, left, right, jump;
        private boolean cameraUp, cameraDown, cameraLeft, cameraRight;
        private Graphics3D renderer;
        private World world;
        private Camera camera;
        private MarioModel.Rig mario;
        private int animationFrame;
        private int currentAnimation = -1;
        private int landingTicks;
        private float x, z, y, verticalSpeed;
        private float yaw;
        private float targetYaw;
        private float forwardVel;
        private float cameraYaw;
        private float cameraPitch;
        private boolean grounded = true;
        private int width, height;
        private String loadError;
        private String updateStage = "starting game update";
        private String loadStage = "starting";

        Game() {
            setFullScreenMode(true);
            try {
                buildScene();
            } catch (Throwable e) {
                captureError(loadStage, e);
            }
        }

        synchronized void start() {
            if (running) {
                paused = false;
                return;
            }
            if (thread != null) return;
            running = true;
            paused = false;
            thread = new Thread(this);
            thread.start();
        }

        synchronized void pause() {
            paused = true;
        }

        synchronized void stop() {
            running = false;
            paused = false;
            // CLDC does not guarantee the timed Thread.join(long) overload.
            // The loop exits by itself; run() clears the thread reference.
        }

        public void run() {
            while (running) {
                long frameStart = System.currentTimeMillis();
                if (!paused && loadError == null) {
                    try {
                        updateGame();
                    } catch (Throwable e) {
                        captureError("game update: " + updateStage, e);
                    }
                }
                repaint();
                serviceRepaints();
                long wait = 33 - (System.currentTimeMillis() - frameStart);
                if (wait > 0) {
                    try { Thread.sleep(wait); } catch (InterruptedException ignored) {}
                }
            }
            synchronized (this) {
                if (thread == Thread.currentThread()) thread = null;
            }
        }

        private void buildScene() throws Exception {
            loadStage = "M3G Graphics3D";
            renderer = Graphics3D.getInstance();
            loadStage = "creating World";
            world = new World();
            Background bg = new Background();
            bg.setColor(0x78B9E8);
            bg.setDepthClearEnable(true);
            world.setBackground(bg);

            loadStage = "creating Camera";
            camera = new Camera();
            camera.setPerspective(58.0f, 1.0f, 0.1f, 100.0f);
            // The active camera must also belong to this World scene graph.
            world.addChild(camera);
            world.setActiveCamera(camera);

            Light ambient = new Light();
            ambient.setMode(Light.AMBIENT);
            ambient.setColor(0xFFFFFFFF);
            ambient.setIntensity(1.0f);
            world.addChild(ambient);

            Light sun = new Light();
            sun.setMode(Light.DIRECTIONAL);
            sun.setColor(0xFFFFFFFF);
            sun.setIntensity(0.85f);
            Transform sunTransform = new Transform();
            sunTransform.postRotate(-45.0f, 1.0f, 0.0f, 0.0f);
            sun.setTransform(sunTransform);
            world.addChild(sun);

            loadStage = "creating grassy test area";
            world.addChild(makeFloor());
            addTestScenery();

            loadStage = "loading /sm64/mariotex.png";
            Image textureImage = Image.createImage("/sm64/mariotex.png");
            Image2D textureData = new Image2D(Image2D.RGBA, textureImage);
            Texture2D texture = new Texture2D(textureData);
            texture.setFiltering(Texture2D.FILTER_NEAREST, Texture2D.FILTER_NEAREST);
            texture.setWrapping(Texture2D.WRAP_CLAMP, Texture2D.WRAP_CLAMP);
            texture.setBlending(Texture2D.FUNC_MODULATE);

            Appearance marioAppearance = new Appearance();
            marioAppearance.setTexture(0, texture);
            Material material = new Material();
            material.setColor(Material.AMBIENT, 0xFFFFFFFF);
            material.setColor(Material.DIFFUSE, 0xFFFFFFFF);
            material.setColor(Material.EMISSIVE, 0x00000000);
            material.setShininess(12.0f);
            marioAppearance.setMaterial(material);
            PolygonMode marioPolygons = new PolygonMode();
            marioPolygons.setCulling(PolygonMode.CULL_NONE);
            marioPolygons.setShading(PolygonMode.SHADE_SMOOTH);
            marioAppearance.setPolygonMode(marioPolygons);

            loadStage = "building Mario mesh";
            mario = MarioModel.createRig(marioAppearance);
            world.addChild(mario.root);
            loadStage = "setting camera";
            updateCamera();
            loadStage = "ready";
        }

        private Mesh makeFloor() {
            short[] p = new short[] {
                -12000,0,-12000, 12000,0,-12000,
                -12000,0,12000, 12000,0,12000
            };
            VertexArray positions = new VertexArray(4, 3, 2);
            positions.set(0, 4, p);
            VertexArray normals = new VertexArray(4, 3, 1);
            normals.set(0, 4, new byte[] {
                0, 127, 0, 0, 127, 0, 0, 127, 0, 0, 127, 0
            });
            VertexBuffer vb = new VertexBuffer();
            vb.setPositions(positions, 0.001f, null);
            vb.setNormals(normals);
            int[] indices = new int[] {0, 2, 1, 1, 2, 3};
            int[] strips = new int[] {3, 3};
            TriangleStripArray triangles = new TriangleStripArray(indices, strips);
            Appearance a = new Appearance();
            Material m = new Material();
            // Ambient must be tinted too: the scene has a strong ambient light.
            // A white ambient material would wash the grass out to white.
            m.setColor(Material.AMBIENT, 0x70A84B);
            m.setColor(Material.DIFFUSE, 0x70A84B);
            a.setMaterial(m);
            PolygonMode pm = new PolygonMode();
            pm.setCulling(PolygonMode.CULL_NONE);
            a.setPolygonMode(pm);
            return new Mesh(vb, new IndexBuffer[] {triangles}, new Appearance[] {a});
        }

                /*
         * Small low-poly outdoor test area. Geometry is deliberately simple:
         * one grass plane and a limited number of colored box meshes.
         */
        private void addTestScenery() {
            addBox(-1.8f, 0.012f, 2.0f, 1.1f, 0.018f, 3.2f, 0xFFB99A62);
            addBox(0.2f, 0.013f, 4.0f, 2.0f, 0.018f, 0.85f, 0xFFB99A62);
            addBox(2.0f, 0.014f, 2.2f, 0.9f, 0.018f, 2.6f, 0xFFB99A62);

            addBox(-3.4f, 0.12f, -1.8f, 0.42f, 0.24f, 0.38f, 0xFF858B88);
            addBox(3.1f, 0.10f, -2.4f, 0.34f, 0.20f, 0.30f, 0xFF9A9D91);
            addBox(-2.8f, 0.08f, 3.4f, 0.55f, 0.16f, 0.42f, 0xFF4D963F);
            addBox(3.4f, 0.09f, 3.0f, 0.60f, 0.18f, 0.48f, 0xFF438B38);

            addTree(-5.0f, -4.0f, 1.0f);
            addTree(4.8f, -5.5f, 0.9f);
            addTree(-5.4f, 4.8f, 0.85f);
            addTree(5.5f, 5.2f, 1.05f);
            addTree(0.0f, -8.0f, 1.15f);

            addFlower(-3.8f, 1.4f, 0xFFFFD84A);
            addFlower(3.8f, 0.4f, 0xFFFFF2E0);
            addFlower(-1.8f, 5.0f, 0xFFFF7D9B);
            addFlower(2.2f, 5.8f, 0xFFFFD84A);
            addFlower(5.0f, -1.2f, 0xFFFF7D9B);
        }

        private void addTree(float px, float pz, float size) {
            addBox(px, 0.62f * size, pz, 0.22f * size,
                    1.25f * size, 0.22f * size, 0xFF79502E);
            addBox(px, 1.65f * size, pz, 1.05f * size,
                    1.05f * size, 1.05f * size, 0xFF347D35);
            addBox(px - 0.42f * size, 1.38f * size, pz + 0.08f * size,
                    0.65f * size, 0.62f * size, 0.65f * size, 0xFF469642);
        }

        private void addFlower(float px, float pz, int color) {
            addBox(px, 0.10f, pz, 0.055f, 0.10f, 0.055f, 0xFF367D32);
            addBox(px, 0.21f, pz, 0.13f, 0.07f, 0.13f, color);
        }

        private void addBox(float px, float py, float pz,
                            float sx, float sy, float sz, int color) {
            Group item = new Group();
            item.addChild(makeBoxMesh(color));
            item.setScale(sx, sy, sz);
            item.setTranslation(px, py, pz);
            world.addChild(item);
        }

        private Mesh makeBoxMesh(int color) {
            short[] p = new short[] {
                -500,-500, 500,  500,-500, 500,  500, 500, 500, -500, 500, 500,
                 500,-500,-500, -500,-500,-500, -500, 500,-500,  500, 500,-500,
                -500,-500,-500, -500,-500, 500, -500, 500, 500, -500, 500,-500,
                 500,-500, 500,  500,-500,-500,  500, 500,-500,  500, 500, 500,
                -500, 500, 500,  500, 500, 500,  500, 500,-500, -500, 500,-500,
                -500,-500,-500,  500,-500,-500,  500,-500, 500, -500,-500, 500
            };
            byte[] n = new byte[] {
                 0,0,127, 0,0,127, 0,0,127, 0,0,127,
                 0,0,-127, 0,0,-127, 0,0,-127, 0,0,-127,
                -127,0,0, -127,0,0, -127,0,0, -127,0,0,
                 127,0,0, 127,0,0, 127,0,0, 127,0,0,
                 0,127,0, 0,127,0, 0,127,0, 0,127,0,
                 0,-127,0, 0,-127,0, 0,-127,0, 0,-127,0
            };
            VertexArray positions = new VertexArray(24, 3, 2);
            positions.set(0, 24, p);
            VertexArray normals = new VertexArray(24, 3, 1);
            normals.set(0, 24, n);
            VertexBuffer vb = new VertexBuffer();
            vb.setPositions(positions, 0.001f, null);
            vb.setNormals(normals);
            int[] indices = new int[] {
                0,1,2,3, 4,5,6,7, 8,9,10,11,
                12,13,14,15, 16,17,18,19, 20,21,22,23
            };
            int[] strips = new int[] {4,4,4,4,4,4};
            TriangleStripArray tris = new TriangleStripArray(indices, strips);
            Appearance appearance = new Appearance();
            Material material = new Material();
            // Match ambient tint to the face color so full ambient light
            // does not turn scenery into pale/white shapes.
            material.setColor(Material.AMBIENT, color & 0x00FFFFFF);
            material.setColor(Material.DIFFUSE, color & 0x00FFFFFF);
            material.setColor(Material.EMISSIVE, 0x00000000);
            appearance.setMaterial(material);
            PolygonMode pm = new PolygonMode();
            pm.setCulling(PolygonMode.CULL_NONE);
            appearance.setPolygonMode(pm);
            return new Mesh(vb, new IndexBuffer[] {tris},
                    new Appearance[] {appearance});
        }

        private void updateGame() {
            updateStage = "reading controls";
            // Camera controls are independent from Mario's movement and facing.
            if (cameraLeft) cameraYaw -= 2.5f;
            if (cameraRight) cameraYaw += 2.5f;
            if (cameraUp) cameraPitch -= 1.8f;
            if (cameraDown) cameraPitch += 1.8f;
            if (cameraPitch < -35.0f) cameraPitch = -35.0f;
            if (cameraPitch > 35.0f) cameraPitch = 35.0f;

            /*
             * Adaptation of SM64's intendedYaw / forwardVel movement:
             * - 2, 8, 4 and 6 select a movement heading relative to the camera.
             * - Mario turns toward that heading progressively (11.25 degrees/frame).
             * - When the requested direction is far from his current facing,
             *   he brakes first, turns, and only then accelerates into the new path.
             * - No atan/atan2 is used, keeping this CLDC-friendly.
             */
            updateStage = "calculating movement direction";
            boolean hasInput = up || down || left || right;
            float directionOffset = 0.0f;
            boolean reverse = false;

            if (hasInput) {
                if (up && !down) {
                    if (left && !right) directionOffset = 45.0f;
                    else if (right && !left) directionOffset = -45.0f;
                    else directionOffset = 0.0f;
                } else if (down && !up) {
                    if (left && !right) directionOffset = 135.0f;
                    else if (right && !left) directionOffset = -135.0f;
                    else {
                        // SM64-style backward input: keep Mario facing forward
                        // and move backward at a controlled speed.
                        directionOffset = 0.0f;
                        reverse = true;
                    }
                } else if (left && !right) {
                    directionOffset = 90.0f;
                } else if (right && !left) {
                    directionOffset = -90.0f;
                }
                targetYaw = cameraYaw + directionOffset;
                while (targetYaw < 0.0f) targetYaw += 360.0f;
                while (targetYaw >= 360.0f) targetYaw -= 360.0f;
            }

            updateStage = "calculating turn and speed";
            float yawDifference = targetYaw - yaw;
            while (yawDifference > 180.0f) yawDifference -= 360.0f;
            while (yawDifference < -180.0f) yawDifference += 360.0f;

            boolean mustTurnFirst = hasInput && !reverse &&
                    (yawDifference > 5.0f || yawDifference < -5.0f);

            if (mustTurnFirst) {
                // Brake before the turn, like SM64's turning-around action.
                if (forwardVel > 0.0f) {
                    forwardVel -= 2.0f;
                    if (forwardVel < 0.0f) forwardVel = 0.0f;
                } else if (forwardVel < 0.0f) {
                    forwardVel += 2.0f;
                    if (forwardVel > 0.0f) forwardVel = 0.0f;
                }
            }

            if (!mustTurnFirst || forwardVel == 0.0f) {
                if (yawDifference > 11.25f) yawDifference = 11.25f;
                if (yawDifference < -11.25f) yawDifference = -11.25f;
                yaw += yawDifference;
                while (yaw < 0.0f) yaw += 360.0f;
                while (yaw >= 360.0f) yaw -= 360.0f;
            }

            if (hasInput && !mustTurnFirst && !reverse) {
                // SM64's ground walking acceleration and speed cap.
                if (forwardVel < 0.0f) {
                    forwardVel += 1.5f;
                    if (forwardVel > 0.0f) forwardVel = 0.0f;
                } else if (forwardVel < 48.0f) {
                    // Full-input run cap from SM64 (48 forward velocity units).
                    forwardVel += 1.1f - forwardVel / 43.0f;
                    if (forwardVel > 48.0f) forwardVel = 48.0f;
                }
            } else if (hasInput && reverse) {
                if (forwardVel > 0.0f) {
                    forwardVel -= 1.5f;
                    if (forwardVel < 0.0f) forwardVel = 0.0f;
                } else if (forwardVel > -10.0f) {
                    forwardVel -= 0.7f;
                    if (forwardVel < -10.0f) forwardVel = -10.0f;
                }
            } else if (!hasInput) {
                if (forwardVel > 0.0f) {
                    forwardVel -= 1.0f;
                    if (forwardVel < 0.0f) forwardVel = 0.0f;
                } else if (forwardVel < 0.0f) {
                    forwardVel += 1.0f;
                    if (forwardVel > 0.0f) forwardVel = 0.0f;
                }
            }

            updateStage = "moving Mario and applying gravity";
            double moveAngle = yaw * 0.0174532925;
            float worldSpeed = forwardVel * 0.0024f;
            x += (float)Math.sin(moveAngle) * worldSpeed;
            z += (float)Math.cos(moveAngle) * worldSpeed;

            if (jump && grounded) {
                landingTicks = 0;
                verticalSpeed = 0.19f;
                grounded = false;
            }
            if (!grounded) {
                y += verticalSpeed;
                verticalSpeed -= 0.012f;
                if (y <= 0.0f) {
                    y = 0.0f;
                    verticalSpeed = 0.0f;
                    grounded = true;
                    landingTicks = MarioAnimationData.LAND_FRAMES;
                }
            }

            updateStage = "updating Mario transform";
            mario.root.setTranslation(x, y, z);
            mario.root.setOrientation(yaw, 0.0f, 1.0f, 0.0f);

            updateStage = "choosing Mario animation";
            int animation = MarioModel.ANIM_IDLE;
            if (landingTicks > 0) {
                animation = MarioModel.ANIM_LAND;
                landingTicks--;
            } else if (!grounded) {
                animation = verticalSpeed > 0.015f
                        ? MarioModel.ANIM_JUMP : MarioModel.ANIM_FALL;
            } else if (!hasInput) {
                // Switch to the original idle immediately when the player
                // releases the controls. Momentum may still decay for a few
                // frames, but it must not leave the run cycle frozen on screen.
                animation = MarioModel.ANIM_IDLE;
            } else if (mustTurnFirst) {
                animation = yawDifference >= 0.0f
                        ? MarioModel.ANIM_TURN_LEFT : MarioModel.ANIM_TURN_RIGHT;
            } else if (reverse || forwardVel < 0.0f) {
                animation = MarioModel.ANIM_BACKWARD;
            } else if (forwardVel > 27.0f) {
                animation = MarioModel.ANIM_RUN;
            } else {
                animation = MarioModel.ANIM_WALK;
            }

            // Each action advances through the original SM64 frame table.
            if (animation != currentAnimation) {
                currentAnimation = animation;
                animationFrame = 0;
            }

            // Render the initial SM64 frame first, then advance one source
            // frame for the next game-area update (same order as geo_update_animation_frame).
            updateStage = "animating articulated Mario parts";
            mario.animate(animation, animationFrame);
            if (animationFrame < 2000000000) animationFrame++;
            updateStage = "updating camera";
            updateCamera();
            updateStage = "ready";
        }

        private void updateCamera() {
            // Camera orbit is independent from Mario's body rotation.
            float viewYaw = cameraYaw;
            double a = viewYaw * 0.0174532925;
            float cx = x - (float)Math.sin(a) * 4.2f;
            float cz = z - (float)Math.cos(a) * 4.2f;
            Transform view = new Transform();
            view.postRotate(180.0f + viewYaw, 0.0f, 1.0f, 0.0f);
            view.postRotate(-14.0f + cameraPitch, 1.0f, 0.0f, 0.0f);
            camera.setTransform(view);
            camera.setTranslation(cx, y + 2.35f, cz);
        }

        protected void sizeChanged(int w, int h) {
            width = w;
            height = h;
            if (camera != null && h > 0) {
                camera.setPerspective(58.0f, (float)w / (float)h, 0.1f, 100.0f);
            }
        }

        protected void keyPressed(int keyCode) {
            setKey(keyCode, true);
        }

        protected void keyReleased(int keyCode) {
            setKey(keyCode, false);
        }

        private void setKey(int keyCode, boolean value) {
            if (keyCode == '2') up = value;
            else if (keyCode == '8') down = value;
            else if (keyCode == '4') left = value;
            else if (keyCode == '6') right = value;
            else if (keyCode == '5' || keyCode == ' ' || keyCode == -5) jump = value;
            else {
                try {
                    int action = getGameAction(keyCode);
                    if (action == UP) cameraUp = value;
                    else if (action == DOWN) cameraDown = value;
                    else if (action == LEFT) cameraLeft = value;
                    else if (action == RIGHT) cameraRight = value;
                    else if (action == FIRE) jump = value;
                } catch (IllegalArgumentException ignored) {}
            }
        }

        private void captureError(String stage, Throwable e) {
            String message = e.getMessage();
            loadError = stage + "\n" + e.getClass().getName();
            if (message != null && message.length() > 0) {
                loadError += "\n" + message;
            } else {
                loadError += "\n(no additional message)";
            }
        }

        private void drawErrorWindow(Graphics g) {
            int sw = getWidth();
            int sh = getHeight();
            int margin = 8;
            int panelW = sw - margin * 2;
            if (panelW > 300) panelW = 300;
            if (panelW < 40) panelW = sw;
            int panelX = (sw - panelW) / 2;
            int panelY = sh / 2 - 65;
            if (panelY < 4) panelY = 4;
            int innerX = panelX + 9;
            int textW = panelW - 18;
            Font font = Font.getDefaultFont();
            int lineH = font.getHeight() + 3;

            g.setColor(0x080D16);
            g.fillRect(0, 0, sw, sh);
            g.setColor(0x303030);
            g.fillRect(panelX + 2, panelY + 2, panelW, 132);
            g.setColor(0xD0D0D0);
            g.fillRect(panelX, panelY, panelW, 132);
            g.setColor(0x7D1010);
            g.fillRect(panelX, panelY, panelW, 23);
            g.setColor(0xFFFFFF);
            g.drawString("SM64-J2ME - ERROR", innerX, panelY + 4,
                    Graphics.TOP | Graphics.LEFT);

            g.setColor(0x202020);
            g.drawString("An exception occurred:", innerX, panelY + 30,
                    Graphics.TOP | Graphics.LEFT);

            int y = panelY + 49;
            int maxY = panelY + 111;
            String source = loadError == null ? "Unknown error" : loadError;
            int start = 0;
            while (start < source.length() && y + lineH <= maxY) {
                int newline = source.indexOf('\n', start);
                int segmentEnd = newline < 0 ? source.length() : newline;
                if (segmentEnd == start) {
                    y += lineH;
                    start++;
                    continue;
                }
                int pos = start;
                while (pos < segmentEnd && y + lineH <= maxY) {
                    int end = pos;
                    int lastSpace = -1;
                    while (end < segmentEnd) {
                        if (font.stringWidth(source.substring(pos, end + 1)) > textW) break;
                        if (source.charAt(end) == ' ') lastSpace = end;
                        end++;
                    }
                    if (end == pos) end++;
                    else if (end < segmentEnd && lastSpace >= pos) end = lastSpace + 1;
                    g.drawString(source.substring(pos, end), innerX, y,
                            Graphics.TOP | Graphics.LEFT);
                    pos = end;
                    while (pos < segmentEnd && source.charAt(pos) == ' ') pos++;
                    y += lineH;
                }
                start = segmentEnd + 1;
            }
            g.setColor(0x404040);
            g.drawString("Please send a photo of this window.",
                    innerX, panelY + 116, Graphics.TOP | Graphics.LEFT);
        }

        private String bit(boolean value) {
            return value ? "1" : "0";
        }

        private String animationName(int action) {
            if (action == MarioModel.ANIM_IDLE) return "IDLE";
            if (action == MarioModel.ANIM_WALK) return "WALK";
            if (action == MarioModel.ANIM_RUN) return "RUN";
            if (action == MarioModel.ANIM_BACKWARD) return "BACK";
            if (action == MarioModel.ANIM_JUMP) return "JUMP";
            if (action == MarioModel.ANIM_LAND) return "LAND";
            if (action == MarioModel.ANIM_FALL) return "FALL";
            if (action == MarioModel.ANIM_TURN_LEFT) return "TURN-L";
            if (action == MarioModel.ANIM_TURN_RIGHT) return "TURN-R";
            return "NONE";
        }

        protected void paint(Graphics g) {
            if (loadError != null) {
                drawErrorWindow(g);
                return;
            }
            if (renderer == null || world == null) return;
            try {
                renderer.bindTarget(g);
                renderer.setViewport(0, 0, getWidth(), getHeight());
                renderer.render(world);
            } catch (Throwable e) {
                captureError("3D rendering", e);
            } finally {
                try { renderer.releaseTarget(); } catch (Exception ignored) {}
            }
            if (loadError != null) {
                drawErrorWindow(g);
                return;
            }
            g.setColor(0xFFFFFFFF);
            g.drawString("SM64-J2ME  |  8/2/4/6 move  5 jump",
                    3, 2, Graphics.TOP | Graphics.LEFT);
            // Compact runtime diagnostics: confirms whether input and action
            // selection are reaching the animation system on real devices.
            g.setColor(0x101010);
            g.fillRect(2, getHeight() - 34, 178, 32);
            g.setColor(0xFFFFFF);
            g.drawString("ANIM: " + animationName(currentAnimation)
                    + "  F:" + animationFrame,
                    5, getHeight() - 32, Graphics.TOP | Graphics.LEFT);
            g.drawString("2:" + bit(up) + " 8:" + bit(down)
                    + " 4:" + bit(left) + " 6:" + bit(right)
                    + " J:" + bit(jump),
                    5, getHeight() - 17, Graphics.TOP | Graphics.LEFT);
        }
    }

}
