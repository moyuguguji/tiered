package draylar.tiered.compat;

import draylar.tiered.Tiered;
import draylar.tiered.api.PotentialAttribute;
import draylar.tiered.component.TierData;
import draylar.tiered.component.TieredDataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.util.thread.EffectiveSide;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.event.CurioAttributeModifierEvent;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class CuriosCompat {
    private CuriosCompat() {
    }

    public static boolean isCurio(Item item) {
        return isCurio(item.getDefaultInstance());
    }

    public static boolean isCurio(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        boolean isClient = EffectiveSide.get().isClient();
        // Only check whether the stack actually has valid Curios slots; do not fall back to
        // CuriosApi.getCurio(stack) because mods like stealth_and_alert register CuriosCapability.ITEM
        // for every item in the game.
        return !CuriosApi.getItemStackSlots(stack, isClient).isEmpty();
    }

    public static int getRandomHash() {
        int random = ThreadLocalRandom.current().nextInt();
        while (random < 100 && random > -100) {
            random = ThreadLocalRandom.current().nextInt();
        }
        return random;
    }

    @SubscribeEvent
    public static void onCurioAttributeModifiers(CurioAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        TierData tierData = stack.get(TieredDataComponents.TIER.get());
        if (tierData == null) {
            return;
        }

        PotentialAttribute potentialAttribute = Tiered.ATTRIBUTE_DATA_LOADER.getItemAttributes().get(tierData.tier());
        if (potentialAttribute == null) {
            return;
        }

        SlotContext slotContext = event.getSlotContext();
        int hash = tierData.hash();
        String suffix = "curio_" + slotContext.identifier() + "_" + slotContext.index() + "_" + Integer.toUnsignedString(hash);
        potentialAttribute.getAttributes().forEach(template ->
                template.realize(event::addModifier, suffix)
        );
    }

    public static void updatePlayerCurios(ServerPlayer player) {
        CuriosApi.getCuriosInventory(player).ifPresent(handler -> {
            for (Map.Entry<String, ICurioStacksHandler> entry : handler.getCurios().entrySet()) {
                IDynamicStackHandler stacks = entry.getValue().getStacks();
                for (int i = 0; i < stacks.getSlots(); i++) {
                    ItemStack stack = stacks.getStackInSlot(i);
                    if (!stack.isEmpty() && stack.has(TieredDataComponents.TIER.get())) {
                        Tiered.updateSingleItemStack(stack);
                        stacks.setStackInSlot(i, stack);
                    }
                }
            }
        });
    }
}
