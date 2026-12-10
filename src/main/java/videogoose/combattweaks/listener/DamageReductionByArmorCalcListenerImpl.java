package videogoose.combattweaks.listener;

import api.listener.fastevents.segmentpiece.DamageReductionByArmorCalcListener;
import org.schema.game.common.controller.ArmorValue;
import org.schema.game.common.controller.ManagedUsableSegmentController;
import org.schema.game.common.controller.SegmentController;
import org.schema.game.common.controller.elements.ShieldAddOn;
import org.schema.game.common.controller.elements.ShieldContainerInterface;
import org.schema.game.common.data.ManagedSegmentController;
import videogoose.combattweaks.CombatTweaks;
import videogoose.combattweaks.manager.ConfigManager;
import videogoose.combattweaks.system.armor.ArmorHPCollection;
import videogoose.combattweaks.system.aura.AuraProjectorAddOn;

public class DamageReductionByArmorCalcListenerImpl implements DamageReductionByArmorCalcListener {
	/** Armor HP (and aura power) is only spent while the target's shields are down. Beam and missile hits on non-armor go to onUnarmoredHit instead. */
	@Override
	public float onDamageReductionByArmor(SegmentController controller, float damageBeforeReduction, float damageAfterReduction) {
		if(controller instanceof ManagedUsableSegmentController<?> && !shieldsUp(controller)) {
			attriteAura(controller, damageBeforeReduction);
			ArmorHPCollection armor = ArmorHPCollection.getCollection(controller);
			if(armor != null) {
				return armor.processDamageToArmor(damageAfterReduction);
			}
		}
		return damageAfterReduction;
	}

	/** Hit that met no armor: still bleeds the aura, but Armor HP doesn't help. */
	public float onUnarmoredHit(SegmentController controller, float damageBeforeReduction, float damageAfterReduction) {
		if(controller instanceof ManagedUsableSegmentController<?> && !shieldsUp(controller)) {
			attriteAura(controller, damageBeforeReduction);
		}
		return damageAfterReduction;
	}

	/** The engine's armor ray also records the first non-armor block and stops there, so only the first entry counts. */
	public static boolean hitArmor(ArmorValue armorValue) {
		return !armorValue.typesHit.isEmpty() && armorValue.typesHit.get(0).isArmor();
	}

	/** Whether any shield of the docking tree's root has HP left, no matter where on the ship it is. */
	private static boolean shieldsUp(SegmentController controller) {
		if(controller.railController.getRoot() instanceof ManagedSegmentController<?> root && root.getManagerContainer() instanceof ShieldContainerInterface container) {
			ShieldAddOn shield = container.getShieldAddOn();
			// not isUsingLocalShieldsAtLeastOneActive(): that also counts depleted shields
			return (shield.isUsingLocalShields() ? shield.getShieldLocalAddOn().getTotalShields() : shield.getShields()) > 0;
		}
		return false;
	}

	/** Drains an active projector's aura power by a configured fraction of the incoming damage. */
	private void attriteAura(SegmentController controller, float damage) {
		try {
			if(damage <= 0 || Float.isNaN(damage)) {
				return;
			}
			float factor = (float) ConfigManager.getSystemConfig().auraDamageAttritionFactor.value.doubleValue();
			if(factor <= 0) {
				return;
			}
			SegmentController root = controller.railController.getRoot();
			if(!(root instanceof ManagedUsableSegmentController<?>)) {
				return;
			}
			AuraProjectorAddOn addOn = AuraProjectorAddOn.getActiveAura((ManagedUsableSegmentController<?>) root);
			if(addOn != null && addOn.isActive()) {
				addOn.disrupt(null, damage * factor);
			}
		} catch(Exception exception) {
			CombatTweaks.getInstance().logException("Error attriting aura from damage", exception);
		}
	}
}
