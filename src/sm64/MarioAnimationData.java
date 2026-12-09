package sm64;

/**
 * Procedural animation clips authored for this project's 15-joint Mario rig.
 * The channels are local XYZ rotations in SM64-style turn units.
 * All samples are allocation-free and compatible with CLDC/J2ME.
 */
final class MarioAnimationData {
    static final int IDLE_FRAMES = 30;
    static final int WALK_FRAMES = 24;
    static final int RUN_FRAMES = 20;
    static final int JUMP_FRAMES = 12;
    static final int LAND_FRAMES = 8;
    static final int FALL_FRAMES = 16;
    static final int TURN_LEFT_FRAMES = 8;
    static final int TURN_RIGHT_FRAMES = 8;

    private static final float TO_TURN = 182.04445f;
    private static final float PI2 = 6.2831853f;
    private static final float PI = 3.1415926f;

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

    private static float max0(float value) {
        return value > 0.0f ? value : 0.0f;
    }

    private static void put(short[] out, int joint,
                            float rx, float ry, float rz) {
        int p = joint * 3;

        /*
         * Both upper arms extend sideways from the shoulders (left toward -X,
         * right toward +X). A rotation around Y moves them through the
         * forward/back plane. Rotating around Z instead lifts them sideways,
         * which caused the previous "arms raised in panic" appearance.
         *
         * Shoulders: former X channel becomes Y swing. Preserve the small
         * shoulder twist and roll in X/Z. Because the arm vectors point in
         * opposite X directions, the same Y rotation naturally sends one
         * hand forward while the other goes backward.
         *
         * Elbows bend around Z, with mirrored signs for the two sides.
         */
        if (joint == 3 || joint == 6) {
            float swing = rx;
            rx = ry;
            ry = swing;
        } else if (joint == 4 || joint == 7) {
            float bend = rx;
            if (joint == 7) bend = -bend;
            rx = ry;
            ry = 0.0f;
            rz += bend;
        }

        out[p] = (short)(rx * TO_TURN);
        out[p + 1] = (short)(ry * TO_TURN);
        out[p + 2] = (short)(rz * TO_TURN);
    }

