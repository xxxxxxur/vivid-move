package com.vividmove;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/** Loader-neutral bootstrap and stable mod identity. */
public final class VividMove {
    public static final String MOD_ID = "vivid_move";
    public static final Logger LOGGER = LogUtils.getLogger();

    private VividMove() {}

    public static void init() {
        // Register loader-neutral combat services here.
    }
}
