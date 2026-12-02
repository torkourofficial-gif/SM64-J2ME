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

        Game() {
            setFullScreenMode(true);
            try {
                buildScene();
            } catch (Exception e) {
                loadError = e.toString();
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
            renderer = Graphics3D.getInstance();
            world = new World();
            Background bg = new Background();
            bg.setColor(0x78B9E8);
            bg.setDepthClearEnable(true);
            world.setBackground(bg);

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

            world.addChild(makeFloor());

            Image textureImage = Image.createImage("/mariotex.png");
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

            Mesh marioMesh = loadOBJ("/mario.obj", marioAppearance);
            mario = new Group();
            mario.addChild(marioMesh);
            world.addChild(mario);
            updateCamera();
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

        private String readOBJLine(InputStream in) throws Exception {
            StringBuffer line = new StringBuffer();
            int ch;
            while ((ch = in.read()) != -1) {
                if (ch == 10) break;
                if (ch != 13) line.append((char)ch);
            }
            if (ch == -1 && line.length() == 0) return null;
            return line.toString();
        }

        private String nextToken(String line, int[] cursor) {
            int length = line.length();
            while (cursor[0] < length && line.charAt(cursor[0]) <= ' ')
                cursor[0]++;
            if (cursor[0] >= length) return null;
            int begin = cursor[0];
            while (cursor[0] < length && line.charAt(cursor[0]) > ' ')
                cursor[0]++;
            return line.substring(begin, cursor[0]);
        }

        private Mesh loadOBJ(String path, Appearance appearance) throws Exception {
            InputStream in = getClass().getResourceAsStream(path);
            if (in == null) throw new Exception("Missing resource: " + path);
            Vector vertices = new Vector();
            Vector texCoords = new Vector();
            Vector vertexNormals = new Vector();
            Vector faces = new Vector();
            String line;
            while ((line = readOBJLine(in)) != null) {
                line = line.trim();
                if (line.length() == 0 || line.charAt(0) == '#') continue;
                int[] cursor = new int[] {0};
                String kind = nextToken(line, cursor);
                if ("v".equals(kind)) {
                    float[] v = new float[3];
                    v[0] = Float.parseFloat(nextToken(line, cursor));
                    v[1] = Float.parseFloat(nextToken(line, cursor));
                    v[2] = Float.parseFloat(nextToken(line, cursor));
                    vertices.addElement(v);
                } else if ("vt".equals(kind)) {
                    float[] uv = new float[2];
                    uv[0] = Float.parseFloat(nextToken(line, cursor));
                    uv[1] = Float.parseFloat(nextToken(line, cursor));
                    texCoords.addElement(uv);
                } else if ("vn".equals(kind)) {
                    float[] normal = new float[3];
                    normal[0] = Float.parseFloat(nextToken(line, cursor));
                    normal[1] = Float.parseFloat(nextToken(line, cursor));
                    normal[2] = Float.parseFloat(nextToken(line, cursor));
                    vertexNormals.addElement(normal);
                } else if ("f".equals(kind)) {
                    Vector faceVertices = new Vector();
                    Vector faceTexCoords = new Vector();
                    Vector faceNormals = new Vector();
                    String token;
                    while ((token = nextToken(line, cursor)) != null) {
                        int slash1 = token.indexOf('/');
                        int slash2 = token.indexOf('/', slash1 + 1);
                        if (slash1 <= 0 || slash2 < 0)
                            throw new Exception("Invalid OBJ face: " + token);
                        int vi = Integer.parseInt(token.substring(0, slash1)) - 1;
                        int ti = Integer.parseInt(token.substring(slash1 + 1, slash2)) - 1;
                        int ni = Integer.parseInt(token.substring(slash2 + 1)) - 1;
                        faceVertices.addElement(new Integer(vi));
                        faceTexCoords.addElement(new Integer(ti));
                        faceNormals.addElement(new Integer(ni));
                    }
                    int count = faceVertices.size();
                    int[] vi = new int[count];
                    int[] ti = new int[count];
                    int[] ni = new int[count];
                    for (int i = 0; i < count; i++) {
                        vi[i] = ((Integer)faceVertices.elementAt(i)).intValue();
                        ti[i] = ((Integer)faceTexCoords.elementAt(i)).intValue();
                        ni[i] = ((Integer)faceNormals.elementAt(i)).intValue();
                    }
                    if (count >= 3) faces.addElement(new Face(vi, ti, ni));
                }
            }
            in.close();

            if (vertices.size() == 0 || faces.size() == 0 || texCoords.size() == 0)
                throw new Exception("Mario OBJ has no usable geometry/UVs");

            float minX = 99999, minY = 99999, minZ = 99999;
            float maxX = -99999, maxY = -99999, maxZ = -99999;
            for (int i = 0; i < vertices.size(); i++) {
                float[] v = (float[])vertices.elementAt(i);
                if (v[0] < minX) minX = v[0];
                if (v[0] > maxX) maxX = v[0];
                if (v[1] < minY) minY = v[1];
                if (v[1] > maxY) maxY = v[1];
                if (v[2] < minZ) minZ = v[2];
                if (v[2] > maxZ) maxZ = v[2];
            }

            int vertexCount = 0;
            for (int i = 0; i < faces.size(); i++) {
                Face f = (Face)faces.elementAt(i);
                vertexCount += (f.v.length - 2) * 3;
            }
            if (vertexCount > 32760) throw new Exception("Mario OBJ is too large");

            short[] p = new short[vertexCount * 3];
            short[] uv = new short[vertexCount * 2];
            byte[] normalData = new byte[vertexCount * 3];
            int[] indices = new int[vertexCount];
            float scale = 1.65f / (maxY - minY);
            int at = 0;
            for (int i = 0; i < faces.size(); i++) {
                Face f = (Face)faces.elementAt(i);
                for (int tri = 1; tri < f.v.length - 1; tri++) {
                    int c0 = 0;
                    int c1 = tri;
                    int c2 = tri + 1;
                    for (int c = 0; c < 3; c++) {
                        int corner = c == 0 ? c0 : (c == 1 ? c1 : c2);
                        float[] v = (float[])vertices.elementAt(f.v[corner]);
                        float[] t = (float[])texCoords.elementAt(f.t[corner]);
                        float[] normal = (float[])vertexNormals.elementAt(f.n[corner]);
                        p[at * 3] = (short)((v[0] - (minX + maxX) * 0.5f) * scale * 1000.0f);
                        p[at * 3 + 1] = (short)((v[1] - minY) * scale * 1000.0f);
                        p[at * 3 + 2] = (short)((v[2] - (minZ + maxZ) * 0.5f) * scale * 1000.0f);
                        uv[at * 2] = (short)(t[0] * 10000.0f);
                        uv[at * 2 + 1] = (short)(t[1] * 10000.0f);
                        normalData[at * 3] = (byte)(normal[0] * 127.0f);
                        normalData[at * 3 + 1] = (byte)(normal[1] * 127.0f);
                        normalData[at * 3 + 2] = (byte)(normal[2] * 127.0f);
                        indices[at] = at;
                        at++;
                    }
                }
            }

            VertexArray positions = new VertexArray(vertexCount, 3, 2);
            positions.set(0, vertexCount, p);
            VertexArray texArray = new VertexArray(vertexCount, 2, 2);
            texArray.set(0, vertexCount, uv);
            VertexArray normalArray = new VertexArray(vertexCount, 3, 1);
            normalArray.set(0, vertexCount, normalData);
            VertexBuffer vb = new VertexBuffer();
            vb.setPositions(positions, 0.001f, null);
            vb.setNormals(normalArray);
            vb.setTexCoords(0, texArray, 0.0001f, null);
            int[] strips = new int[vertexCount / 3];
            for (int i = 0; i < strips.length; i++) strips[i] = 3;
            TriangleStripArray triangles = new TriangleStripArray(indices, strips);
            return new Mesh(vb, new IndexBuffer[] {triangles},
                    new Appearance[] {appearance});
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
                g.drawString(loadError, 8, 52, Graphics.TOP | Graphics.LEFT);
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

    private static final class Face {
        int[] v;
        int[] t;
        int[] n;
        Face(int[] vertices, int[] tex, int[] normals) {
            v = vertices; t = tex; n = normals;
        }
    }
}
