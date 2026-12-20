package draylar.tiered;

import draylar.tiered.api.CustomEntityAttributes;
import draylar.tiered.api.ModifierUtils;
import draylar.tiered.compat.CuriosCompat;
import draylar.tiered.component.TierData;
import draylar.tiered.component.TieredDataComponents;
import draylar.tiered.config.TieredConfig;
import draylar.tiered.data.AttributeDataLoader;
import draylar.tiered.event.TieredEvents;
import draylar.tiered.loot.TieredLootModifier;
import draylar.tiered.network.TieredPayloads;
import draylar.tiered.reforge.ReforgeMenu;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;

@Mod(Tiered.MOD_ID)
public class Tiered {
    public static final String MOD_ID = "tiered";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public static final AttributeDataLoader ATTRIBUTE_DATA_LOADER = new AttributeDataLoader();

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<ReforgeMenu>> REFORGE_MENU =
            MENUS.register("reforge", () -> IMenuTypeExtension.create(ReforgeMenu::new));

    public Tiered(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, TieredConfig.SPEC);

        CustomEntityAttributes.ATTRIBUTES.register(modEventBus);
        TieredDataComponents.DATA_COMPONENTS.register(modEventBus);
        MENUS.register(modEventBus);
        TieredLootModifier.LOOT_MODIFIER_SERIALIZERS.register(modEventBus);

        modEventBus.addListener(this::onEntityAttributeModification);
        modEventBus.addListener(TieredPayloads::register);

        NeoForge.EVENT_BUS.register(TieredEvents.class);
        NeoForge.EVENT_BUS.register(CuriosCompat.class);
    }

    private void onEntityAttributeModification(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, CustomEntityAttributes.CRIT_CHANCE);
        event.add(EntityType.PLAYER, CustomEntityAttributes.DIG_SPEED);
        event.add(EntityType.PLAYER, CustomEntityAttributes.DURABLE);
        event.add(EntityType.PLAYER, CustomEntityAttributes.RANGE_ATTACK_DAMAGE);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static boolean isPreferredEquipmentSlot(ItemStack stack, EquipmentSlot slot) {
        if (stack.getItem() instanceof ArmorItem armorItem) {
            return armorItem.getEquipmentSlot().equals(slot);
        }
        if (stack.getItem() instanceof ShieldItem) {
            return slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND;
        }
        return slot == EquipmentSlot.MAINHAND;
    }

    public static void updatePlayerItems(ServerPlayer player) {
        updateItemStackData(player.getInventory());
        CuriosCompat.updatePlayerCurios(player);
    }

    public static void updateItemStackData(Inventory playerInventory) {
        for (int slot = 0; slot < playerInventory.getContainerSize(); slot++) {
            ItemStack itemStack = playerInventory.getItem(slot);
            if (!itemStack.isEmpty() && itemStack.has(TieredDataComponents.TIER.get())) {
                updateSingleItemStack(itemStack);
                playerInventory.setItem(slot, itemStack);
            }
        }
    }

    public static void updateSingleItemStack(ItemStack itemStack) {
        TierData existing = itemStack.get(TieredDataComponents.TIER.get());
        if (existing == null) {
            return;
        }

        ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(itemStack.getItem());
        List<ResourceLocation> validAttributeIds = new ArrayList<>();
        ATTRIBUTE_DATA_LOADER.getItemAttributes().forEach((id, attribute) -> {
            if (attribute.isValid(itemKey)) {
                validAttributeIds.add(id);
            }
        });

        ResourceLocation targetId;
        int preservedHash = CuriosCompat.isCurio(itemStack) ? existing.hash() : 0;

        if (validAttributeIds.contains(existing.tier())) {
            targetId = existing.tier();
        } else if (!validAttributeIds.isEmpty()) {
            targetId = ModifierUtils.getRandomAttributeIDFor(itemStack.getItem(), false);
        } else {
            // No valid tiers exist for this item anymore
            ModifierUtils.removeItemStackAttribute(itemStack);
            return;
        }

        if (targetId != null) {
            ModifierUtils.removeItemStackAttribute(itemStack);
            ModifierUtils.applyAttributeToStack(itemStack, targetId, preservedHash);
        }
    }
}
