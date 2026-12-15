package com.fish_dan_.data_energistics.common.menu.crafting.tree.selection;

import com.fish_dan_.data_energistics.common.crafting.trinity.execution.admission.TrinityPlanAdmission;
import com.fish_dan_.data_energistics.common.crafting.trinity.execution.admission.TrinityPlanAdmission.CpuFamily;
import com.fish_dan_.data_energistics.common.crafting.trinity.execution.cpu.TrinityDataCoreVirtualCpu;

import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** Menu-local CPU selection. Automatic selection is represented by null, never by a stale numeric index. */
public final class CraftingPlanCpuSelection {

    private static final TrinityPlanAdmission ADMISSION = TrinityPlanAdmission.create();
    private ObjectList<ICraftingCPU> candidates = ObjectList.of();
    private @Nullable ICraftingCPU selected;

    public CraftingPlanCpuSelection(@Nullable ICraftingCPU selected) {
        this.selected = selected;
    }

    public void refresh(Iterable<ICraftingCPU> cpus, @Nullable ICraftingPlan plan) {
        if (plan == null || plan.simulation()) {
            // Until an executable plan arrives we cannot invalidate a previous selection.
            this.candidates = ObjectList.of();
            return;
        }
        ObjectArrayList<ICraftingCPU> next = new ObjectArrayList<>(this.candidates.size());
        for (ICraftingCPU cpu : cpus) {
            if (accepts(cpu, plan)) next.add(cpu);
        }
        next.sort(Comparator.comparingInt(ICraftingCPU::getCoProcessors).reversed()
                .thenComparing(Comparator.comparingLong(ICraftingCPU::getAvailableStorage).reversed())
                .thenComparing(cpu -> cpu.getName() == null ? "" : cpu.getName().getString()));
        boolean changed = next.size() != this.candidates.size();
        boolean retained = false;
        for (int i = 0; i < next.size(); i++) {
            ICraftingCPU cpu = next.get(i);
            if (!changed && cpu != this.candidates.get(i)) changed = true;
            if (cpu == this.selected) retained = true;
        }
        if (changed) this.candidates = new ObjectImmutableList<>(next);
        if (!retained) this.selected = null;
    }

    public static boolean accepts(ICraftingCPU cpu, ICraftingPlan plan) {
        CpuFamily family = cpu instanceof TrinityDataCoreVirtualCpu ? CpuFamily.TRINITY : CpuFamily.NON_TRINITY;
        return !cpu.isBusy() && cpu.getAvailableStorage() >= plan.bytes() && ADMISSION.isCompatibleWith(plan, family) && (!(cpu instanceof TrinityDataCoreVirtualCpu trinity) || trinity.canAcceptJob());
    }

    public void cycle(boolean forward) {
        int index = -1;
        for (int i = 0; i < this.candidates.size(); i++) if (this.candidates.get(i) == this.selected) index = i;
        int next = Math.floorMod(index + 1 + (forward ? 1 : -1), this.candidates.size() + 1) - 1;
        this.selected = next < 0 ? null : this.candidates.get(next);
    }

    public @Nullable ICraftingCPU selected() {
        return this.selected;
    }

    public boolean available() {
        return !this.candidates.isEmpty();
    }

    public List<ICraftingCPU> candidates() {
        return this.candidates;
    }
}
