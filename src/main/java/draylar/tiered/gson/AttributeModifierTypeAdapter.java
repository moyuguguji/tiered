package draylar.tiered.gson;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import draylar.tiered.Tiered;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.lang.reflect.Type;
import java.util.Locale;

public class AttributeModifierTypeAdapter implements JsonDeserializer<AttributeModifier>, JsonSerializer<AttributeModifier> {
    private static final String JSON_NAME_KEY = "name";
    private static final String JSON_ID_KEY = "id";
    private static final String JSON_AMOUNT_KEY = "amount";
    private static final String JSON_OPERATION_KEY = "operation";

    @Override
    public AttributeModifier deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
        JsonObject jsonObject = json.getAsJsonObject();

        String rawName;
        if (jsonObject.has(JSON_NAME_KEY)) {
            rawName = jsonObject.get(JSON_NAME_KEY).getAsString();
        } else if (jsonObject.has(JSON_ID_KEY)) {
            rawName = jsonObject.get(JSON_ID_KEY).getAsString();
        } else {
            throw new JsonParseException("Entity Attribute Modifier requires a name or id!");
        }

        if (!jsonObject.has(JSON_AMOUNT_KEY)) {
            throw new JsonParseException("Entity Attribute Modifier requires an amount!");
        }
        if (!jsonObject.has(JSON_OPERATION_KEY)) {
            throw new JsonParseException("Entity Attribute Modifier requires an operation!");
        }

        double amount = jsonObject.get(JSON_AMOUNT_KEY).getAsDouble();
        AttributeModifier.Operation operation = parseOperation(jsonObject.get(JSON_OPERATION_KEY).getAsString());
        ResourceLocation id = parseModifierId(rawName);
        return new AttributeModifier(id, amount, operation);
    }

    @Override
    public JsonElement serialize(AttributeModifier src, Type typeOfSrc, JsonSerializationContext context) {
        JsonObject obj = new JsonObject();
        obj.addProperty(JSON_AMOUNT_KEY, src.amount());
        obj.addProperty(JSON_OPERATION_KEY, src.operation().name());
        obj.addProperty(JSON_NAME_KEY, src.id().toString());
        return obj;
    }

    private static AttributeModifier.Operation parseOperation(String raw) {
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ADDITION", "ADD_VALUE" -> AttributeModifier.Operation.ADD_VALUE;
            case "MULTIPLY_BASE", "ADD_MULTIPLIED_BASE" -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
            case "MULTIPLY_TOTAL", "ADD_MULTIPLIED_TOTAL" -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
            default -> throw new JsonParseException("Unknown attribute modifier operation: " + raw);
        };
    }

    private static ResourceLocation parseModifierId(String rawName) {
        ResourceLocation parsed = ResourceLocation.tryParse(rawName);
        if (parsed != null) {
            return parsed;
        }
        String sanitized = rawName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_./-]", "_");
        if (sanitized.isEmpty()) {
            sanitized = "modifier";
        }
        return Tiered.id(sanitized);
    }
}
