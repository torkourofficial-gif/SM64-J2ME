package sm64;

/**
 * Animation clips authored for this project's 15-joint Mario rig.
 *
 * The old source animation channels belonged to a different hierarchy and
 * were being applied directly to this model. These poses are generated for
 * the local pivots in MarioModel.createRig(): butt, torso, neck, both arm
 * chains, and both leg chains.
 *
 * Values returned by sample() are signed 16-bit turns where 65536 = 360 deg.
 * All calculations are bounded and allocation-free for CLDC/J2ME.
 */
final class MarioAnimationData {
    static final int IDLE_FRAMES = 30;
    static final int WALK_FRAMES = 24;
    static final int RUN_FRAMES = 20;
    static final int JUMP_FRAMES = 12;
    static final int LAND_FRAMES = 8;
    static final int FALL_FRAMES = 16;
    static final int TURN_LEFT_FRAMES = 24;
    static final int TURN_RIGHT_FRAMES = 24;

    private static final float RAD = 0.0174532925f;
    private static final float TO_TURN = 182.04445f;

    static int frameCount(int action) {
        switch (action) {
            case MarioModel.ANIM_WALK:
            case MarioModel.ANIM_BACKWARD: return WALK_FRAMES;
            case MarioModel.ANIM_RUN: return RUN_FRAMES;
            case MarioModel.ANIM_JUMP: return JUMP_FRAMES;
            case MarioModel.ANIM_LAND: return LAND_FRAMES;
            case MarioModel.ANIM_FALL: return FALL_FRAMES;
            case MarioModel.ANIM_TURN_LEFT:
            case MarioModel.ANIM_TURN_RIGHT: return TURN_LEFT_FRAMES;
            default: return IDLE_FRAMES;
        }
    }

    private static float wave(float phase) {
        return (float)Math.sin((double)phase);
    }

    private static float clamp01(float value) {
        if (value < 0.0f) return 0.0f;
        if (value > 1.0f) return 1.0f;
        return value;
    }

    private static float smooth(float value) {
        value = clamp01(value);
        return value * value * (3.0f - 2.0f * value);
    }

    private static void put(short[] out, int joint,
                            float rx, float ry, float rz) {
        int p = joint * 3;
        out[p] = (short)(rx * TO_TURN);
        out[p + 1] = (short)(ry * TO_TURN);
        out[p + 2] = (short)(rz * TO_TURN);
    }

