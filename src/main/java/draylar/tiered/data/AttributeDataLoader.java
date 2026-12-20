package draylar.tiered.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import draylar.tiered.api.PotentialAttribute;
import draylar.tiered.gson.AttributeModifierTypeAdapter;
import draylar.tiered.gson.EquipmentSlotTypeAdapter;
import draylar.tiered.gson.StyleTypeAdapter;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AttributeDataLoader extends SimpleJsonResourceReloadListener {
    public static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .registerTypeAdapter(AttributeModifier.class, new AttributeModifierTypeAdapter())
            .registerTypeAdapter(EquipmentSlot.class, new EquipmentSlotTypeAdapter())
            .registerTypeHierarchyAdapter(Style.class, new StyleTypeAdapter())
            .create();

    private static final Logger LOGGER = LogManager.getLogger();
    private Map<ResourceLocation, PotentialAttribute> itemAttributes = new ConcurrentHashMap<>();

    public AttributeDataLoader() {
        super(GSON, "item_attributes");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> loader, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, PotentialAttribute> readItemAttributes = new ConcurrentHashMap<>();

        for (Map.Entry<ResourceLocation, JsonElement> entry : loader.entrySet()) {
            ResourceLocation identifier = entry.getKey();
            try {
                PotentialAttribute itemAttribute = GSON.fromJson(entry.getValue(), PotentialAttribute.class);
                if (itemAttribute != null && itemAttribute.getID() != null) {
                    ResourceLocation id = ResourceLocation.tryParse(itemAttribute.getID());
                    if (id != null) {
                        readItemAttributes.put(id, itemAttribute);
                    } else {
                        LOGGER.error("Invalid attribute id '{}' in {}", itemAttribute.getID(), identifier);
                    }
                }
            } catch (JsonParseException | IllegalArgumentException e) {
                LOGGER.error("Parsing error loading tiered attribute {}", identifier, e);
            }
        }

        this.itemAttributes = readItemAttributes;
        LOGGER.info("Loaded {} tiered item attributes", readItemAttributes.size());
    }

    public Map<ResourceLocation, PotentialAttribute> getItemAttributes() {
        return this.itemAttributes;
    }

    public void replaceAll(Map<ResourceLocation, PotentialAttribute> syncedAttributes) {
        Map<ResourceLocation, PotentialAttribute> next = new ConcurrentHashMap<>(syncedAttributes);
        this.itemAttributes = next;
    }
}
