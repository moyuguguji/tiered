package draylar.tiered.api;

import com.google.gson.annotations.SerializedName;
import draylar.tiered.Tiered;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiConsumer;

public class AttributeTemplate {
    public static final String SUMMON_SLOT = "summon";

    @SerializedName("type")
    private final String attributeTypeID;

    @SerializedName("modifier")
    private final AttributeModifier entityAttributeModifier;

    @SerializedName("required_equipment_slots")
    private final String[] requiredEquipmentSlotNames;

    @SerializedName("optional_equipment_slots")
    private final String[] optionalEquipmentSlotNames;

    public AttributeTemplate(
            String attributeTypeID,
            AttributeModifier entityAttributeModifier,
            EquipmentSlot[] requiredEquipmentSlots,
            EquipmentSlot[] optionalEquipmentSlots
    ) {
        this(
                attributeTypeID,
                entityAttributeModifier,
                toSlotNames(requiredEquipmentSlots),
                toSlotNames(optionalEquipmentSlots)
        );
    }

    public AttributeTemplate(
            String attributeTypeID,
            AttributeModifier entityAttributeModifier,
            String[] requiredEquipmentSlotNames,
            String[] optionalEquipmentSlotNames
    ) {
        this.attributeTypeID = attributeTypeID;
        this.entityAttributeModifier = entityAttributeModifier;
        this.requiredEquipmentSlotNames = requiredEquipmentSlotNames;
        this.optionalEquipmentSlotNames = optionalEquipmentSlotNames;
    }

    public EquipmentSlot[] getRequiredEquipmentSlots() {
        return parseVanillaSlots(this.requiredEquipmentSlotNames);
    }

    public EquipmentSlot[] getOptionalEquipmentSlots() {
        return parseVanillaSlots(this.optionalEquipmentSlotNames);
    }

    public String[] getRequiredEquipmentSlotNames() {
        return this.requiredEquipmentSlotNames;
    }

    public String[] getOptionalEquipmentSlotNames() {
        return this.optionalEquipmentSlotNames;
    }

    public boolean hasSummonSlot() {
        return containsSlotName(this.requiredEquipmentSlotNames, SUMMON_SLOT)
                || containsSlotName(this.optionalEquipmentSlotNames, SUMMON_SLOT);
    }

    public boolean hasAnyDeclaredSlot() {
        return (this.requiredEquipmentSlotNames != null && this.requiredEquipmentSlotNames.length > 0)
                || (this.optionalEquipmentSlotNames != null && this.optionalEquipmentSlotNames.length > 0);
    }

    public AttributeModifier getEntityAttributeModifier() {
        return this.entityAttributeModifier;
    }

    public String getAttributeTypeID() {
        return this.attributeTypeID;
    }

    public void realize(BiConsumer<Holder<Attribute>, AttributeModifier> consumer, String suffix) {
        ResourceLocation attributeId = resolveAttributeId(this.attributeTypeID);
        if (attributeId == null) {
            Tiered.LOGGER.warn("Invalid attribute type identifier '{}' in tiered item_attributes.", this.attributeTypeID);
            return;
        }

        Optional<Holder.Reference<Attribute>> holderOpt = BuiltInRegistries.ATTRIBUTE.getHolder(attributeId);
        if (holderOpt.isEmpty()) {
            Tiered.LOGGER.warn(
                    "{} was referenced as an attribute type, but it does not exist! A data file in /tiered/item_attributes/ has an invalid type property.",
                    this.attributeTypeID
            );
            return;
        }

        String baseName = sanitizePath(this.entityAttributeModifier.id().getPath());
        String cleanSuffix = sanitizePath(suffix);
        ResourceLocation modifierId = Tiered.id("mod/" + baseName + "_" + cleanSuffix);
        AttributeModifier cloneModifier = new AttributeModifier(
                modifierId,
                this.entityAttributeModifier.amount(),
                this.entityAttributeModifier.operation()
        );
        consumer.accept(holderOpt.get(), cloneModifier);
    }

    public static ResourceLocation resolveAttributeId(String rawId) {
        if (rawId == null || rawId.isEmpty()) {
            return null;
        }
        // Backward compatibility for Fabric 1.18 reach-entity-attributes -> MC 1.21.1 vanilla attributes
        return switch (rawId) {
            case "reach-entity-attributes:reach" -> ResourceLocation.withDefaultNamespace("player.block_interaction_range");
            case "reach-entity-attributes:attack_range" -> ResourceLocation.withDefaultNamespace("player.entity_interaction_range");
            default -> ResourceLocation.tryParse(rawId);
        };
    }

    private static String[] toSlotNames(EquipmentSlot[] slots) {
        if (slots == null) {
            return null;
        }
        String[] names = new String[slots.length];
        for (int i = 0; i < slots.length; i++) {
            names[i] = slots[i].getName();
        }
        return names;
    }

    private static boolean containsSlotName(String[] names, String target) {
        if (names == null) {
            return false;
        }
        for (String name : names) {
            if (name != null && target.equalsIgnoreCase(name.trim())) {
                return true;
            }
        }
        return false;
    }

    private static EquipmentSlot[] parseVanillaSlots(String[] names) {
        if (names == null) {
            return null;
        }
        List<EquipmentSlot> parsed = new ArrayList<>(names.length);
        for (String raw : names) {
            if (raw == null) {
                continue;
            }
            String trimmed = raw.trim();
            if (trimmed.isEmpty() || SUMMON_SLOT.equalsIgnoreCase(trimmed)) {
                continue;
            }
            try {
                parsed.add(EquipmentSlot.byName(trimmed.toLowerCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                try {
                    parsed.add(EquipmentSlot.valueOf(trimmed.toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException e) {
                    Tiered.LOGGER.warn("Unknown equipment slot '{}' in tiered item_attributes.", raw);
                }
            }
        }
        return parsed.toArray(new EquipmentSlot[0]);
    }

    private static String sanitizePath(String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.' || c == '/') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.isEmpty() ? "modifier" : sb.toString();
    }
}
