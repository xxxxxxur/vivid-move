package com.vividmove.combat;

/** Scoped to the server thread while vanilla Player#attack is executing. */
public final class AttackContext implements AutoCloseable {
    private static final ThreadLocal<AttackContext> CURRENT = new ThreadLocal<>();
    private final float damageMultiplier;
    private final float knockbackMultiplier;
    private final boolean suppressAttackSounds;
    private final boolean forcedCritical;
    private final int intendedTargetId;
    private final float minimumDamage;

    private AttackContext(float damageMultiplier, float knockbackMultiplier, boolean suppressAttackSounds,
                          boolean forcedCritical, int intendedTargetId, float minimumDamage) {
        this.damageMultiplier = damageMultiplier;
        this.knockbackMultiplier = knockbackMultiplier;
        this.suppressAttackSounds = suppressAttackSounds;
        this.forcedCritical = forcedCritical;
        this.intendedTargetId = intendedTargetId;
        this.minimumDamage = minimumDamage;
    }

    public static AttackContext enter(float damageMultiplier, float knockbackMultiplier) {
        return enter(damageMultiplier, knockbackMultiplier, false, false, -1, 0.0F);
    }

    public static AttackContext enter(float damageMultiplier, float knockbackMultiplier, boolean suppressAttackSounds) {
        return enter(damageMultiplier, knockbackMultiplier, suppressAttackSounds, false, -1, 0.0F);
    }

    public static AttackContext enter(float damageMultiplier, float knockbackMultiplier,
                                      boolean suppressAttackSounds, boolean forcedCritical) {
        return enter(damageMultiplier, knockbackMultiplier, suppressAttackSounds, forcedCritical, -1, 0.0F);
    }

    public static AttackContext enter(float damageMultiplier, float knockbackMultiplier,
                                      boolean suppressAttackSounds, boolean forcedCritical,
                                      int intendedTargetId) {
        return enter(damageMultiplier, knockbackMultiplier, suppressAttackSounds, forcedCritical,
                intendedTargetId, 0.0F);
    }

    public static AttackContext enter(float damageMultiplier, float knockbackMultiplier,
                                      boolean suppressAttackSounds, boolean forcedCritical,
                                      int intendedTargetId, float minimumDamage) {
        if (CURRENT.get() != null) throw new IllegalStateException("Nested Vivid Move attack context");
        AttackContext context = new AttackContext(damageMultiplier, knockbackMultiplier,
                suppressAttackSounds, forcedCritical, intendedTargetId, minimumDamage);
        CURRENT.set(context);
        return context;
    }

    public static boolean suppressAttackSounds() {
        AttackContext context = CURRENT.get();
        return context != null && context.suppressAttackSounds;
    }

    public static boolean active() { return CURRENT.get() != null; }

    public static float scaleDamage(float original) {
        AttackContext context = CURRENT.get();
        if (context == null) return original;
        return Math.max(context.minimumDamage,
                original * context.damageMultiplier * (context.forcedCritical ? 1.5F : 1.0F));
    }

    public static float scaleDamage(float original, int victimId) {
        AttackContext context = CURRENT.get();
        if (context == null) return original;
        // Vanilla sword sweeping happens inside Player#attack. Those secondary
        // hits must not consume invulnerability/cooldown before our explicit
        // ray-selected targets are processed one by one.
        if (context.intendedTargetId >= 0 && context.intendedTargetId != victimId) return 0.0F;
        return Math.max(context.minimumDamage,
                original * context.damageMultiplier * (context.forcedCritical ? 1.5F : 1.0F));
    }

    public static float scaleKnockback(float original) {
        AttackContext context = CURRENT.get();
        return context == null ? original : original * context.knockbackMultiplier;
    }

    public static double scaleKnockback(double original) {
        AttackContext context = CURRENT.get();
        return context == null ? original : original * context.knockbackMultiplier;
    }

    @Override public void close() { CURRENT.remove(); }
}
