package draylar.tiered.reforge;

import draylar.tiered.Tiered;
import draylar.tiered.api.ModifierUtils;
import draylar.tiered.api.TieredItemTags;
import draylar.tiered.compat.CuriosCompat;
import draylar.tiered.network.TieredPayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.state.BlockState;

public class ReforgeMenu extends AbstractContainerMenu {
    private final Container inventory = new SimpleContainer(3) {
        @Override
        public void setChanged() {
            super.setChanged();
            ReforgeMenu.this.slotsChanged(this);
        }
    };

    private final ContainerLevelAccess access;
    private final Player player;
    private BlockPos pos;

    public ReforgeMenu(int syncId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(syncId, playerInventory, ContainerLevelAccess.NULL);
        if (extraData != null && extraData.readableBytes() > 0) {
            this.pos = extraData.readBlockPos();
        }
    }

    public ReforgeMenu(int syncId, Inventory playerInventory, ContainerLevelAccess access) {
        super(Tiered.REFORGE_MENU.get(), syncId);
        this.access = access;
        this.player = playerInventory.player;

        this.addSlot(new Slot(this.inventory, 0, 61, 49));
        this.addSlot(new Slot(this.inventory, 1, 96, 36));
        this.addSlot(new Slot(this.inventory, 2, 131, 49) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(TieredItemTags.REFORGE_ADDITION);
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }

        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        this.access.execute((level, blockPos) -> this.pos = blockPos);
    }

    public BlockPos getPos() {
        return this.pos;
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (!this.player.level().isClientSide() && container == this.inventory) {
            this.updateResult();
        }
    }

    private void updateResult() {
        boolean reforgeReady = false;
        if (this.getSlot(0).hasItem() && this.getSlot(1).hasItem() && this.getSlot(2).hasItem()) {
            ItemStack materialStack = this.getSlot(0).getItem();
            ItemStack gearStack = this.getSlot(1).getItem();
            ItemStack additionStack = this.getSlot(2).getItem();

            if (additionStack.is(TieredItemTags.REFORGE_ADDITION)
                    && ModifierUtils.getRandomAttributeIDFor(gearStack.getItem(), false) != null
                    && !gearStack.isDamaged()) {
                reforgeReady = isValidReforgeMaterial(gearStack, materialStack);
            }
        }

        if (this.player instanceof ServerPlayer serverPlayer) {
            TieredPayloads.sendReforgeReady(serverPlayer, !reforgeReady);
        }
    }

    public static boolean isValidReforgeMaterial(ItemStack gearStack, ItemStack materialStack) {
        if (gearStack.isEmpty() || materialStack.isEmpty()) {
            return false;
        }
        if (CuriosCompat.isCurio(gearStack)) {
            return materialStack.is(TieredItemTags.REFORGE_CURIO_ITEM)
                    || materialStack.is(TieredItemTags.REFORGE_TRINKET_ITEM);
        }

        Item gearItem = gearStack.getItem();
        if (gearItem instanceof TieredItem tieredItem) {
            Ingredient repairIngredient = tieredItem.getTier().getRepairIngredient();
            if (repairIngredient != null && !repairIngredient.isEmpty()) {
                return repairIngredient.test(materialStack);
            }
        } else if (gearItem instanceof ArmorItem armorItem) {
            Ingredient repairIngredient = armorItem.getMaterial().value().repairIngredient().get();
            if (repairIngredient != null && !repairIngredient.isEmpty()) {
                return repairIngredient.test(materialStack);
            }
        }

        if (gearItem.isValidRepairItem(gearStack, materialStack)) {
            return true;
        }

        return materialStack.is(TieredItemTags.REFORGE_BASE_ITEM);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.access.execute((level, blockPos) -> this.clearContainer(player, this.inventory));
    }

    @Override
    public boolean stillValid(Player player) {
        return this.access.evaluate((level, blockPos) ->
                        canUse(level.getBlockState(blockPos))
                                && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0,
                true
        );
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack slotStack = slot.getItem();
            result = slotStack.copy();
            if (index == 1) {
                if (!this.moveItemStackTo(slotStack, 3, 39, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(slotStack, result);
            } else if (index != 0 && index != 2) {
                if (index >= 3 && index < 39) {
                    if (result.is(TieredItemTags.REFORGE_ADDITION) && !this.moveItemStackTo(slotStack, 2, 3, false)) {
                        return ItemStack.EMPTY;
                    }

                    if (this.getSlot(1).hasItem()) {
                        ItemStack gearStack = this.getSlot(1).getItem();
                        if (isValidReforgeMaterial(gearStack, result) && !this.moveItemStackTo(slotStack, 0, 1, false)) {
                            return ItemStack.EMPTY;
                        }
                    }

                    if (ModifierUtils.getRandomAttributeIDFor(result.getItem(), false) != null
                            && !this.moveItemStackTo(slotStack, 1, 2, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            } else if (!this.moveItemStackTo(slotStack, 3, 39, false)) {
                return ItemStack.EMPTY;
            }

            if (slotStack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (slotStack.getCount() == result.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, slotStack);
        }

        return result;
    }

    private static boolean canUse(BlockState state) {
        return state.is(BlockTags.ANVIL);
    }

    public void reforge() {
        if (!this.getSlot(0).hasItem() || !this.getSlot(1).hasItem() || !this.getSlot(2).hasItem()) {
            return;
        }
        ItemStack materialStack = this.getSlot(0).getItem();
        ItemStack gearStack = this.getSlot(1).getItem();
        ItemStack additionStack = this.getSlot(2).getItem();

        if (!additionStack.is(TieredItemTags.REFORGE_ADDITION)
                || gearStack.isDamaged()
                || ModifierUtils.getRandomAttributeIDFor(gearStack.getItem(), false) == null
                || !isValidReforgeMaterial(gearStack, materialStack)) {
            return;
        }

        ModifierUtils.removeItemStackAttribute(gearStack);
        ModifierUtils.setItemStackAttribute(gearStack, true);
        this.decrementStack(0);
        this.decrementStack(2);
        this.access.execute((level, blockPos) -> level.levelEvent(1030, blockPos, 0));
    }

    private void decrementStack(int slotIndex) {
        ItemStack stack = this.inventory.getItem(slotIndex);
        stack.shrink(1);
        this.inventory.setItem(slotIndex, stack);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != this.inventory && super.canTakeItemForPickAll(stack, slot);
    }
}
