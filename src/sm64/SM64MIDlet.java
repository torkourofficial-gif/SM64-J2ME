package sm64;

import java.io.InputStream;
import java.util.Vector;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Graphics;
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
        private Graphics3D renderer;
        private World world;
        private Camera camera;
        private Group mario;
        private float x, z, y, verticalSpeed;
        private float yaw;
        private boolean grounded = true;
        private int width, height;
        private String loadError;
        private String loadStage = "starting";

        Game() {
            setFullScreenMode(true);
            try {
                buildScene();
            } catch (Throwable e) {
                String message = e.getMessage();
                loadError = loadStage + ": " + e.getClass().getName();
                if (message != null && message.length() > 0) loadError += " - " + message;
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
                if (!paused && loadError == null) updateGame();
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

            loadStage = "creating floor mesh";
            world.addChild(makeFloor());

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
            Mesh marioMesh = MarioModel.createMesh(marioAppearance);
            mario = new Group();
            mario.addChild(marioMesh);
            world.addChild(mario);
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
            m.setColor(Material.AMBIENT, 0xFFFFFFFF);
            m.setColor(Material.DIFFUSE, 0xFF70A84B);
            a.setMaterial(m);
            PolygonMode pm = new PolygonMode();
            pm.setCulling(PolygonMode.CULL_NONE);
            a.setPolygonMode(pm);
            return new Mesh(vb, new IndexBuffer[] {triangles}, new Appearance[] {a});
        }

                private void updateGame() {
            float dx = 0.0f, dz = 0.0f;
            if (up) dz += 1.0f;
            if (down) dz -= 1.0f;
            if (left) dx -= 1.0f;
            if (right) dx += 1.0f;
            if (dx != 0.0f || dz != 0.0f) {
                float length = (float)Math.sqrt(dx * dx + dz * dz);
                dx /= length;
                dz /= length;
                x += dx * 0.075f;
                z += dz * 0.075f;
                if (Math.abs(dx) > Math.abs(dz)) yaw = dx > 0 ? 90.0f : -90.0f;
                else yaw = dz > 0 ? 0.0f : 180.0f;
            }

            if (jump && grounded) {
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
                }
            }

            mario.setTranslation(x, y, z);
            mario.setOrientation(yaw, 0.0f, 1.0f, 0.0f);
            updateCamera();
        }

        private void updateCamera() {
            double a = yaw * 0.0174532925;
            float cx = x - (float)Math.sin(a) * 4.2f;
            float cz = z - (float)Math.cos(a) * 4.2f;
            Transform view = new Transform();
            view.postRotate(180.0f + yaw, 0.0f, 1.0f, 0.0f);
            view.postRotate(-14.0f, 1.0f, 0.0f, 0.0f);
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
            if (keyCode == '8') up = value;
            else if (keyCode == '2') down = value;
            else if (keyCode == '4') left = value;
            else if (keyCode == '6') right = value;
            else if (keyCode == '5' || keyCode == ' ' || keyCode == -5) jump = value;
            else {
                try {
                    int action = getGameAction(keyCode);
                    if (action == UP) up = value;
                    else if (action == DOWN) down = value;
                    else if (action == LEFT) left = value;
                    else if (action == RIGHT) right = value;
                    else if (action == FIRE) jump = value;
                } catch (IllegalArgumentException ignored) {}
            }
        }

        protected void paint(Graphics g) {
            if (loadError != null) {
                g.setColor(0x101820);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(0xFFFFFF);
                g.drawString("SM64-J2ME", 8, 8, Graphics.TOP | Graphics.LEFT);
                g.drawString("Could not load:", 8, 34, Graphics.TOP | Graphics.LEFT);
                int y = 52;
                int maxChars = (getWidth() - 16) / 6;
                if (maxChars < 8) maxChars = 8;
                int pos = 0;
                while (pos < loadError.length() && y < getHeight() - 12) {
                    int end = pos + maxChars;
                    if (end > loadError.length()) end = loadError.length();
                    g.drawString(loadError.substring(pos, end), 8, y,
                            Graphics.TOP | Graphics.LEFT);
                    pos = end;
                    y += 16;
                }
                return;
            }
            if (renderer == null || world == null) return;
            try {
                renderer.bindTarget(g);
                renderer.setViewport(0, 0, getWidth(), getHeight());
                renderer.render(world);
            } catch (Exception e) {
                g.setColor(0xFFFFFF);
                g.drawString("3D render error: " + e.toString(), 2, 2,
                        Graphics.TOP | Graphics.LEFT);
            } finally {
                try { renderer.releaseTarget(); } catch (Exception ignored) {}
            }
            g.setColor(0xFFFFFFFF);
            g.drawString("SM64-J2ME  |  8/2/4/6 move  5 jump",
                    3, 2, Graphics.TOP | Graphics.LEFT);
        }
    }

}
