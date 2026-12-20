package draylar.tiered.compat.lyra;

import draylar.tiered.Tiered;
import draylar.tiered.api.AttributeTemplate;
import draylar.tiered.api.PotentialAttribute;
import draylar.tiered.component.TierData;
import draylar.tiered.component.TieredDataComponents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

public final class LyraCompat {
    public static final String MOD_ID = "lyra";
    public static final ResourceLocation SUMMON_DAMAGE_ID = ResourceLocation.fromNamespaceAndPath(MOD_ID, "summon_damage");
    public static final ResourceLocation SUMMON_KNOCKBACK_ID = ResourceLocation.fromNamespaceAndPath(MOD_ID, "summon_knockback");
    public static final ResourceLocation SUMMON_ARMOR_PIERCE_ID = ResourceLocation.fromNamespaceAndPath(MOD_ID, "summon_armor_pierce");

    private static final Set<ResourceLocation> PER_MINION_ATTRIBUTES = Set.of(
            SUMMON_DAMAGE_ID,
            SUMMON_KNOCKBACK_ID,
            SUMMON_ARMOR_PIERCE_ID
    );

    private static volatile boolean classResolved = false;
    private static volatile Class<?> summonerWeaponClass = null;

    private LyraCompat() {
    }

    private static Class<?> getSummonerWeaponClass() {
        if (!classResolved) {
            synchronized (LyraCompat.class) {
                if (!classResolved) {
                    Class<?> cls = null;
                    if (ModList.get().isLoaded(MOD_ID)) {
                        try {
                            cls = Class.forName("first.lyra.common.item.SummonerWeaponItem");
                        } catch (ClassNotFoundException e) {
                            Tiered.LOGGER.warn("Lyra mod detected, but SummonerWeaponItem class was not found.", e);
                        }
                    }
                    summonerWeaponClass = cls;
                    classResolved = true;
                }
            }
        }
        return summonerWeaponClass;
    }

    public static boolean isLoaded() {
        return getSummonerWeaponClass() != null;
    }

