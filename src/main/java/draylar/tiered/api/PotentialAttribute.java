package draylar.tiered.api;

import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;

public class PotentialAttribute {
    private final String id;
    private final List<ItemVerifier> verifiers;
    private final int weight;
    private final Style style;
    private final List<AttributeTemplate> attributes;
    private final HashMap<String, Object> nbtValues;

    public PotentialAttribute(
            String id,
            List<ItemVerifier> verifiers,
            int weight,
            Style style,
            List<AttributeTemplate> attributes,
            @Nullable HashMap<String, Object> nbtValues
    ) {
        this.id = id;
        this.verifiers = verifiers;
        this.weight = weight;
        this.style = style;
        this.attributes = attributes;
        this.nbtValues = nbtValues;
    }

    public String getID() {
        return this.id;
    }

    public List<ItemVerifier> getVerifiers() {
        return this.verifiers;
    }

    public int getWeight() {
        return this.weight;
    }

    public boolean isValid(ResourceLocation itemId) {
        if (this.verifiers == null) {
            return false;
        }
        for (ItemVerifier verifier : this.verifiers) {
            if (verifier != null && verifier.isValid(itemId)) {
                return true;
            }
        }
        return false;
    }

    public Style getStyle() {
        return this.style != null ? this.style : Style.EMPTY;
    }

    public List<AttributeTemplate> getAttributes() {
        return this.attributes != null ? this.attributes : List.of();
    }

    @Nullable
    public HashMap<String, Object> getNbtValues() {
        return this.nbtValues;
    }
}
