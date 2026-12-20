package draylar.tiered.event;

import draylar.tiered.Tiered;
import draylar.tiered.api.AttributeTemplate;
import draylar.tiered.api.CustomEntityAttributes;
import draylar.tiered.api.ModifierUtils;
import draylar.tiered.api.PotentialAttribute;
import draylar.tiered.compat.CuriosCompat;
import draylar.tiered.compat.lyra.LyraCompat;
import draylar.tiered.component.TierData;
import draylar.tiered.component.TieredDataComponents;
import draylar.tiered.network.TieredPayloads;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Arrays;

public final class TieredEvents {
    private TieredEvents() {
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(Tiered.ATTRIBUTE_DATA_LOADER);
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        event.getRelevantPlayers().forEach(player -> {
            TieredPayloads.sendAttributeSync(player);
            Tiered.updatePlayerItems(player);
        });
    }

    @SubscribeEvent
    public static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        TierData tierData = stack.get(TieredDataComponents.TIER.get());
        if (tierData == null) {
            return;
        }
        if (CuriosCompat.isCurio(stack)) {
            return;
        }
        // Respect explicitly overridden minecraft:attribute_modifiers component patches
        if (stack.getComponentsPatch().get(DataComponents.ATTRIBUTE_MODIFIERS) != null) {
            return;
        }

        PotentialAttribute potentialAttribute = Tiered.ATTRIBUTE_DATA_LOADER.getItemAttributes().get(tierData.tier());
        if (potentialAttribute == null) {
            return;
        }

        boolean isSummonerWeapon = LyraCompat.isSummonerWeapon(stack);
        for (AttributeTemplate template : potentialAttribute.getAttributes()) {
            // Per-minion summon attributes on SummonerWeaponItem are baked directly into
            // the summoned Minion via LyraCompat/SummonerWeaponItemMixin so they persist
            // even when the player switches away from the staff (and never double-scale).
            if (isSummonerWeapon && LyraCompat.isPerMinionSummonTemplate(template)) {
                continue;
            }
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                boolean matchesRequired = template.getRequiredEquipmentSlots() != null
                        && Arrays.asList(template.getRequiredEquipmentSlots()).contains(slot);
                boolean matchesOptional = template.getOptionalEquipmentSlots() != null
                        && Arrays.asList(template.getOptionalEquipmentSlots()).contains(slot)
                        && Tiered.isPreferredEquipmentSlot(stack, slot);

                if (matchesRequired || matchesOptional) {
                    EquipmentSlotGroup slotGroup = EquipmentSlotGroup.bySlot(slot);
                    template.realize((attr, mod) -> event.addModifier(attr, mod, slotGroup), slot.getName());
                }
            }
        }
    }

    @SubscribeEvent
    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer)) {
            return;
        }
        ItemStack stack = event.getCrafting();
        if (!stack.isEmpty() && stack.getMaxStackSize() <= 1) {
            ModifierUtils.setItemStackAttribute(stack, false);
        }
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        AttributeInstance instance = event.getEntity().getAttribute(CustomEntityAttributes.DIG_SPEED);
        if (instance == null || instance.getModifiers().isEmpty()) {
            return;
        }

        float speed = event.getNewSpeed();
        for (AttributeModifier modifier : instance.getModifiers()) {
            float amount = (float) modifier.amount();
            if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                speed += amount;
            } else {
                speed *= (amount + 1.0F);
            }
        }
        event.setNewSpeed(Math.max(0.0F, speed));
    }

    @SubscribeEvent
    public static void onCriticalHit(CriticalHitEvent event) {
        if (event.isCriticalHit()) {
            return;
        }
        AttributeInstance instance = event.getEntity().getAttribute(CustomEntityAttributes.CRIT_CHANCE);
        if (instance == null || instance.getModifiers().isEmpty()) {
            return;
        }

        double customChance = 0.0;
        for (AttributeModifier modifier : instance.getModifiers()) {
            customChance += modifier.amount();
        }

        if (customChance > 0.0 && event.getEntity().getRandom().nextDouble() < customChance) {
            event.setCriticalHit(true);
            if (event.getDamageMultiplier() <= 1.0F) {
                event.setDamageMultiplier(1.5F);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk()) {
            return;
        }
        if (!(event.getEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident) {
            return;
        }
        if (!(arrow.getOwner() instanceof ServerPlayer player)) {
            return;
        }

        AttributeInstance instance = player.getAttribute(CustomEntityAttributes.RANGE_ATTACK_DAMAGE);
        if (instance == null || instance.getModifiers().isEmpty()) {
            return;
        }

        double rangeDamage = arrow.getBaseDamage();
        for (AttributeModifier modifier : instance.getModifiers()) {
            double amount = modifier.amount();
            if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                rangeDamage += amount;
            } else {
                rangeDamage *= (amount + 1.0);
            }
        }
        arrow.setBaseDamage(Math.max(0.0, rangeDamage));
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof ThrownTrident trident)) {
            return;
        }
        if (!(trident.getOwner() instanceof ServerPlayer player)) {
            return;
        }

        AttributeInstance instance = player.getAttribute(CustomEntityAttributes.RANGE_ATTACK_DAMAGE);
        if (instance == null || instance.getModifiers().isEmpty()) {
            return;
        }

        float rangeDamage = event.getAmount();
        for (AttributeModifier modifier : instance.getModifiers()) {
            float amount = (float) modifier.amount();
            if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                rangeDamage += amount;
            } else {
                rangeDamage *= (amount + 1.0F);
            }
        }
        event.setAmount(Math.max(0.0F, rangeDamage));
    }
}
