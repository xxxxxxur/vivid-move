package com.vividmove.fabric;

/** Matches gun items, including gun-pack variants, without a required TACZ dependency. */
final class TaczCompat {
    private static boolean resolved;
    private static Class<?> gunItem;

    private TaczCompat() {}

    static boolean isAvailable() {
        if (!resolved) {
            resolved = true;
            try {
                gunItem = Class.forName("com.tacz.guns.api.item.IGun", false,
                        TaczCompat.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError ignored) {
                // TACZ is optional; ammo, attachments and unrelated items are unaffected.
            }
        }
        return gunItem != null;
    }

    static boolean isGun(Object item) {
        return isAvailable() && gunItem.isInstance(item);
    }
}
