package videogoose.combattweaks.mixin;

import api.listener.fastevents.segmentpiece.DamageReductionByArmorCalcListener;
import org.schema.game.common.controller.ArmorValue;
import org.schema.game.common.controller.SegmentController;
import org.schema.game.common.controller.elements.BeamState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import videogoose.combattweaks.listener.DamageReductionByArmorCalcListenerImpl;

/** The engine runs the armor calc for every beam hit, armored or not; only let Armor HP absorb hits on actual armor (as cannons do). */
@Mixin(value = BeamState.class, remap = false)
public abstract class BeamStateMixin {

	@Shadow
	public ArmorValue armorValue;

	@Redirect(method = "calcPreviousArmorDamageReduction", at = @At(value = "INVOKE", target = "Lapi/listener/fastevents/segmentpiece/DamageReductionByArmorCalcListener;onDamageReductionByArmor(Lorg/schema/game/common/controller/SegmentController;FF)F"), remap = false)
	private float combatTweaks$armorOnly(DamageReductionByArmorCalcListener listener, SegmentController target, float before, float after) {
		if(listener instanceof DamageReductionByArmorCalcListenerImpl impl && !DamageReductionByArmorCalcListenerImpl.hitArmor(armorValue)) {
			return impl.onUnarmoredHit(target, before, after);
		}
		return listener.onDamageReductionByArmor(target, before, after);
	}
}
