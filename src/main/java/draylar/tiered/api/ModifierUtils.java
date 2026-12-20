package draylar.tiered.api;

import draylar.tiered.Tiered;
import draylar.tiered.compat.CuriosCompat;
import draylar.tiered.component.TierData;
import draylar.tiered.component.TieredDataComponents;
import draylar.tiered.config.TieredConfig;
import draylar.tiered.util.SortList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.Unbreakable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class ModifierUtils {
    private ModifierUtils() {
    }

    @Nullable
    public static ResourceLocation getRandomAttributeIDFor(Item item, boolean reforge) {
        List<ResourceLocation> potentialAttributes = new ArrayList<>();
        List<Integer> attributeWeights = new ArrayList<>();
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);

        Tiered.ATTRIBUTE_DATA_LOADER.getItemAttributes().forEach((id, attribute) -> {
            if (attribute.isValid(itemId) && (attribute.getWeight() > 0 || reforge)) {
                ResourceLocation attrId = ResourceLocation.tryParse(attribute.getID());
                if (attrId != null) {
                    potentialAttributes.add(attrId);
                    attributeWeights.add(reforge ? attribute.getWeight() + 1 : attribute.getWeight());
                }
            }
        });

        if (reforge && attributeWeights.size() > 2) {
            SortList.concurrentSort(attributeWeights, attributeWeights, potentialAttributes);
            int maxWeight = attributeWeights.get(attributeWeights.size() - 1);
            float reforgeMod = TieredConfig.REFORGE_MODIFIER.get().floatValue();

            for (int i = 0; i < attributeWeights.size(); i++) {
                if (attributeWeights.get(i) > maxWeight / 2) {
                    attributeWeights.set(i, Math.max(1, (int) (attributeWeights.get(i) * reforgeMod)));
                }
            }
        }

        if (potentialAttributes.isEmpty()) {
            return null;
        }

        int totalWeight = 0;
        for (Integer weight : attributeWeights) {
            totalWeight += weight;
        }
        if (totalWeight <= 0) {
            return potentialAttributes.get(ThreadLocalRandom.current().nextInt(potentialAttributes.size()));
        }

        int randomChoice = ThreadLocalRandom.current().nextInt(totalWeight);
        SortList.concurrentSort(attributeWeights, attributeWeights, potentialAttributes);

        for (int i = 0; i < attributeWeights.size(); i++) {
            if (randomChoice < attributeWeights.get(i)) {
                return potentialAttributes.get(i);
            }
            randomChoice -= attributeWeights.get(i);
        }

        return potentialAttributes.get(ThreadLocalRandom.current().nextInt(potentialAttributes.size()));
    }

    public static void setItemStackAttribute(ItemStack stack, boolean reforge) {
        if (stack.isEmpty() || stack.has(TieredDataComponents.TIER.get())) {
            return;
        }

        ResourceLocation potentialAttributeID = getRandomAttributeIDFor(stack.getItem(), reforge);
        if (potentialAttributeID == null) {
            return;
        }

        applyAttributeToStack(stack, potentialAttributeID, CuriosCompat.isCurio(stack) ? CuriosCompat.getRandomHash() : 0);
    }

    public static void applyAttributeToStack(ItemStack stack, ResourceLocation tierId, int existingHash) {
        PotentialAttribute potentialAttribute = Tiered.ATTRIBUTE_DATA_LOADER.getItemAttributes().get(tierId);
        if (potentialAttribute == null) {
            return;
        }

        int hash = existingHash;
        if (hash == 0 && CuriosCompat.isCurio(stack)) {
            hash = CuriosCompat.getRandomHash();
        }

        int appliedDurableDelta = applyDurableModifier(stack, potentialAttribute);
        applyNbtValues(stack, potentialAttribute.getNbtValues());

        stack.set(TieredDataComponents.TIER.get(), new TierData(tierId, hash, appliedDurableDelta));
    }

    public static void removeItemStackAttribute(ItemStack stack) {
        TierData tierData = stack.get(TieredDataComponents.TIER.get());
        if (tierData == null) {
            return;
        }

        if (tierData.durableDelta() != 0 && stack.has(DataComponents.MAX_DAMAGE)) {
            int currentMax = stack.getOrDefault(DataComponents.MAX_DAMAGE, 0);
            int restoredMax = Math.max(1, currentMax - tierData.durableDelta());
            stack.set(DataComponents.MAX_DAMAGE, restoredMax);
            if (stack.getDamageValue() >= restoredMax) {
                stack.setDamageValue(Math.max(0, restoredMax - 1));
            }
        }

        PotentialAttribute potentialAttribute = Tiered.ATTRIBUTE_DATA_LOADER.getItemAttributes().get(tierData.tier());
        if (potentialAttribute != null && potentialAttribute.getNbtValues() != null && !potentialAttribute.getNbtValues().isEmpty()) {
            List<String> keysToRemove = new ArrayList<>();
            for (String key : potentialAttribute.getNbtValues().keySet()) {
                if ("Unbreakable".equals(key)) {
                    stack.remove(DataComponents.UNBREAKABLE);
                } else if (!"Damage".equals(key)) {
                    keysToRemove.add(key);
                }
            }
            if (!keysToRemove.isEmpty() && stack.has(DataComponents.CUSTOM_DATA)) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                    for (String key : keysToRemove) {
                        tag.remove(key);
                    }
                });
                CustomData after = stack.get(DataComponents.CUSTOM_DATA);
                if (after != null && after.isEmpty()) {
                    stack.remove(DataComponents.CUSTOM_DATA);
                }
            }
        }

        stack.remove(TieredDataComponents.TIER.get());
    }

    private static int applyDurableModifier(ItemStack stack, PotentialAttribute potentialAttribute) {
        int baseMaxDamage = stack.getOrDefault(DataComponents.MAX_DAMAGE, 0);
        if (baseMaxDamage <= 0) {
            return 0;
        }

        for (AttributeTemplate template : potentialAttribute.getAttributes()) {
            if ("tiered:generic.durable".equals(template.getAttributeTypeID())) {
                AttributeModifier mod = template.getEntityAttributeModifier();
                double rounded = Math.round(mod.amount() * 100.0) / 100.0;
                int delta;
                if (mod.operation() == AttributeModifier.Operation.ADD_VALUE
                        && Math.abs(rounded) >= 1.0
                        && Math.abs(rounded % 1.0) < 1.0E-4) {
                    delta = (int) Math.round(rounded);
                } else {
                    delta = (int) (rounded * baseMaxDamage);
                }

                int newMaxDamage = Math.max(1, baseMaxDamage + delta);
                int actualDelta = newMaxDamage - baseMaxDamage;
                if (actualDelta != 0) {
                    stack.set(DataComponents.MAX_DAMAGE, newMaxDamage);
                    if (stack.getDamageValue() >= newMaxDamage) {
                        stack.setDamageValue(Math.max(0, newMaxDamage - 1));
                    }
                }
                return actualDelta;
            }
        }
        return 0;
    }

    private static void applyNbtValues(ItemStack stack, @Nullable HashMap<String, Object> nbtValues) {
        if (nbtValues == null || nbtValues.isEmpty()) {
            return;
        }

        Map<String, Object> customEntries = new HashMap<>();
        for (Map.Entry<String, Object> entry : nbtValues.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if ("Unbreakable".equals(key) && value instanceof Boolean boolVal) {
                if (boolVal) {
                    stack.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
                } else {
                    stack.remove(DataComponents.UNBREAKABLE);
                }
            } else {
                customEntries.put(key, value);
            }
        }

        if (!customEntries.isEmpty()) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                for (Map.Entry<String, Object> entry : customEntries.entrySet()) {
                    String key = entry.getKey();
                    Object value = entry.getValue();
                    if (value instanceof String strVal) {
                        tag.putString(key, strVal);
                    } else if (value instanceof Boolean boolVal) {
                        tag.putBoolean(key, boolVal);
                    } else if (value instanceof Number numVal) {
                        double d = numVal.doubleValue();
                        if (Math.abs(d % 1.0) < 1.0E-4) {
                            tag.putInt(key, (int) Math.round(d));
                        } else {
                            tag.putDouble(key, Math.round(d * 100.0) / 100.0);
                        }
                    }
                }
            });
        }
    }
}
