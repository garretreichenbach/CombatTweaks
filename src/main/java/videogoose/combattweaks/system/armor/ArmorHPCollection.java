package videogoose.combattweaks.system.armor;

import api.common.GameClient;
import api.common.GameServer;
import api.network.packets.PacketUtil;
import it.unimi.dsi.fastutil.shorts.ShortArrayList;
import org.schema.common.util.StringTools;
import org.schema.game.client.data.GameClientState;
import org.schema.game.client.view.gui.structurecontrol.GUIKeyValueEntry;
import org.schema.game.client.view.gui.structurecontrol.ModuleValueEntry;
import org.schema.game.common.controller.ManagedUsableSegmentController;
import org.schema.game.common.controller.SegmentController;
import org.schema.game.common.controller.elements.*;
import org.schema.game.common.controller.rails.RailRelation;
import org.schema.game.common.data.blockeffects.config.StatusEffectType;
import org.schema.game.common.data.element.ElementInformation;
import org.schema.game.common.data.element.ElementKeyMap;
import org.schema.game.common.data.player.PlayerState;
import org.schema.schine.common.language.Lng;
import org.schema.schine.graphicsengine.core.Timer;
import videogoose.combattweaks.CombatTweaks;
import videogoose.combattweaks.manager.ConfigManager;
import videogoose.combattweaks.network.server.SendArmorHPSyncPacket;

/**
 * Armor HP pool. Only the root of a docking tree runs one; it covers the armor blocks of every docked entity too.
 * <p>The server owns the values: it polls the engine's block counts and syncs the result to clients.</p>
 */
public class ArmorHPCollection extends ElementCollectionManager<ArmorHPUnit, ArmorHPCollection, VoidElementManager<ArmorHPUnit, ArmorHPCollection>> {

	private static final long RECALC_FREQUENCY = 1000;
	private static final long REGEN_FREQUENCY = 1000;
	private static final long SYNC_FREQUENCY = 500;
	private static final long SYNC_HEARTBEAT = 10000;
	/** The max only shrinks to match lost blocks once no Armor HP was lost for this long; otherwise the HP % would rise under fire. */
	private static final long OUT_OF_COMBAT_MS = 10000;

	private final double armorHPValueMultiplier;
	private final double armorHPScalingExponent;
	private final double armorHPLostPerDamageAbsorbed;
	private final double baseArmorHPBleedThroughStart;
	private double currentHP;
	private double maxHP;
	private short[] armorTypes;
	/** Identifies which entities are in the docking tree; -1 until first calculated. */
	private int dockingTree = -1;
	private long lastRecalc;
	private long lastLoss;
	private long lastRegen;
	private long lastSync;
	private double lastSyncedHP = -1;
	private double lastSyncedMaxHP = -1;

	public ArmorHPCollection(SegmentController segmentController, VoidElementManager<ArmorHPUnit, ArmorHPCollection> armorHPManager) {
		super(ElementKeyMap.CORE_ID, segmentController, armorHPManager);
		armorHPValueMultiplier = ConfigManager.getSystemConfig().armorHpValueMultiplier.value;
		armorHPScalingExponent = ConfigManager.getSystemConfig().armorHpScalingExponent.value;
		armorHPLostPerDamageAbsorbed = ConfigManager.getSystemConfig().armorHpLostPerDamageAbsorbed.value;
		baseArmorHPBleedThroughStart = ConfigManager.getSystemConfig().baseArmorHpBleedThroughStart.value;
	}

	/** The pool protecting the given entity: that of the root of its docking tree. Null if the root can't have one. */
	public static ArmorHPCollection getCollection(SegmentController controller) {
		if(controller != null && controller.railController.getRoot() instanceof ManagedUsableSegmentController<?> root) {
			for(ManagerModule<?, ?, ?> module : root.getManagerContainer().getModules()) {
				if(module instanceof ManagerModuleSingle<?, ?, ?> single) {
					Object collection = single.getCollectionManager();
					if(collection instanceof ArmorHPCollection armor) {
						return armor;
					}
				}
			}
		}
		return null;
	}

	@Override
	public int getMargin() {
		return 0;
	}

	@Override
	protected Class<ArmorHPUnit> getType() {
		return ArmorHPUnit.class;
	}

	@Override
	public boolean needsUpdate() {
		return true;
	}

	@Override
	public ArmorHPUnit getInstance() {
		return new ArmorHPUnit();
	}

	@Override
	protected void onChangedCollection() {
		if(!getSegmentController().isOnServer()) {
			((GameClientState) getSegmentController().getState()).getWorldDrawer().getGuiDrawer().managerChanged(this);
		}
	}

	@Override
	public void update(Timer timer) {
		if(!isOnServer() || !getSegmentController().railController.isRoot()) {
			return;
		}
		long now = System.currentTimeMillis();
		if(now - lastRecalc >= RECALC_FREQUENCY) {
			lastRecalc = now;
			recalcHP();
		}

		if(now - lastRegen >= REGEN_FREQUENCY && currentHP < maxHP) {
			lastRegen = now;
			doRegen();
		}

		boolean changed = currentHP != lastSyncedHP || maxHP != lastSyncedMaxHP;
		if(now - lastSync >= (changed ? SYNC_FREQUENCY : SYNC_HEARTBEAT) && (maxHP > 0 || lastSyncedMaxHP > 0)) {
			lastSync = now;
			lastSyncedHP = currentHP;
			lastSyncedMaxHP = maxHP;
			broadcastSync();
		}
	}

