package draylar.tiered.mixin;

import draylar.tiered.api.ModifierUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantResultSlot.class)
public abstract class MerchantResultSlotMixin {
    @Inject(method = "onTake", at = @At("HEAD"))
    private void tiered$applyModifierOnTradeTake(Player player, ItemStack stack, CallbackInfo ci) {
        if (player instanceof ServerPlayer && !stack.isEmpty() && stack.getMaxStackSize() <= 1) {
            ModifierUtils.setItemStackAttribute(stack, false);
        }
    }
}
