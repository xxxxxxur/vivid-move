package com.vividmove.fabric;

/** Default working-edge regions; generated-item coordinates are texture pixels divided by texture size. */
public enum WeaponTrailProfile {
    NONE(SwordTrailStyle.DEFAULT),
    SWORD(SwordTrailStyle.DEFAULT),
    TOOL(SwordTrailStyle.DEFAULT),
    AXE(region(.375F, .50F, .6875F, .9375F, .45F, .20F)),
    PICKAXE(region(.50F, .875F, .9375F, .50F, .68F, .20F)),
    SHOVEL(region(.625F, .625F, .9375F, .9375F, .82F, .15F)),
    HOE(region(.50F, .875F, .875F, .6875F, .60F, .14F)),
    MACE(region(.3125F, .5625F, .8125F, .9375F, .56F, .18F)),
    // The in-hand spear texture points toward the TOP LEFT, unlike a sword.
    SPEAR(region(.1875F, .8125F, .03125F, .96875F, .08F, .08F)),
    // TridentModel coordinates, sampled inside the special renderer after its transforms.
    TRIDENT(new SwordTrailStyle(true, null, 1, 4, true,
            new SwordTrailStyle.Point(0, .125F, 0), new SwordTrailStyle.Point(0, -.25F, 0),
            new SwordTrailStyle.UV(1.5F / 32, 2.0F / 32)));

    private final SwordTrailStyle style;

    WeaponTrailProfile(SwordTrailStyle style) { this.style = style; }
    public SwordTrailStyle style() { return style; }

    public static WeaponTrailProfile forItemId(String id) {
        String name = id.substring(id.indexOf(':') + 1);
        if (name.equals("spear") || name.endsWith("_spear")) return SPEAR;
        if (name.equals("trident") || name.endsWith("_trident")) return TRIDENT;
        if (name.equals("mace") || name.endsWith("_mace")) return MACE;
        if (name.endsWith("_pickaxe")) return PICKAXE;
        if (name.endsWith("_axe")) return AXE;
        if (name.endsWith("_shovel")) return SHOVEL;
        if (name.endsWith("_hoe")) return HOE;
        if (name.endsWith("_sword")) return SWORD;
        return switch (name) {
            case "bow", "crossbow", "shears", "brush", "flint_and_steel", "fishing_rod",
                    "carrot_on_a_stick", "warped_fungus_on_a_stick" -> TOOL;
            default -> NONE;
        };
    }

    public boolean emitsDuringUse(boolean usingItem, boolean matchingHand) {
        return this == SPEAR && usingItem && matchingHand;
    }

    private static SwordTrailStyle region(float x0, float y0, float x1, float y1, float u, float v) {
        return new SwordTrailStyle(true, null, 1, 4, true,
                new SwordTrailStyle.Point(x0, y0, .5F), new SwordTrailStyle.Point(x1, y1, .5F),
                new SwordTrailStyle.UV(u, v));
    }
}