	private void doRegen() {
		double regenFraction = getConfigManager().apply(StatusEffectType.ARMOR_HP_REGENERATION, 1.0f) - 1.0;
		if(regenFraction > 0) {
			setCurrentHP(currentHP + regenFraction * maxHP);
		}
	}

	private void broadcastSync() {
		try {
			SendArmorHPSyncPacket packet = new SendArmorHPSyncPacket(getSegmentController().getId(), currentHP, maxHP);
			for(PlayerState playerState : GameServer.getServerState().getPlayerStatesByName().values()) {
				PacketUtil.sendPacket(playerState, packet);
			}
		} catch(Exception e) {
			CombatTweaks.getInstance().logException("Error broadcasting armor HP sync", e);
		}
	}

	public void applySync(double syncedCurrentHP, double syncedMaxHP) {
		if(isOnServer()) {
			return;
		}
		double prev = currentHP;
		maxHP = syncedMaxHP;
		setCurrentHP(syncedCurrentHP);
		if(maxHP > 0 && currentHP < 1 && prev >= 1 && getSegmentController().isClientOwnObject()) {
			GameClient.getClientState().message(Lng.astr("Armor integrity is fully compromised!"), 2);
		}
	}

	@Override
	public GUIKeyValueEntry[] getGUICollectionStats() {
		return new GUIKeyValueEntry[]{new ModuleValueEntry(Lng.str("HP Status"), StringTools.formatPointZero(currentHP) + "/" + StringTools.formatPointZero(maxHP) + " [" + getHPPercent() * 100 + "%]")};
	}

	@Override
	public String getModuleName() {
		return Lng.str("Armor HP System");
	}

	private void recalcHP() {
		if(armorTypes == null) {
			ShortArrayList types = new ShortArrayList();
			for(ElementInformation info : ElementKeyMap.getInfoArray()) {
				if(info != null && !info.isDeprecated() && info.isArmor() && info.getId() != 0) {
					types.add(info.getId());
				}
			}
			armorTypes = types.toShortArray();
		}

		double blockMax = armorHPValueMultiplier * Math.pow(sumArmorValue(getSegmentController()), armorHPScalingExponent);
		int tree = hashDockingTree(getSegmentController());
		if(tree != dockingTree) {
			// Something docked or undocked: the pool is now made of different entities, so carry the percentage over.
			double percent = maxHP > 0 ? currentHP / maxHP : 1;
			dockingTree = tree;
			maxHP = blockMax;
			currentHP = percent * maxHP;
		} else if(blockMax > maxHP || System.currentTimeMillis() - lastLoss >= OUT_OF_COMBAT_MS) {
			// A full pool stays full; a damaged one keeps its HP, so placing blocks doesn't refill it.
			boolean full = currentHP >= maxHP;
			maxHP = blockMax;
			currentHP = full ? maxHP : Math.min(currentHP, maxHP);
		}
	}

	private double sumArmorValue(SegmentController controller) {
		double sum = 0;
		for(short type : armorTypes) {
			sum += ElementKeyMap.getInfo(type).getArmorValue() * Math.max(0, controller.getElementClassCountMap().get(type));
		}
		for(RailRelation relation : controller.railController.next) {
			sum += sumArmorValue(relation.docked.getSegmentController());
		}
		return sum;
	}

	private static int hashDockingTree(SegmentController controller) {
		int hash = controller.getId();
		for(RailRelation relation : controller.railController.next) {
			hash = hash * 31 + hashDockingTree(relation.docked.getSegmentController());
		}
		return hash;
	}

	public double getCurrentHP() {
		return currentHP;
	}

	public void setCurrentHP(double hp) {
		currentHP = Math.max(0, Math.min(maxHP, hp));
	}

	public double getMaxHP() {
		return maxHP;
	}

	public double getHPPercent() {
		return (maxHP == 0 || currentHP == 0) ? 0 : Math.max(currentHP / maxHP, 0);
	}

	/** @return the damage left over after the pool absorbed its share */
	public float processDamageToArmor(float damage) {
		double absorbed = ArmorHPMath.absorbed(damage, currentHP, maxHP, getBleedThroughThreshold(), armorHPLostPerDamageAbsorbed);
		if(absorbed > 0 && isOnServer()) { // clients simulate hits too, but must not drain their synced copy
			setCurrentHP(currentHP - absorbed * armorHPLostPerDamageAbsorbed);
			lastLoss = System.currentTimeMillis();
		}
		return (float) (damage - absorbed);
	}

	/** Fraction of max HP below which damage starts bleeding through. Absorption chambers add negative percentage points. */
	public double getBleedThroughThreshold() {
		// apply() yields 1 with no chamber installed, else the sum of the chambers' values
		float chambers = getConfigManager().apply(StatusEffectType.ARMOR_HP_ABSORPTION, 1.0f);
		double threshold = baseArmorHPBleedThroughStart + (chambers < 0 ? chambers / 100.0 : 0);
		return Math.max(0, Math.min(1, threshold));
	}

	public boolean canBleedThrough() {
		return getHPPercent() < getBleedThroughThreshold();
	}
}
