package com.fish_dan_.data_energistics.common.orbital.control.ui.weapon;

import com.fish_dan_.data_energistics.common.orbital.control.OrbitalControlTerminalSnapshot;
import com.fish_dan_.data_energistics.common.orbital.control.OrbitalControlTerminalSnapshot.WeaponEntry;
import com.fish_dan_.data_energistics.common.orbital.control.ui.OrbitalControlPresentation;
import com.fish_dan_.data_energistics.common.orbital.control.ui.OrbitalControlUiTheme;
import com.fish_dan_.data_energistics.common.orbital.control.ui.OrbitalControlUiTheme.Tone;
import com.fish_dan_.data_energistics.common.orbital.model.StellarErasureDeviceRecord;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;

import net.minecraft.network.chat.Component;

import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Stable weapon rows: status updates do not replace the tree, input focus or scroll position. */
public final class StellarErasureDeviceListPanel {

    private static final String PREFIX = "screen.data_energistics.orbital_control_terminal.workspace.";
    public final UIElement root = new UIElement();
    public final TextField search = OrbitalControlUiTheme.textInput("stellar_erasure_device_search", "", 4, 22, 120);
    private final Label count = OrbitalControlUiTheme.label("stellar_erasure_device_count", Component.empty(),
            4, 2, 120, 18, OrbitalControlUiTheme.ACCENT_TEXT, 9, TextWrap.HOVER_ROLL);
    private final ScrollerView list = OrbitalControlUiTheme.scrollPanel("stellar_erasure_device_list");
    private Object2ObjectMap<UUID, Button> rows = new Object2ObjectOpenHashMap<>();
    private ObjectList<WeaponEntry> entries = ObjectList.of();
    private final TextField name = OrbitalControlUiTheme.textInput("stellar_erasure_device_name", "", 4, 0, 120);
    private final Button rename = OrbitalControlUiTheme.button("stellar_erasure_device_rename",
            Component.translatable(PREFIX + "rename"), 4, 0, 120, 20, Tone.ACCENT);
    private @Nullable BiConsumer<UUID, String> renaming;
    private @Nullable UUID selectedId;
    private String persistedName = "";
    private boolean owner;
    private @Nullable Consumer<UUID> selection;

    public StellarErasureDeviceListPanel() {
        root.setId("stellar_erasure_device_panel");
        OrbitalControlUiTheme.stylePanel(root, Tone.PANEL_ALT);
        search.style(style -> style.tooltips(Component.translatable(PREFIX + "search_hint")));
        search.textFieldStyle(style -> style.placeholder(Component.translatable(PREFIX + "search_placeholder")));
        search.registerValueListener(ignored -> filter());
        list.getContentHost().layout(layout -> layout.widthPercent(100).flexDirection(FlexDirection.COLUMN).gapAll(3));
        name.textFieldStyle(style -> style.placeholder(Component.translatable(PREFIX + "name_placeholder")));
        name.style(style -> style.tooltips(Component.translatable(PREFIX + "rename_hint", StellarErasureDeviceRecord.MAX_NAME_LENGTH)));
        name.setTextValidator(value -> {
            try {
                StellarErasureDeviceRecord.normalizeName(value);
                return true;
            } catch (IllegalArgumentException exception) {
                return false;
            }
        });
        name.registerValueListener(ignored -> updateRename());
        rename.setOnClick(ignored -> {
            if (owner && selectedId != null && renaming != null) {
                renaming.accept(selectedId, name.getRawText());
            }
        });
        name.setActive(false);
        rename.setActive(false);
        root.addChildren(count, search, list, name, rename);
    }

    public void setSelectionListener(Consumer<UUID> selection) {
        this.selection = selection;
    }

    public void setRenameListener(BiConsumer<UUID, String> renaming) {
        this.renaming = renaming;
    }

    public void resize(int width, int height) {
        OrbitalControlUiTheme.place(count, 4, 2, width - 8, 18);
        OrbitalControlUiTheme.place(search, 4, 22, width - 8, 20);
        OrbitalControlUiTheme.place(list, 2, 46, width - 4, Math.max(1, height - 100));
        OrbitalControlUiTheme.place(name, 4, height - 50, width - 8, 20);
        OrbitalControlUiTheme.place(rename, 4, height - 26, width - 8, 20);
    }

