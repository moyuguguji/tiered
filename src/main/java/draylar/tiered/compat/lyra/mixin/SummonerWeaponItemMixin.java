package draylar.tiered.compat.lyra.mixin;

import draylar.tiered.compat.lyra.LyraCompat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "first.lyra.common.item.SummonerWeaponItem", remap = false)
public abstract class SummonerWeaponItemMixin {
    @Inject(method = "getSummonDamage", at = @At("RETURN"), cancellable = true, remap = false)
    private void tiered$applySummonDamageTier(@Nullable Player player, @NotNull ItemStack itemStack, CallbackInfoReturnable<Float> cir) {
        float modified = LyraCompat.applySummonDamage(itemStack, cir.getReturnValueF());
        if (modified != cir.getReturnValueF()) {
            cir.setReturnValue(modified);
        }
    }

    @Inject(method = "getSummonKnockback", at = @At("RETURN"), cancellable = true, remap = false)
    private void tiered$applySummonKnockbackTier(@Nullable Player player, @NotNull ItemStack itemStack, CallbackInfoReturnable<Float> cir) {
        float modified = LyraCompat.applySummonKnockback(itemStack, cir.getReturnValueF());
        if (modified != cir.getReturnValueF()) {
            cir.setReturnValue(modified);
        }
    }

    @Inject(method = "getSummonArmorPierce", at = @At("RETURN"), cancellable = true, remap = false)
    private void tiered$applySummonArmorPierceTier(@Nullable Player player, @NotNull ItemStack itemStack, CallbackInfoReturnable<Float> cir) {
        float modified = LyraCompat.applySummonArmorPierce(itemStack, cir.getReturnValueF());
        if (modified != cir.getReturnValueF()) {
            cir.setReturnValue(modified);
        }
    }
}