    static void sample(int action, int frame, short[] out) {
        for (int i = 0; i < 45; i++) out[i] = 0;

        int count = frameCount(action);
        if (count < 1) count = 1;
        if (frame < 0) frame = 0;
        if (action == MarioModel.ANIM_WALK
                || action == MarioModel.ANIM_RUN
                || action == MarioModel.ANIM_BACKWARD) {
            frame %= count;
        } else if (frame >= count) {
            frame = count - 1;
        }

        float t = (float)frame / (float)count;
        float phase = t * 6.2831853f;
        float s = wave(phase);
        float c = wave(phase + 1.5707963f);

        if (action == MarioModel.ANIM_WALK
                || action == MarioModel.ANIM_BACKWARD
                || action == MarioModel.ANIM_RUN) {
            boolean running = action == MarioModel.ANIM_RUN;
            boolean backward = action == MarioModel.ANIM_BACKWARD;
            float stride = running ? 38.0f : 25.0f;
            float knee = running ? 43.0f : 27.0f;
            float armSwing = running ? 31.0f : 20.0f;
            float bounce = running ? 0.045f : 0.018f;
            float legA = s * stride;
            float legB = -legA;

            if (backward) {
                legA = -legA * 0.72f;
                legB = -legB * 0.72f;
                armSwing *= 0.55f;
                knee *= 0.72f;
            }

            // Pelvis and torso counter-rotate slightly to keep the gait alive.
            put(out, 0, c * bounce * 95.0f, s * 2.0f, 0.0f);
            put(out, 1, Math.abs(s) * (running ? -5.0f : -2.0f),
                    -s * (running ? 5.0f : 3.0f), c * 2.0f);
            put(out, 2, -Math.abs(s) * 2.0f, s * 1.5f, 0.0f);

            // Arm order: left upper/forearm/hand, right upper/forearm/hand.
            put(out, 3, -legA * armSwing / stride, 0.0f, c * 2.0f);
            put(out, 4, running ? 18.0f + Math.max(0.0f, -s) * 20.0f
                                : 8.0f + Math.max(0.0f, -s) * 12.0f,
                    0.0f, 0.0f);
            put(out, 5, 0.0f, 0.0f, 0.0f);
            put(out, 6, legA * armSwing / stride, 0.0f, -c * 2.0f);
            put(out, 7, running ? 18.0f + Math.max(0.0f, s) * 20.0f
                                : 8.0f + Math.max(0.0f, s) * 12.0f,
                    0.0f, 0.0f);
            put(out, 8, 0.0f, 0.0f, 0.0f);

            // Left and right leg chains. Knees bend on the recovery swing.
            put(out, 9, legA, 0.0f, 0.0f);
            put(out, 10, Math.max(0.0f, -s) * knee, 0.0f, 0.0f);
            put(out, 11, -Math.max(0.0f, -s) * (running ? 28.0f : 13.0f),
                    0.0f, 0.0f);
            put(out, 12, legB, 0.0f, 0.0f);
            put(out, 13, Math.max(0.0f, s) * knee, 0.0f, 0.0f);
            put(out, 14, -Math.max(0.0f, s) * (running ? 28.0f : 13.0f),
                    0.0f, 0.0f);
            return;
        }

        if (action == MarioModel.ANIM_JUMP) {
            // Anticipation -> tucked ascent -> open airborne pose.
            float u = (float)frame / (float)(JUMP_FRAMES - 1);
            float crouch = 1.0f - smooth(u * 3.0f);
            float tuck = smooth((u - 0.12f) / 0.55f);
            float open = smooth((u - 0.62f) / 0.38f);
            put(out, 0, -9.0f * crouch + 4.0f * tuck, 0.0f, 0.0f);
            put(out, 1, 5.0f * crouch - 7.0f * tuck, 0.0f, 0.0f);
            put(out, 2, -4.0f * crouch + 3.0f * tuck, 0.0f, 0.0f);
            put(out, 3, -18.0f - 35.0f * tuck + 10.0f * open, 0.0f, -8.0f);
            put(out, 4, 15.0f + 22.0f * tuck, 0.0f, 0.0f);
            put(out, 6, -18.0f - 35.0f * tuck + 10.0f * open, 0.0f, 8.0f);
            put(out, 7, 15.0f + 22.0f * tuck, 0.0f, 0.0f);
            put(out, 9, -12.0f - 38.0f * tuck, 0.0f, 0.0f);
            put(out, 10, 12.0f + 45.0f * tuck, 0.0f, 0.0f);
            put(out, 11, -8.0f - 18.0f * tuck, 0.0f, 0.0f);
            put(out, 12, -12.0f - 38.0f * tuck, 0.0f, 0.0f);
            put(out, 13, 12.0f + 45.0f * tuck, 0.0f, 0.0f);
            put(out, 14, -8.0f - 18.0f * tuck, 0.0f, 0.0f);
            return;
        }

        if (action == MarioModel.ANIM_LAND) {
            float u = (float)frame / (float)(LAND_FRAMES - 1);
            float crouch = 1.0f - smooth(u);
            put(out, 0, -16.0f * crouch, 0.0f, 0.0f);
            put(out, 1, 11.0f * crouch, 0.0f, 0.0f);
            put(out, 2, -5.0f * crouch, 0.0f, 0.0f);
            put(out, 3, -24.0f * crouch, 0.0f, -9.0f);
            put(out, 4, 18.0f * crouch, 0.0f, 0.0f);
            put(out, 6, -24.0f * crouch, 0.0f, 9.0f);
            put(out, 7, 18.0f * crouch, 0.0f, 0.0f);
            put(out, 9, 27.0f * crouch, 0.0f, 0.0f);
            put(out, 10, 38.0f * crouch, 0.0f, 0.0f);
            put(out, 11, -15.0f * crouch, 0.0f, 0.0f);
            put(out, 12, 27.0f * crouch, 0.0f, 0.0f);
            put(out, 13, 38.0f * crouch, 0.0f, 0.0f);
            put(out, 14, -15.0f * crouch, 0.0f, 0.0f);
            return;
        }

        if (action == MarioModel.ANIM_FALL) {
            float drift = wave(phase);
            put(out, 1, -8.0f + drift * 2.0f, 0.0f, drift * 1.5f);
            put(out, 2, 4.0f - drift, 0.0f, 0.0f);
            put(out, 3, -48.0f + drift * 5.0f, 0.0f, -22.0f);
            put(out, 4, 12.0f + Math.max(0.0f, drift) * 5.0f, 0.0f, 0.0f);
            put(out, 6, -48.0f - drift * 5.0f, 0.0f, 22.0f);
            put(out, 7, 12.0f + Math.max(0.0f, -drift) * 5.0f, 0.0f, 0.0f);
            put(out, 9, -18.0f + drift * 4.0f, 0.0f, 0.0f);
            put(out, 10, 24.0f + Math.max(0.0f, drift) * 5.0f, 0.0f, 0.0f);
            put(out, 12, -18.0f - drift * 4.0f, 0.0f, 0.0f);
            put(out, 13, 24.0f + Math.max(0.0f, -drift) * 5.0f, 0.0f, 0.0f);
            return;
        }

        if (action == MarioModel.ANIM_TURN_LEFT
                || action == MarioModel.ANIM_TURN_RIGHT) {
            float direction = action == MarioModel.ANIM_TURN_LEFT ? 1.0f : -1.0f;
            float u = (float)frame / (float)(TURN_LEFT_FRAMES - 1);
            float turn = wave(u * 3.1415926f);
            put(out, 0, 0.0f, direction * turn * 5.0f, 0.0f);
            put(out, 1, 0.0f, direction * turn * 17.0f, 0.0f);
            put(out, 2, 0.0f, -direction * turn * 12.0f, 0.0f);
            put(out, 3, -8.0f - turn * 7.0f, 0.0f, -direction * 5.0f);
            put(out, 6, -8.0f - turn * 7.0f, 0.0f, direction * 5.0f);
            put(out, 9, -turn * 4.0f, 0.0f, 0.0f);
            put(out, 12, turn * 4.0f, 0.0f, 0.0f);
            return;
        }

        // Idle: subtle breathing, a small head glance, and relaxed hands.
        float breath = wave(phase);
        float glance = wave(phase * 0.5f + 0.8f);
        put(out, 0, breath * 0.8f, 0.0f, 0.0f);
        put(out, 1, -1.2f + breath * 1.2f, 0.0f, breath * 0.5f);
        put(out, 2, -breath * 0.7f, glance * 2.0f, 0.0f);
        put(out, 3, -5.0f + breath * 1.2f, 0.0f, -2.0f);
        put(out, 4, 7.0f + breath * 1.0f, 0.0f, 0.0f);
        put(out, 6, -5.0f + breath * 1.2f, 0.0f, 2.0f);
        put(out, 7, 7.0f + breath * 1.0f, 0.0f, 0.0f);
        put(out, 9, -1.0f, 0.0f, 0.0f);
        put(out, 12, -1.0f, 0.0f, 0.0f);
    }

    private MarioAnimationData() {}
}
