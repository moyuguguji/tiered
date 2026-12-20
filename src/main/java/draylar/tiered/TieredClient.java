package draylar.tiered;

import draylar.tiered.api.PotentialAttribute;
import draylar.tiered.event.TieredClientEvents;
import draylar.tiered.reforge.ReforgeScreen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

import java.util.HashMap;
import java.util.Map;

@Mod(value = Tiered.MOD_ID, dist = Dist.CLIENT)
public class TieredClient {
    public static final Map<ResourceLocation, PotentialAttribute> CACHED_ATTRIBUTES = new HashMap<>();

    public TieredClient(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modEventBus.addListener(this::onRegisterMenuScreens);
        NeoForge.EVENT_BUS.register(TieredClientEvents.class);
    }

    private void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.register(Tiered.REFORGE_MENU.get(), ReforgeScreen::new);
    }
}
