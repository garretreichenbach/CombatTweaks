package videogoose.combattweaks.listener;

import api.listener.fastevents.RepairBeamHitListener;
import org.schema.game.common.controller.BeamHandlerContainer;
import org.schema.game.common.controller.SegmentController;
import org.schema.game.common.controller.elements.BeamState;
import org.schema.game.common.controller.elements.beam.repair.RepairBeamHandler;
import org.schema.game.common.data.SegmentPiece;
import org.schema.game.common.data.world.Segment;
import org.schema.schine.graphicsengine.core.Timer;
import videogoose.combattweaks.manager.ConfigManager;
import videogoose.combattweaks.system.armor.ArmorHPCollection;

import javax.vecmath.Vector3f;
import java.util.Collection;

/** The engine repair beam only mends blocks; make it (fired by players and AI alike) restore the target's Armor HP too. */
public class ArmorRepairBeamListener implements RepairBeamHitListener {

	@Override
	public void hitFromShip(RepairBeamHandler handler, BeamState beam, int beamHits, BeamHandlerContainer<SegmentController> container, SegmentPiece hitPiece, Vector3f from, Vector3f to, Timer timer, Collection<Segment> updatedSegments) {
		if(!hitPiece.getSegmentController().isOnServer()) {
			return;
		}
		ArmorHPCollection armor = ArmorHPCollection.getCollection(hitPiece.getSegmentController());
		if(armor != null) {
			// One hit = one beam tick, so this restores the configured fraction per second of contact, per beam.
			double fraction = ConfigManager.getSystemConfig().armorHpRepairFractionPerSecond.getValue() * beam.getTickRate() * beamHits;
			armor.setCurrentHP(armor.getCurrentHP() + fraction * armor.getMaxHP());
		}
	}
}
