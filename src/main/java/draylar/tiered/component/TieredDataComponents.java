package draylar.tiered.component;

import draylar.tiered.Tiered;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class TieredDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Tiered.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TierData>> TIER =
            DATA_COMPONENTS.registerComponentType("tier", builder -> builder
                    .persistent(TierData.CODEC)
                    .networkSynchronized(TierData.STREAM_CODEC));

    private TieredDataComponents() {
    }
}
