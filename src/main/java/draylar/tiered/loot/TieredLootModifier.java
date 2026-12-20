package draylar.tiered.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import draylar.tiered.Tiered;
import draylar.tiered.api.ModifierUtils;
import draylar.tiered.config.TieredConfig;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class TieredLootModifier extends LootModifier {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIER_SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Tiered.MOD_ID);

    public static final MapCodec<TieredLootModifier> CODEC = RecordCodecBuilder.mapCodec(instance ->
            codecStart(instance).apply(instance, TieredLootModifier::new)
    );

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<TieredLootModifier>> TIERED_LOOT =
            LOOT_MODIFIER_SERIALIZERS.register("tiered_loot", () -> CODEC);

    public TieredLootModifier(LootItemCondition[] conditionsIn) {
        super(conditionsIn);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        if (!TieredConfig.LOOT_CONTAINER_MODIFIER.get()) {
            return generatedLoot;
        }

        // Only apply to container/chest loot (exclude block drops and entity death drops)
        if (context.hasParam(LootContextParams.BLOCK_STATE)
                || context.hasParam(LootContextParams.TOOL)
                || context.hasParam(LootContextParams.DAMAGE_SOURCE)) {
            return generatedLoot;
        }

        for (ItemStack stack : generatedLoot) {
            if (!stack.isEmpty() && stack.getMaxStackSize() <= 1) {
                ModifierUtils.setItemStackAttribute(stack, false);
            }
        }

        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
