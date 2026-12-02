package sm64;

import java.io.InputStream;

/**
 * Compact reader for selected original SM64 animation channels.
 * Data is stored as signed 16-bit samples in /sm64/marioanim.dat.
 */
final class MarioAnimationData {
    static final class Animation {
        final int id;
        final int flags;
        final int startFrame;
        final int endFrame;
        final short[] indices;
        final short[] values;

        Animation(int id, int flags, int startFrame, int endFrame,
                  short[] indices, short[] values) {
            this.id = id;
            this.flags = flags;
            this.startFrame = startFrame;
            this.endFrame = endFrame;
            this.indices = indices;
            this.values = values;
        }

        int sample(int channel, int frame) {
            int pair = channel * 2;
            if (pair < 0 || pair + 1 >= indices.length) return 0;
            int count = indices[pair] & 65535;
            int start = indices[pair + 1] & 65535;
            if (count <= 0) return 0;
            int index = start + (frame < count ? frame : count - 1);
            if (index < 0 || index >= values.length) return 0;
            return values[index];
        }
    }

    static Animation load(int id) {
        InputStream in = null;
        try {
            in = MarioAnimationData.class.getResourceAsStream("/sm64/marioanim.dat");
            if (in == null) return null;
            String line;
            while ((line = readLine(in)) != null) {
                int p1 = line.indexOf('|');
                if (p1 < 0) continue;
                int found = Integer.parseInt(line.substring(0, p1));
                if (found != id) continue;

                int p2 = line.indexOf('|', p1 + 1);
                int p3 = line.indexOf('|', p2 + 1);
                int p4 = line.indexOf('|', p3 + 1);
                int p5 = line.indexOf('|', p4 + 1);
                if (p2 < 0 || p3 < 0 || p4 < 0 || p5 < 0) return null;

                int flags = Integer.parseInt(line.substring(p1 + 1, p2));
                int start = Integer.parseInt(line.substring(p2 + 1, p3));
                int end = Integer.parseInt(line.substring(p3 + 1, p4));
                short[] indices = decode(line.substring(p4 + 1, p5));
                short[] values = decode(line.substring(p5 + 1));
                return new Animation(id, flags, start, end, indices, values);
            }
        } catch (Exception ignored) {
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
        }
        return null;
    }

    private static String readLine(InputStream in) throws Exception {
        StringBuffer line = new StringBuffer();
        int c;
        while ((c = in.read()) != -1) {
            if (c == 10) break;
            if (c != 13) line.append((char)c);
        }
        if (c == -1 && line.length() == 0) return null;
        return line.toString();
    }

    private static short[] decode(String hex) {
        int count = hex.length() / 4;
        short[] result = new short[count];
        for (int i = 0; i < count; i++) {
            int p = i * 4;
            int value = (digit(hex.charAt(p)) << 12)
                    | (digit(hex.charAt(p + 1)) << 8)
                    | (digit(hex.charAt(p + 2)) << 4)
                    | digit(hex.charAt(p + 3));
            result[i] = (short)value;
        }
        return result;
    }

    private static int digit(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        return c - 'a' + 10;
    }

    private MarioAnimationData() {}
}
