package draylar.tiered.api;

import draylar.tiered.Tiered;
import draylar.tiered.compat.CuriosCompat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class ItemVerifier {
    private final String id;
    private final String tag;

    public ItemVerifier(String id, String tag) {
        this.id = id;
        this.tag = tag;
    }

    public boolean isValid(ResourceLocation itemID) {
        return this.isValid(itemID.toString());
    }

    public boolean isValid(String itemID) {
        if (this.id != null) {
            return itemID.equals(this.id);
        }
        if (this.tag != null) {
            ResourceLocation itemLoc = ResourceLocation.tryParse(itemID);
            if (itemLoc == null) {
                return false;
            }
            Item item = BuiltInRegistries.ITEM.get(itemLoc);
            ItemStack itemStack = new ItemStack(item);

            String normalizedTag = this.tag.startsWith("#") ? this.tag.substring(1) : this.tag;
            if (normalizedTag.equals("trinket")
                    || normalizedTag.equals("trinkets")
                    || normalizedTag.equals("curio")
                    || normalizedTag.equals("curios")) {
                if (CuriosCompat.isCurio(itemStack)) {
                    return true;
                }
            }

            ResourceLocation tagLoc = ResourceLocation.tryParse(normalizedTag);
            if (tagLoc != null) {
                TagKey<Item> itemTag = TagKey.create(Registries.ITEM, tagLoc);
                return itemStack.is(itemTag);
            }

            Tiered.LOGGER.error("{} was specified as an item verifier tag, but it is not a valid ResourceLocation!", this.tag);
        }

        return false;
    }
}