    public static boolean isSummonerWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Class<?> cls = getSummonerWeaponClass();
        return cls != null && cls.isInstance(stack.getItem());
    }

    public static boolean isPerMinionSummonAttribute(ResourceLocation attributeId) {
        return attributeId != null && PER_MINION_ATTRIBUTES.contains(attributeId);
    }

    public static boolean isPerMinionSummonTemplate(AttributeTemplate template) {
        return isPerMinionSummonAttribute(AttributeTemplate.resolveAttributeId(template.getAttributeTypeID()));
    }

    public static float applySummonDamage(ItemStack stack, float currentDamage) {
        return applyMultiplierModifiers(stack, SUMMON_DAMAGE_ID, currentDamage);
    }

    public static float applySummonKnockback(ItemStack stack, float currentKnockback) {
        return applyMultiplierModifiers(stack, SUMMON_KNOCKBACK_ID, currentKnockback);
    }

    public static float applySummonArmorPierce(ItemStack stack, float currentArmorPierce) {
        List<AttributeModifier> modifiers = collectModifiers(stack, SUMMON_ARMOR_PIERCE_ID);
        if (modifiers.isEmpty()) {
            return currentArmorPierce;
        }
        return computeFlatValue(currentArmorPierce, modifiers);
    }

    private static float applyMultiplierModifiers(ItemStack stack, ResourceLocation attributeId, float currentValue) {
        List<AttributeModifier> modifiers = collectModifiers(stack, attributeId);
        if (modifiers.isEmpty()) {
            return currentValue;
        }
        return computeScaledMultiplier(currentValue, modifiers);
    }

    public static float computeScaledMultiplier(float baseValue, List<AttributeModifier> modifiers) {
        double addValue = 0.0;
        double mulBase = 0.0;
        double mulTotal = 1.0;

        for (AttributeModifier mod : modifiers) {
            switch (mod.operation()) {
                case ADD_VALUE -> addValue += mod.amount();
                case ADD_MULTIPLIED_BASE -> mulBase += mod.amount();
                case ADD_MULTIPLIED_TOTAL -> mulTotal *= (1.0 + mod.amount());
            }
        }

        double factor = (1.0 + addValue) * (1.0 + mulBase) * mulTotal;
        return (float) Math.max(0.0, baseValue * factor);
    }

    public static float computeFlatValue(float baseValue, List<AttributeModifier> modifiers) {
        double addValue = 0.0;
        double mulBase = 0.0;
        double mulTotal = 1.0;

        for (AttributeModifier mod : modifiers) {
            switch (mod.operation()) {
                case ADD_VALUE -> addValue += mod.amount();
                case ADD_MULTIPLIED_BASE -> mulBase += mod.amount();
                case ADD_MULTIPLIED_TOTAL -> mulTotal *= (1.0 + mod.amount());
            }
        }

        double value = (baseValue + addValue) * (1.0 + mulBase) * mulTotal;
        return (float) Math.max(0.0, value);
    }

    public static boolean matchesSummonerWeaponSlot(AttributeTemplate template) {
        if (template.hasSummonSlot()) {
            return true;
        }
        if (!template.hasAnyDeclaredSlot()) {
            return true;
        }
        EquipmentSlot[] required = template.getRequiredEquipmentSlots();
        EquipmentSlot[] optional = template.getOptionalEquipmentSlots();
        if (required != null && (Arrays.asList(required).contains(EquipmentSlot.MAINHAND)
                || Arrays.asList(required).contains(EquipmentSlot.OFFHAND))) {
            return true;
        }
        return optional != null && (Arrays.asList(optional).contains(EquipmentSlot.MAINHAND)
                || Arrays.asList(optional).contains(EquipmentSlot.OFFHAND));
    }

    private static List<AttributeModifier> collectModifiers(ItemStack stack, ResourceLocation attributeId) {
        if (stack.isEmpty() || !isSummonerWeapon(stack)) {
            return List.of();
        }
        if (stack.getComponentsPatch().get(DataComponents.ATTRIBUTE_MODIFIERS) != null) {
            return List.of();
        }
        TierData tierData = stack.get(TieredDataComponents.TIER.get());
        if (tierData == null) {
            return List.of();
        }
        PotentialAttribute potentialAttribute = Tiered.ATTRIBUTE_DATA_LOADER.getItemAttributes().get(tierData.tier());
        if (potentialAttribute == null) {
            return List.of();
        }

        List<AttributeModifier> result = new ArrayList<>();
        for (AttributeTemplate template : potentialAttribute.getAttributes()) {
            ResourceLocation resolved = AttributeTemplate.resolveAttributeId(template.getAttributeTypeID());
            if (attributeId.equals(resolved) && matchesSummonerWeaponSlot(template)) {
                result.add(template.getEntityAttributeModifier());
            }
        }
        return result;
    }

    public static void collectTooltipModifiers(
            ItemStack stack,
            PotentialAttribute potentialAttribute,
            BiConsumer<Holder<Attribute>, AttributeModifier> consumer
    ) {
        if (!isSummonerWeapon(stack) || potentialAttribute == null) {
            return;
        }
        if (stack.getComponentsPatch().get(DataComponents.ATTRIBUTE_MODIFIERS) != null) {
            return;
        }
        for (AttributeTemplate template : potentialAttribute.getAttributes()) {
            ResourceLocation resolved = AttributeTemplate.resolveAttributeId(template.getAttributeTypeID());
            if (!isPerMinionSummonAttribute(resolved) || !matchesSummonerWeaponSlot(template)) {
                continue;
            }
            Optional<Holder.Reference<Attribute>> holderOpt = BuiltInRegistries.ATTRIBUTE.getHolder(resolved);
            if (holderOpt.isPresent()) {
                consumer.accept(holderOpt.get(), template.getEntityAttributeModifier());
            }
        }
    }
}
