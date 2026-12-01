package Level;

// All the weapon balance numbers live here so they're easy to tweak.
// Enemy health is on a x10 scale (an enemy that used to take 3 hits has 30 HP),
// so the sword and the bow can do different amounts of damage.
public final class Combat {
    public static final int HP_PER_OLD_HIT = 10;

    // SWORD
    public static final int SWORD_DAMAGE = 15;
    public static final int SWORD_REACH_BONUS = 10;     // extra pixels added to every enemy's sword range
    public static final float SWORD_KNOCKBACK = 1.6f;   // times the enemy's normal knockback
    public static final int HIT_STOP_FRAMES = 4;        // the game freezes this long when the sword lands

    // BOW
    public static final int BOW_MIN_DAMAGE = 2;         // a quick tap
    public static final int BOW_MAX_DAMAGE = 8;         // fully charged
    public static final float BOW_KNOCKBACK = 0.35f;    // way less than the sword

    private static int boltDamage = BOW_MAX_DAMAGE;
    private static int hitStop = 0;

    private Combat() { }

    // how much a bolt does, from 0 (tap) to 1 (fully charged)
    public static int bowDamage(float charge) {
        return Math.round(BOW_MIN_DAMAGE + (BOW_MAX_DAMAGE - BOW_MIN_DAMAGE) * charge);
    }

    // a bolt calls this right before it hits something, so bowHit knows how hard it was
    public static void setBoltDamage(int damage) {
        boltDamage = damage;
    }

    // Call these when an enemy takes a hit. They pop up the damage number
    // and return how much health to take off.
    public static int swordHit(MapEntity enemy) {
        DamageNumbers.spawn(enemy, SWORD_DAMAGE, true);
        hitStop = HIT_STOP_FRAMES;
        return SWORD_DAMAGE;
    }

    public static int bowHit(MapEntity enemy) {
        DamageNumbers.spawn(enemy, boltDamage, false);
        return boltDamage;
    }

    public static int hit(MapEntity enemy, boolean sword) {
        return sword ? swordHit(enemy) : bowHit(enemy);
    }

    public static float knockback(boolean sword) {
        return sword ? SWORD_KNOCKBACK : BOW_KNOCKBACK;
    }

    // PlayLevelScreen calls this every frame -- true means skip this frame (the hit-stop freeze)
    public static boolean tickHitStop() {
        if (hitStop > 0) {
            hitStop--;
            return true;
        }
        return false;
    }
}