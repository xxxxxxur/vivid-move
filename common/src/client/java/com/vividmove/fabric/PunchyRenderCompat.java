package com.vividmove.fabric;

/** Keeps Player Animation Library state out of Punchy's private first-person model. */
public final class PunchyRenderCompat {
    private static final ThreadLocal<Integer> FIRST_PERSON_DEPTH =
            ThreadLocal.withInitial(() -> 0);

    private PunchyRenderCompat() {}

    public static void beginFirstPersonRender() {
        FIRST_PERSON_DEPTH.set(FIRST_PERSON_DEPTH.get() + 1);
    }

    public static void endFirstPersonRender() {
        int depth = FIRST_PERSON_DEPTH.get() - 1;
        if (depth <= 0) FIRST_PERSON_DEPTH.remove();
        else FIRST_PERSON_DEPTH.set(depth);
    }

    public static boolean isFirstPersonRenderActive() {
        return FIRST_PERSON_DEPTH.get() > 0;
    }
}