    static void sample(int action, int frame, short[] out) {
        for (int i = 0; i < 45; i++) out[i] = 0;

        int count = frameCount(action);
        if (count < 1) count = 1;
        if (frame < 0) frame = 0;

        if (action == MarioModel.ANIM_IDLE
                || action == MarioModel.ANIM_WALK
                || action == MarioModel.ANIM_BACKWARD
                || action == MarioModel.ANIM_RUN
                || action == MarioModel.ANIM_FALL) {
            frame %= count;
        } else if (frame >= count) {
            frame = count - 1;
        }

        float t = (float)frame / (float)count;
        float phase = t * PI2;
        float s = wave(phase);
        float c = wave(phase + 1.5707963f);

        if (action == MarioModel.ANIM_WALK
                || action == MarioModel.ANIM_BACKWARD
                || action == MarioModel.ANIM_RUN) {
            boolean running = action == MarioModel.ANIM_RUN;
            boolean backward = action == MarioModel.ANIM_BACKWARD;

            float stride = running ? 49.0f : 34.0f;
            float knee = running ? 64.0f : 43.0f;
            float armSwing = running ? 43.0f : 31.0f;
            float bounce = running ? 0.050f : 0.025f;
            float legA = s * stride;
            float legB = -legA;

            if (backward) {
                legA = -legA * 0.72f;
                legB = -legB * 0.72f;
                armSwing *= 0.62f;
                knee *= 0.72f;
            }

            float recoveryA = max0(-s);
            float recoveryB = max0(s);
            float torsoLean = running ? -10.0f : -5.0f;
            float bodyTwist = running ? 11.0f : 7.0f;
            float bodyRoll = running ? 7.0f : 4.5f;

            // Pelvis: vertical bounce, counter-rotation and side-to-side weight.
            put(out, 0, c * bounce * 105.0f,
                    s * (running ? 7.0f : 4.5f),
                    c * (running ? 4.5f : 2.8f));

            // Chest and head visibly follow the stride, but counter the hips.
            put(out, 1, torsoLean + Math.abs(s) * (running ? -2.0f : -1.0f),
                    -s * bodyTwist, c * bodyRoll);
            put(out, 2, 2.0f - torsoLean * 0.18f,
                    s * (running ? -3.5f : -2.0f),
                    -c * (running ? 2.5f : 1.5f));

            // Shoulder swing opposes the legs. Z adds a small natural shoulder
            // roll so the arms do not look like two rigid pendulums.
            put(out, 3, -legA * armSwing / stride,
                    -s * (running ? 4.0f : 2.5f),
                    -bodyRoll - c * (running ? 4.0f : 2.5f));
            put(out, 4, (running ? 24.0f : 13.0f)
                    + recoveryA * (running ? 24.0f : 14.0f),
                    0.0f, 0.0f);
            put(out, 5, -recoveryA * (running ? 8.0f : 4.0f), 0.0f, 0.0f);

            // Same local shoulder rotation on both sides: since the arm
            // pivots extend in opposite X directions, this swings one arm
            // forward while the other goes backward. Half a cycle later
            // the direction naturally reverses.
            put(out, 6, -legA * armSwing / stride,
                    s * (running ? 4.0f : 2.5f),
                    bodyRoll + c * (running ? 4.0f : 2.5f));
            put(out, 7, (running ? 24.0f : 13.0f)
                    + recoveryB * (running ? 24.0f : 14.0f),
                    0.0f, 0.0f);
            put(out, 8, -recoveryB * (running ? 8.0f : 4.0f), 0.0f, 0.0f);

            // Knees bend on recovery; feet compensate to keep the stride alive.
            put(out, 9, legA, 0.0f, 0.0f);
            put(out, 10, recoveryA * knee, 0.0f, 0.0f);
            put(out, 11, -recoveryA * (running ? 39.0f : 23.0f), 0.0f, 0.0f);
            put(out, 12, legB, 0.0f, 0.0f);
            put(out, 13, recoveryB * knee, 0.0f, 0.0f);
            put(out, 14, -recoveryB * (running ? 39.0f : 23.0f), 0.0f, 0.0f);
            return;
        }

        if (action == MarioModel.ANIM_JUMP) {
            // Anticipation, take-off, tucked ascent and a more open apex pose.
            float u = (float)frame / (float)(JUMP_FRAMES - 1);
            float crouch = 1.0f - smooth(u * 3.0f);
            float tuck = smooth((u - 0.10f) / 0.48f);
            float open = smooth((u - 0.58f) / 0.42f);

            put(out, 0, -11.0f * crouch + 4.0f * tuck, 0.0f, 0.0f);
            put(out, 1, 7.0f * crouch - 10.0f * tuck,
                    0.0f, -2.0f * tuck);
            put(out, 2, -5.0f * crouch + 4.0f * tuck, 0.0f, 0.0f);

            // El brazo derecho se eleva con una rotación local de -90 grados.
            // El izquierdo acompaña el salto con una apertura más moderada.
            put(out, 3, -22.0f - 30.0f * tuck + 8.0f * open,
                    0.0f, -18.0f - 12.0f * tuck);
            put(out, 4, 18.0f + 24.0f * tuck, 0.0f, 0.0f);
            put(out, 5, -8.0f * tuck, 0.0f, 0.0f);
            put(out, 6, -22.0f - 30.0f * tuck + 8.0f * open,
                    0.0f, -90.0f);
            put(out, 7, 18.0f + 24.0f * tuck, 0.0f, 0.0f);
            put(out, 8, -8.0f * tuck, 0.0f, 0.0f);

            // La pierna derecha se recoge: muslo elevado y rodilla flexionada.
            put(out, 9, -14.0f - 22.0f * tuck, 0.0f, 0.0f);
            put(out, 10, 14.0f + 28.0f * tuck, 0.0f, 0.0f);
            put(out, 11, -10.0f - 12.0f * tuck, 0.0f, 0.0f);
            put(out, 12, -14.0f - 52.0f * tuck, 0.0f, 0.0f);
            put(out, 13, 14.0f + 72.0f * tuck, 0.0f, 0.0f);
            put(out, 14, -10.0f - 28.0f * tuck, 0.0f, 0.0f);
            return;
        }

        if (action == MarioModel.ANIM_LAND) {
            float u = (float)frame / (float)(LAND_FRAMES - 1);
            float impact = 1.0f - smooth(u);
            float rebound = wave(u * PI) * (1.0f - u);

            put(out, 0, -17.0f * impact + rebound * 2.0f, 0.0f, 0.0f);
            put(out, 1, 13.0f * impact - rebound * 2.0f,
                    0.0f, -3.0f * impact);
            put(out, 2, -6.0f * impact, 0.0f, 0.0f);
            put(out, 3, -27.0f * impact + rebound * 4.0f,
                    0.0f, -13.0f * impact);
            put(out, 4, 20.0f * impact, 0.0f, 0.0f);
            put(out, 6, -27.0f * impact + rebound * 4.0f,
                    0.0f, 13.0f * impact);
            put(out, 7, 20.0f * impact, 0.0f, 0.0f);
            put(out, 9, 29.0f * impact, 0.0f, 0.0f);
            put(out, 10, 41.0f * impact, 0.0f, 0.0f);
            put(out, 11, -18.0f * impact, 0.0f, 0.0f);
            put(out, 12, 29.0f * impact, 0.0f, 0.0f);
            put(out, 13, 41.0f * impact, 0.0f, 0.0f);
            put(out, 14, -18.0f * impact, 0.0f, 0.0f);
            return;
        }

        if (action == MarioModel.ANIM_FALL) {
            float drift = wave(phase);
            float sway = wave(phase * 0.5f + 0.4f);

            put(out, 0, -4.0f + drift * 2.0f, sway * 4.0f, drift * 3.0f);
            put(out, 1, -11.0f + drift * 3.0f,
                    sway * 5.0f, drift * 4.0f);
            put(out, 2, 5.0f - drift * 2.0f, -sway * 3.0f, 0.0f);
            put(out, 3, -43.0f + drift * 7.0f, 0.0f, -30.0f + sway * 5.0f);
            put(out, 4, 15.0f + max0(drift) * 9.0f, 0.0f, 0.0f);
            put(out, 5, -5.0f, 0.0f, 0.0f);
            put(out, 6, -43.0f - drift * 7.0f, 0.0f, 30.0f - sway * 5.0f);
            put(out, 7, 15.0f + max0(-drift) * 9.0f, 0.0f, 0.0f);
            put(out, 8, -5.0f, 0.0f, 0.0f);
            put(out, 9, -19.0f + drift * 5.0f, 0.0f, 0.0f);
            put(out, 10, 26.0f + max0(drift) * 8.0f, 0.0f, 0.0f);
            put(out, 12, -19.0f - drift * 5.0f, 0.0f, 0.0f);
            put(out, 13, 26.0f + max0(-drift) * 8.0f, 0.0f, 0.0f);
            return;
        }

        if (action == MarioModel.ANIM_TURN_LEFT
                || action == MarioModel.ANIM_TURN_RIGHT) {
            float direction = action == MarioModel.ANIM_TURN_LEFT ? 1.0f : -1.0f;
            float u = (float)frame / (float)(TURN_LEFT_FRAMES - 1);
            float turn = wave(u * PI);

            put(out, 0, 0.0f, direction * turn * 7.0f, 0.0f);
            put(out, 1, 0.0f, direction * turn * 22.0f, direction * turn * 4.0f);
            put(out, 2, 0.0f, -direction * turn * 15.0f, 0.0f);
            put(out, 3, -10.0f - turn * 9.0f, 0.0f, -direction * (7.0f + turn * 5.0f));
            put(out, 4, 12.0f + turn * 8.0f, 0.0f, 0.0f);
            put(out, 6, -10.0f - turn * 9.0f, 0.0f, direction * (7.0f + turn * 5.0f));
            put(out, 7, 12.0f + turn * 8.0f, 0.0f, 0.0f);
            put(out, 9, -turn * 7.0f, 0.0f, 0.0f);
            put(out, 12, turn * 7.0f, 0.0f, 0.0f);
            return;
        }

        // Idle loops continuously: breathing travels from the waist through
        // the chest and shoulders, with a tiny head adjustment and hand relax.
        float breath = wave(phase);
        float glance = wave(phase * 0.5f + 0.8f);
        float weight = wave(phase * 0.5f);

        put(out, 0, breath * 1.2f, weight * 1.0f, weight * 0.8f);
        put(out, 1, -1.8f + breath * 2.0f,
                weight * 1.4f, breath * 1.0f);
        put(out, 2, -breath * 1.1f, glance * 3.0f, -weight * 1.0f);
        // Relaxed idle: arms hang naturally beside the torso instead of
        // being held forward. Only a subtle shoulder roll follows breathing.
        // Rest pose: rotate the horizontal T-pose arms down beside the body.
        // Opposite Z signs compensate for the mirrored left/right arm direction.
        put(out, 3, 0.0f, 0.0f, -90.0f);
        put(out, 4, 5.0f + breath * 1.0f, 0.0f, 0.0f);
        put(out, 5, -1.0f, 0.0f, 0.0f);
        put(out, 6, 0.0f, 0.0f, 90.0f);
        put(out, 7, 5.0f + breath * 1.0f, 0.0f, 0.0f);
        put(out, 8, -1.0f, 0.0f, 0.0f);
        put(out, 9, -1.5f + weight * 0.8f, 0.0f, 0.0f);
        put(out, 12, -1.5f - weight * 0.8f, 0.0f, 0.0f);
    }

    private MarioAnimationData() {}
}