    public void apply(OrbitalControlTerminalSnapshot snapshot) {
        count.setValue(OrbitalControlPresentation.selectorPosition(snapshot));
        if (!sameOrder(snapshot.weapons())) reconcileRows(snapshot.weapons());
        entries = snapshot.weapons();
        WeaponEntry selectedWeapon = snapshot.selectedWeapon().orElse(null);
        String nextName = selectedWeapon == null ? "" : selectedWeapon.customName();
        if (!Objects.equals(selectedId, snapshot.selectedWeaponId()) || !persistedName.equals(nextName)) {
            selectedId = snapshot.selectedWeaponId();
            persistedName = nextName;
            name.setText(nextName, false);
        }
        owner = selectedWeapon != null && selectedWeapon.owner();
        name.setActive(owner);
        updateRename();
        for (WeaponEntry weapon : entries) {
            Button row = rows.get(weapon.weaponId());
            boolean selected = weapon.weaponId().equals(snapshot.selectedWeaponId());
            Component text = Component.literal((selected ? "> " : "") + OrbitalControlPresentation.weaponName(weapon))
                    .append("\n").append(OrbitalControlPresentation.weaponState(weapon));
            row.setText(text);
            row.style(style -> style.tooltips(Component.literal(OrbitalControlPresentation.weaponName(weapon)),
                    Component.literal(weapon.weaponId().toString()),
                    OrbitalControlPresentation.identity(weapon), OrbitalControlPresentation.stellarFlux(weapon),
                    OrbitalControlPresentation.aeEnergy(weapon)));
            OrbitalControlUiTheme.styleButton(row, selected ? Tone.ACCENT : Tone.PANEL);
        }
        filter();
    }

    private boolean sameOrder(ObjectList<WeaponEntry> next) {
        if (entries.size() != next.size()) return false;
        for (int i = 0; i < next.size(); i++) {
            if (!entries.get(i).weaponId().equals(next.get(i).weaponId())) return false;
        }
        return true;
    }

    private void reconcileRows(ObjectList<WeaponEntry> next) {
        var nextRows = new Object2ObjectOpenHashMap<UUID, Button>(next.size());
        var order = new ObjectArrayList<UIElement>(next.size());
        for (WeaponEntry weapon : next) {
            UUID id = weapon.weaponId();
            Button row = rows.get(id);
            if (row == null) {
                row = OrbitalControlUiTheme.button("stellar_erasure_device_" + id, Component.empty(), 0, 0, 116, 36, Tone.PANEL);
                row.layout(layout -> layout.positionType(TaffyPosition.RELATIVE).widthPercent(100).height(36).flexShrink(0));
                row.text.textStyle(style -> style.textWrap(TextWrap.WRAP).fontSize(9));
                row.setOnClick(ignored -> {
                    if (selection != null) selection.accept(id);
                });
            }
            if (nextRows.put(id, row) != null) throw new IllegalArgumentException("Duplicate orbital weapon " + id);
            order.add(row);
        }
        for (WeaponEntry previous : entries) {
            UUID id = previous.weaponId();
            if (!nextRows.containsKey(id)) list.removeScrollViewChild(rows.get(id));
        }
        for (UIElement row : order) {
            if (!row.hasParent()) list.addScrollViewChild(row);
        }
        list.getContentHost().reorderChildren(order);
        rows = nextRows;
    }

    private void filter() {
        String query = search.getRawText().strip().toLowerCase(Locale.ROOT);
        for (WeaponEntry entry : entries) {
            Button row = rows.get(entry.weaponId());
            row.setDisplay(query.isEmpty() || entry.weaponId().toString().contains(query) ||
                    entry.customName().toLowerCase(Locale.ROOT).contains(query) || entry.ownerName().toLowerCase(Locale.ROOT).contains(query));
        }
    }

    private void updateRename() {
        rename.setActive(owner && !name.getRawText().strip().equals(persistedName));
    }
}
