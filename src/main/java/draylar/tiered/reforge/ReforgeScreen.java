package draylar.tiered.reforge;

import com.mojang.blaze3d.systems.RenderSystem;
import draylar.tiered.Tiered;
import draylar.tiered.api.ModifierUtils;
import draylar.tiered.api.TieredItemTags;
import draylar.tiered.compat.CuriosCompat;
import draylar.tiered.config.TieredConfig;
import draylar.tiered.network.TieredPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.network.PacketDistributor;

public class ReforgeScreen extends AbstractContainerScreen<ReforgeMenu> implements ContainerListener {
    public static final ResourceLocation TEXTURE = Tiered.id("textures/gui/reforging_screen.png");

    public ReforgeButton reforgeButton;
    private ItemStack[] itemStacksA;
    private ItemStack[] itemStacksC;
    private static ItemStack[] itemStacksANone;

    public ReforgeScreen(ReforgeMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.titleLabelX = 60;
    }

    private static ItemStack[] getNoneStacks() {
        if (itemStacksANone == null) {
            ItemStack barrier = new ItemStack(Items.BARRIER);
            barrier.set(
                    DataComponents.CUSTOM_NAME,
                    Component.translatable("tip.none")
                            .withStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.RED))
            );
            itemStacksANone = new ItemStack[]{barrier};
        }
        return itemStacksANone;
    }

    @Override
    protected void init() {
        super.init();
        this.menu.addSlotListener(this);
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        this.reforgeButton = this.addRenderableWidget(new ReforgeButton(x + 95, y + 58, button -> {
            if (button instanceof ReforgeButton rb && !rb.disabled) {
                PacketDistributor.sendToServer(new TieredPayloads.ReforgePayload());
            }
        }));
        this.itemStacksA = getNoneStacks();
        this.itemStacksC = TieredItemTags.convertTagToItemStacks(TieredItemTags.REFORGE_ADDITION);
        if (this.itemStacksC.length == 0) {
            this.itemStacksC = getNoneStacks();
        }
    }

    @Override
    public void removed() {
        super.removed();
        this.menu.removeSlotListener(this);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
        this.renderTipItem(guiGraphics, mouseX, mouseY);
        int xOffset = TieredConfig.X_ICON_POSITION.get();
        int yOffset = TieredConfig.Y_ICON_POSITION.get();
        if (this.isHovering(xOffset, -21 + yOffset, 24, 21, mouseX, mouseY)) {
            guiGraphics.renderTooltip(this.font, Component.translatable("container.repair"), mouseX, mouseY);
        }
    }

    private void renderTipItem(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        long currentTime = System.currentTimeMillis() / 2000L;
        ItemStack[] stacksA = (this.itemStacksA != null && this.itemStacksA.length > 0) ? this.itemStacksA : getNoneStacks();
        ItemStack[] stacksC = (this.itemStacksC != null && this.itemStacksC.length > 0) ? this.itemStacksC : getNoneStacks();

        ItemStack itemStackA = stacksA[(int) (currentTime % stacksA.length)];
        ItemStack itemStackC = stacksC[(int) (currentTime % stacksC.length)];

        int itemPosAX = this.leftPos + 61;
        int itemPosAY = this.topPos + 23;
        guiGraphics.renderItem(itemStackA, itemPosAX, itemPosAY);
        if (mouseX >= itemPosAX && mouseX < itemPosAX + 16 && mouseY >= itemPosAY && mouseY < itemPosAY + 16) {
            guiGraphics.renderTooltip(this.font, itemStackA, mouseX, mouseY);
        }

        int itemPosBX = this.leftPos + 131;
        int itemPosBY = this.topPos + 23;
        guiGraphics.renderItem(itemStackC, itemPosBX, itemPosBY);
        if (mouseX >= itemPosBX && mouseX < itemPosBX + 16 && mouseY >= itemPosBY && mouseY < itemPosBY + 16) {
            guiGraphics.renderTooltip(this.font, itemStackC, mouseX, mouseY);
        }
    }

    @Override
    public void slotChanged(AbstractContainerMenu menu, int slotIndex, ItemStack stack) {
        if (slotIndex == 1) {
            this.itemStacksA = getRepairMaterialStack(stack);
        }
        if (this.itemStacksA == null || this.itemStacksA.length == 0) {
            this.itemStacksA = getNoneStacks();
        }
    }

    @Override
    public void dataChanged(AbstractContainerMenu menu, int dataSlotIndex, int value) {
    }

    public static ItemStack[] getRepairMaterialStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return getNoneStacks();
        }
        if (CuriosCompat.isCurio(stack)) {
            ItemStack[] curioItems = TieredItemTags.convertTagToItemStacks(TieredItemTags.REFORGE_CURIO_ITEM);
            if (curioItems.length == 0) {
                curioItems = TieredItemTags.convertTagToItemStacks(TieredItemTags.REFORGE_TRINKET_ITEM);
            }
            return curioItems.length > 0 ? curioItems : getNoneStacks();
        }

        if (stack.getItem() instanceof TieredItem tieredItem) {
            Ingredient repairIngredient = tieredItem.getTier().getRepairIngredient();
            if (repairIngredient != null && !repairIngredient.isEmpty()) {
                return repairIngredient.getItems();
            }
        } else if (stack.getItem() instanceof ArmorItem armorItem) {
            Ingredient repairIngredient = armorItem.getMaterial().value().repairIngredient().get();
            if (repairIngredient != null && !repairIngredient.isEmpty()) {
                return repairIngredient.getItems();
            }
        }

        if (ModifierUtils.getRandomAttributeIDFor(stack.getItem(), false) == null) {
            return getNoneStacks();
        }
        return TieredItemTags.convertTagToItemStacks(TieredItemTags.REFORGE_BASE_ITEM);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;
        guiGraphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        int xOffset = TieredConfig.X_ICON_POSITION.get();
        int yOffset = TieredConfig.Y_ICON_POSITION.get();
        guiGraphics.blit(TEXTURE, this.leftPos + xOffset, this.topPos - 21 + yOffset, 24, 166, 24, 25);
        guiGraphics.blit(TEXTURE, this.leftPos + 25 + xOffset, this.topPos - 23 + yOffset, 72, 166, 24, 27);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int xOffset = TieredConfig.X_ICON_POSITION.get();
        int yOffset = TieredConfig.Y_ICON_POSITION.get();
        if (this.minecraft != null && this.isHovering(xOffset, -21 + yOffset, 24, 21, mouseX, mouseY)) {
            PacketDistributor.sendToServer(new TieredPayloads.OpenScreenPayload(
                    (int) this.minecraft.mouseHandler.xpos(),
                    (int) this.minecraft.mouseHandler.ypos(),
                    false
            ));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    public static class ReforgeButton extends Button {
        private boolean disabled = true;

        public ReforgeButton(int x, int y, OnPress onPress) {
            super(x, y, 18, 18, Component.empty(), onPress, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            int u = 176;
            if (this.disabled) {
                u += this.width * 2;
            } else if (this.isHoveredOrFocused()) {
                u += this.width;
            }
            guiGraphics.blit(ReforgeScreen.TEXTURE, this.getX(), this.getY(), u, 0, this.width, this.height);
        }

        public void setDisabled(boolean disable) {
            this.disabled = disable;
        }
    }
}
