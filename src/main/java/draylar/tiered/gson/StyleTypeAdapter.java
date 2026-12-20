package draylar.tiered.gson;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Type;

public class StyleTypeAdapter implements JsonDeserializer<Style>, JsonSerializer<Style> {
    @Override
    public Style deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
        if (json == null || json.isJsonNull() || !json.isJsonObject()) {
            return Style.EMPTY;
        }
        JsonObject obj = json.getAsJsonObject();
        Style style = Style.EMPTY;

        if (obj.has("color") && !obj.get("color").isJsonNull()) {
            String colorStr = obj.get("color").getAsString();
            TextColor color = TextColor.parseColor(colorStr)
                    .result()
                    .orElseThrow(() -> new JsonParseException("Invalid text color: " + colorStr));
            style = style.withColor(color);
        }
        if (obj.has("bold") && !obj.get("bold").isJsonNull()) {
            style = style.withBold(obj.get("bold").getAsBoolean());
        }
        if (obj.has("italic") && !obj.get("italic").isJsonNull()) {
            style = style.withItalic(obj.get("italic").getAsBoolean());
        }
        if (obj.has("underlined") && !obj.get("underlined").isJsonNull()) {
            style = style.withUnderlined(obj.get("underlined").getAsBoolean());
        }
        if (obj.has("strikethrough") && !obj.get("strikethrough").isJsonNull()) {
            style = style.withStrikethrough(obj.get("strikethrough").getAsBoolean());
        }
        if (obj.has("obfuscated") && !obj.get("obfuscated").isJsonNull()) {
            style = style.withObfuscated(obj.get("obfuscated").getAsBoolean());
        }
        if (obj.has("insertion") && !obj.get("insertion").isJsonNull()) {
            style = style.withInsertion(obj.get("insertion").getAsString());
        }
        if (obj.has("font") && !obj.get("font").isJsonNull()) {
            ResourceLocation font = ResourceLocation.tryParse(obj.get("font").getAsString());
            if (font != null) {
                style = style.withFont(font);
            }
        }

        return style;
    }

    @Override
    public JsonElement serialize(Style src, Type typeOfSrc, JsonSerializationContext context) {
        JsonObject obj = new JsonObject();
        if (src == null || src.isEmpty()) {
            return obj;
        }
        if (src.getColor() != null) {
            obj.addProperty("color", src.getColor().serialize());
        }
        if (src.isBold()) {
            obj.addProperty("bold", true);
        }
        if (src.isItalic()) {
            obj.addProperty("italic", true);
        }
        if (src.isUnderlined()) {
            obj.addProperty("underlined", true);
        }
        if (src.isStrikethrough()) {
            obj.addProperty("strikethrough", true);
        }
        if (src.isObfuscated()) {
            obj.addProperty("obfuscated", true);
        }
        if (src.getInsertion() != null) {
            obj.addProperty("insertion", src.getInsertion());
        }
        if (!Style.DEFAULT_FONT.equals(src.getFont())) {
            obj.addProperty("font", src.getFont().toString());
        }
        return obj;
    }
}
