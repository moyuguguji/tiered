package draylar.tiered.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import draylar.tiered.Tiered;
import draylar.tiered.api.PotentialAttribute;
import draylar.tiered.component.TierData;
import draylar.tiered.component.TieredDataComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemStack.class, priority = 500)
public abstract class ItemStackNameMixin {
    @ModifyReturnValue(method = "getHoverName", at = @At("RETURN"))
    private Component tiered$getHoverName(Component original) {
        ItemStack self = (ItemStack) (Object) this;
        if (self.has(DataComponents.CUSTOM_NAME)) {
            return original;
        }
        TierData tierData = self.get(TieredDataComponents.TIER.get());
        if (tierData == null) {
            return original;
        }
        PotentialAttribute potentialAttribute = Tiered.ATTRIBUTE_DATA_LOADER.getItemAttributes().get(tierData.tier());
        if (potentialAttribute == null) {
            return original;
        }
        return Component.empty()
                .append(Component.translatable(potentialAttribute.getID() + ".label").withStyle(potentialAttribute.getStyle()))
                .append(" ")
                .append(original)
                .withStyle(potentialAttribute.getStyle());
    }
}
