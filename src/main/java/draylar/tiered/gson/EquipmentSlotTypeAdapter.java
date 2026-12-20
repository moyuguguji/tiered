package draylar.tiered.gson;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import net.minecraft.world.entity.EquipmentSlot;

import java.lang.reflect.Type;
import java.util.Locale;

public class EquipmentSlotTypeAdapter implements JsonDeserializer<EquipmentSlot>, JsonSerializer<EquipmentSlot> {
    @Override
    public EquipmentSlot deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
        String raw = json.getAsString().trim();
        try {
            return EquipmentSlot.byName(raw.toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return EquipmentSlot.valueOf(raw.toUpperCase(Locale.ROOT));
        }
    }

    @Override
    public JsonElement serialize(EquipmentSlot src, Type typeOfSrc, JsonSerializationContext context) {
        return new JsonPrimitive(src.getName());
    }
}
