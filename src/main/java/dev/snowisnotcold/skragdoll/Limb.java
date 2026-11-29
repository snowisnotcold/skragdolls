package dev.snowisnotcold.skragdoll;

/** The 5 non-head ragdoll parts, mapped to their Ragdoll part index and packed-model suffix. */
enum Limb {
    TORSO(0, "torso"), ARM_L(2, "arm_l"), ARM_R(3, "arm_r"), LEG_L(4, "leg_l"), LEG_R(5, "leg_r");

    final int partIndex;
    final String suffix;

    Limb(int partIndex, String suffix) {
        this.partIndex = partIndex;
        this.suffix = suffix;
    }

    static Limb forPart(int partIndex) {
        for (Limb l : values()) {
            if (l.partIndex == partIndex) {
                return l;
            }
        }
        return null;
    }
}
