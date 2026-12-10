package videogoose.combattweaks.gui.elements;

import org.schema.common.util.StringTools;
import org.schema.game.client.view.gui.advanced.AdvancedGUIElement;
import org.schema.game.client.view.gui.advanced.tools.StatLabelResult;
import org.schema.game.client.view.gui.advancedstats.AdvancedStructureStatsGUISGroup;
import org.schema.schine.common.language.Lng;
import org.schema.schine.graphicsengine.forms.font.FontLibrary;
import org.schema.schine.graphicsengine.forms.gui.newgui.GUIContentPane;
import org.schema.schine.graphicsengine.forms.gui.newgui.GUIDockableDirtyInterface;
import videogoose.combattweaks.system.armor.ArmorHPCollection;

public class AdvancedStructureStatsArmor extends AdvancedStructureStatsGUISGroup {

	private ArmorHPCollection lastCollection;

	public AdvancedStructureStatsArmor(AdvancedGUIElement element) {
		super(element);
	}

	@Override
	public String getId() {
		return "AS_ARMOR";
	}

	@Override
	public String getTitle() {
		return Lng.str("Armor");
	}

	@Override
	public void build(GUIContentPane contentPane, GUIDockableDirtyInterface dockableInterface) {
		contentPane.setTextBoxHeightLast(30);
		int y = 0;
		addStatLabel(contentPane.getContent(0), 0, y++, new StatLabelResult() {

			@Override
			public String getName() {
				return Lng.str("Armor HP:");
			}

			@Override
			public FontLibrary.FontSize getFontSize() {
				return FontLibrary.FontSize.MEDIUM;
			}

			@Override
			public String getValue() {
				updateCollection();
				if(lastCollection != null) {
					String percent = StringTools.formatPointZero(lastCollection.getHPPercent() * 100.0) + "%";
					if(lastCollection.canBleedThrough()) {
						return percent + " - WARNING: Armor Integrity Below " + StringTools.formatPointZero(lastCollection.getBleedThroughThreshold() * 100.0) + "%!";
					}
					return percent + " - Armor Integrity Stable";
				}
				return "0";
			}

			@Override
			public int getStatDistance() {
				return 150;
			}
		});
		addStatLabel(contentPane.getContent(0), 0, y++, new StatLabelResult() {

			@Override
			public String getName() {
				return Lng.str("Armor HP (Current):");
			}

			@Override
			public FontLibrary.FontSize getFontSize() {
				return FontLibrary.FontSize.MEDIUM;
			}

			@Override
			public String getValue() {
				updateCollection();
				if(lastCollection != null) {
					return StringTools.formatSeperated(lastCollection.getCurrentHP());
				}
				return "0";
			}

			@Override
			public int getStatDistance() {
				return 150;
			}
		});
		addStatLabel(contentPane.getContent(0), 0, y++, new StatLabelResult() {

			@Override
			public String getName() {
				return Lng.str("Armor HP (Max):");
			}

			@Override
			public FontLibrary.FontSize getFontSize() {
				return FontLibrary.FontSize.MEDIUM;
			}

			@Override
			public String getValue() {
				updateCollection();
				if(lastCollection != null) {
					return StringTools.formatSeperated(lastCollection.getMaxHP());
				}
				return "0";
			}

			@Override
			public int getStatDistance() {
				return 150;
			}
		});
	}

	private void updateCollection() {
		lastCollection = getMan() == null ? null : ArmorHPCollection.getCollection(getMan().getSegmentController()); // not cached: the root changes on docking
	}
}
