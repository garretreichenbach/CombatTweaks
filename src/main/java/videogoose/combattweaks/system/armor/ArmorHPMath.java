package videogoose.combattweaks.system.armor;

/** Pure Armor HP damage math, free of engine types so it can be checked without a running game. */
public final class ArmorHPMath {

	private ArmorHPMath() {
	}

	/**
	 * Damage (out of {@code damage}) that the pool absorbs. Above {@code threshold} (fraction of max HP) every point is
	 * absorbed; below it the absorbed share falls linearly from 100% at the threshold to 0% at an empty pool. That share is
	 * integrated over the hit, so one huge hit costs exactly the same as many small ones and can't be soaked by a sliver of HP.
	 */
	public static double absorbed(double damage, double currentHP, double maxHP, double threshold, double lossPerDamage) {
		if(!(damage > 0) || !(currentHP > 0) || !(maxHP > 0)) {
			return 0;
		}
		if(!(lossPerDamage > 0)) {
			return damage;
		}
		double thresholdHP = Math.max(0, Math.min(1, threshold)) * maxHP;
		double full = Math.min(damage, Math.max(0, currentHP - thresholdHP) / lossPerDamage);
		double rest = damage - full;
		if(rest <= 0 || thresholdHP <= 0) {
			return full;
		}
		double hp = currentHP - full * lossPerDamage;
		return full + hp / lossPerDamage * (1 - Math.exp(-rest * lossPerDamage / thresholdHP));
	}

	public static void main(String[] args) {
		check(absorbed(50, 1000, 1000, 0.9, 1), 50); // full pool absorbs everything
		check(absorbed(50, 0, 1000, 0.9, 1), 0); // empty pool absorbs nothing
		check(absorbed(5000, 1000, 1000, 0, 1), 1000); // no bleed: never more than the pool holds
		check(absorbed(1e12, 1000, 1000, 0.9, 1), 1000); // one huge hit empties the pool but no more
		check(absorbed(0.001, 450, 1000, 0.9, 1) / 0.001, 0.5, 1e-3); // halfway below threshold: half bleeds
		double hp = 1000;
		for(int i = 0; i < 1000; i++) {
			hp -= absorbed(2, hp, 1000, 0.9, 1);
		}
		check(1000 - hp, absorbed(2000, 1000, 1000, 0.9, 1)); // split hits == one big hit
		if(absorbed(2000, 1000, 1000, 0.75, 1) <= absorbed(2000, 1000, 1000, 0.9, 1)) {
			throw new AssertionError("chambers must increase absorption");
		}
		check(absorbed(Double.NaN, 1000, 1000, 0.9, 1), 0);
		System.out.println("ArmorHPMath OK");
	}

	private static void check(double actual, double expected) {
		check(actual, expected, 1e-6);
	}

	private static void check(double actual, double expected, double eps) {
		if(!(Math.abs(actual - expected) <= eps)) {
			throw new AssertionError("expected " + expected + ", got " + actual);
		}
	}
}
