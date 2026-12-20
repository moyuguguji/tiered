package draylar.tiered.network;

import com.mojang.blaze3d.platform.InputConstants;
import draylar.tiered.Tiered;
import draylar.tiered.TieredClient;
import draylar.tiered.api.PotentialAttribute;
import draylar.tiered.data.AttributeDataLoader;
import draylar.tiered.reforge.ReforgeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

public final class TieredClientPayloadHandler {
    private TieredClientPayloadHandler() {
    }

    public static void handleAttributeSync(TieredPayloads.AttributeSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            TieredClient.CACHED_ATTRIBUTES.putAll(Tiered.ATTRIBUTE_DATA_LOADER.getItemAttributes());
            Map<ResourceLocation, PotentialAttribute> synced = new HashMap<>();
            payload.attributesJson().forEach((id, json) -> {
                PotentialAttribute pa = AttributeDataLoader.GSON.fromJson(json, PotentialAttribute.class);
                if (pa != null) {
                    synced.put(id, pa);
                }
            });
            Tiered.ATTRIBUTE_DATA_LOADER.replaceAll(synced);
        });
    }

    public static void handleReforgeReady(TieredPayloads.ReforgeReadyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof ReforgeScreen reforgeScreen && reforgeScreen.reforgeButton != null) {
                reforgeScreen.reforgeButton.setDisabled(payload.disableButton());
            }
        });
    }

    public static void handleSetMousePosition(TieredPayloads.SetMousePositionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.mouseHandler.xpos = payload.mouseX();
            mc.mouseHandler.ypos = payload.mouseY();
            InputConstants.grabOrReleaseMouse(mc.getWindow().getWindow(), InputConstants.CURSOR_NORMAL, payload.mouseX(), payload.mouseY());
        });
    }
}
