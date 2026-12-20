package draylar.tiered.event;

import com.google.common.collect.LinkedListMultimap;
import com.google.common.collect.Multimap;
import com.mojang.blaze3d.systems.RenderSystem;
import draylar.tiered.Tiered;
import draylar.tiered.api.PotentialAttribute;
import draylar.tiered.compat.CuriosCompat;
import draylar.tiered.compat.lyra.LyraCompat;
import draylar.tiered.component.TierData;
import draylar.tiered.component.TieredDataComponents;
import draylar.tiered.config.TieredConfig;
import draylar.tiered.network.TieredPayloads;
import draylar.tiered.reforge.ReforgeScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.AddAttributeTooltipsEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.GatherSkippedAttributeTooltipsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;
import net.neoforged.neoforge.common.util.AttributeUtil;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;

public final class TieredClientEvents {
    private TieredClientEvents() {
    }

    @SubscribeEvent
    public static void onAnvilRenderBackground(ContainerScreenEvent.Render.Background event) {
        if (!(event.getContainerScreen() instanceof AnvilScreen screen)) {
            return;
        }

        GuiGraphics guiGraphics = event.getGuiGraphics();
        int leftPos = screen.getGuiLeft();
        int topPos = screen.getGuiTop();
        int xOffset = TieredConfig.X_ICON_POSITION.get();
        int yOffset = TieredConfig.Y_ICON_POSITION.get();

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        guiGraphics.blit(ReforgeScreen.TEXTURE, leftPos + xOffset, topPos - 23 + yOffset, 0, 166, 24, 27);
        guiGraphics.blit(ReforgeScreen.TEXTURE, leftPos + 25 + xOffset, topPos - 21 + yOffset, 48, 166, 24, 21);
    }

    @SubscribeEvent
    public static void onAnvilRenderPost(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AnvilScreen screen)) {
            return;
        }

        int mouseX = event.getMouseX();
        int mouseY = event.getMouseY();
        if (isHoveringReforgeTab(screen, mouseX, mouseY)) {
            event.getGuiGraphics().renderTooltip(
                    Minecraft.getInstance().font,
                    Component.translatable("screen.tiered.reforging_screen"),
                    mouseX,
                    mouseY
            );
        }
    }

    @SubscribeEvent
    public static void onAnvilMouseClicked(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof AnvilScreen screen)) {
            return;
        }
        if (event.getButton() != 0) {
            return;
        }
        if (screen.getSlotUnderMouse() != null) {
            return;
        }

        if (isHoveringReforgeTab(screen, event.getMouseX(), event.getMouseY())) {
            Minecraft mc = Minecraft.getInstance();
            PacketDistributor.sendToServer(new TieredPayloads.OpenScreenPayload(
                    (int) mc.mouseHandler.xpos(),
                    (int) mc.mouseHandler.ypos(),
                    true
            ));
            event.setCanceled(true);
        }
    }

    private static boolean isHoveringReforgeTab(AnvilScreen screen, double mouseX, double mouseY) {
        int xOffset = TieredConfig.X_ICON_POSITION.get();
        int yOffset = TieredConfig.Y_ICON_POSITION.get();
        double relX = mouseX - screen.getGuiLeft();
        double relY = mouseY - screen.getGuiTop();
        int boxX = 26 + xOffset;
        int boxY = -20 + yOffset;
        return relX >= boxX - 1 && relX < boxX + 22 + 1 && relY >= boxY - 1 && relY < boxY + 19 + 1;
    }

    @SubscribeEvent
    public static void onGatherSkippedAttributeTooltips(GatherSkippedAttributeTooltipsEvent event) {
        ItemStack stack = event.getStack();
        if (shouldCustomRenderAttributeTooltips(stack)) {
            event.setSkipAll(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAddAttributeTooltips(AddAttributeTooltipsEvent event) {
        ItemStack stack = event.getStack();
        if (!shouldCustomRenderAttributeTooltips(stack)) {
            return;
        }

        ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        if (!modifiers.showInTooltip()) {
            return;
        }

        TierData tierData = stack.get(TieredDataComponents.TIER.get());
        if (tierData == null) {
            return;
        }
        PotentialAttribute potentialAttribute = Tiered.ATTRIBUTE_DATA_LOADER.getItemAttributes().get(tierData.tier());
        if (potentialAttribute == null) {
            return;
        }

        AttributeTooltipContext ctx = event.getContext();
        for (EquipmentSlotGroup group : EquipmentSlotGroup.values()) {
            Multimap<Holder<Attribute>, AttributeModifier> allModifiers = AttributeUtil.getSortedModifiers(stack, group);
            if (allModifiers.isEmpty()) {
                continue;
            }

            Multimap<Holder<Attribute>, AttributeModifier> vanillaFirst = LinkedListMultimap.create();
            Multimap<Holder<Attribute>, AttributeModifier> tieredSecond = LinkedListMultimap.create();

            for (Map.Entry<Holder<Attribute>, AttributeModifier> entry : allModifiers.entries()) {
                if (Tiered.MOD_ID.equals(entry.getValue().id().getNamespace())) {
                    tieredSecond.put(entry.getKey(), entry.getValue());
                } else {
                    vanillaFirst.put(entry.getKey(), entry.getValue());
                }
            }

            event.addTooltipLines(
                    Component.empty(),
                    Component.translatable("item.modifiers." + group.getSerializedName()).withStyle(ChatFormatting.GRAY)
            );

            if (!vanillaFirst.isEmpty()) {
                AttributeUtil.applyTextFor(stack, event::addTooltipLines, vanillaFirst, ctx);
            }

            for (Map.Entry<Holder<Attribute>, AttributeModifier> entry : tieredSecond.entries()) {
                AttributeModifier mod = entry.getValue();
                if (mod.amount() == 0.0) {
                    continue;
                }
                MutableComponent comp = entry.getKey().value().toComponent(mod, ctx.flag());
                event.addTooltipLines(comp.withStyle(potentialAttribute.getStyle()));
            }
        }

        if (LyraCompat.isSummonerWeapon(stack)) {
            Multimap<Holder<Attribute>, AttributeModifier> summonModifiers = LinkedListMultimap.create();
            LyraCompat.collectTooltipModifiers(stack, potentialAttribute, summonModifiers::put);
            if (!summonModifiers.isEmpty()) {
                event.addTooltipLines(
                        Component.empty(),
                        Component.translatable("tiered.item.modifiers.summon").withStyle(ChatFormatting.GRAY)
                );
                for (Map.Entry<Holder<Attribute>, AttributeModifier> entry : summonModifiers.entries()) {
                    AttributeModifier mod = entry.getValue();
                    if (mod.amount() == 0.0) {
                        continue;
                    }
                    MutableComponent comp = entry.getKey().value().toComponent(mod, ctx.flag());
                    event.addTooltipLines(comp.withStyle(potentialAttribute.getStyle()));
                }
            }
        }
    }

    private static boolean shouldCustomRenderAttributeTooltips(ItemStack stack) {
        if (stack.isEmpty() || CuriosCompat.isCurio(stack)) {
            return false;
        }
        TierData tierData = stack.get(TieredDataComponents.TIER.get());
        if (tierData == null) {
            return false;
        }
        return Tiered.ATTRIBUTE_DATA_LOADER.getItemAttributes().containsKey(tierData.tier());
    }
}
