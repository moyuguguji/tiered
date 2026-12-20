package draylar.tiered.api;

import draylar.tiered.Tiered;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class TieredItemTags {
    public static final TagKey<Item> REFORGE_ADDITION = register("reforge_addition");
    public static final TagKey<Item> REFORGE_BASE_ITEM = register("reforge_base_item");
    public static final TagKey<Item> REFORGE_TRINKET_ITEM = register("reforge_trinket_item");
    public static final TagKey<Item> REFORGE_CURIO_ITEM = register("reforge_curio_item");

    private TieredItemTags() {
    }

    private static TagKey<Item> register(String id) {
        return TagKey.create(Registries.ITEM, Tiered.id(id));
    }

    public static ItemStack[] convertTagToItemStacks(TagKey<Item> tagKey) {
        return BuiltInRegistries.ITEM.getTag(tagKey)
                .map(tag -> tag.stream().map(holder -> new ItemStack(holder.value(), 1)).toArray(ItemStack[]::new))
                .orElse(new ItemStack[0]);
    }
}
