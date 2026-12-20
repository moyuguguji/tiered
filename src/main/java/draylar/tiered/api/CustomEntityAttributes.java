package draylar.tiered.api;

import draylar.tiered.Tiered;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CustomEntityAttributes {
    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, Tiered.MOD_ID);

    public static final DeferredHolder<Attribute, Attribute> DIG_SPEED = ATTRIBUTES.register(
            "generic.dig_speed",
            () -> new RangedAttribute("generic.dig_speed", 0.0, 0.0, 2048.0).setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> CRIT_CHANCE = ATTRIBUTES.register(
            "generic.crit_chance",
            () -> new RangedAttribute("generic.crit_chance", 0.0, 0.0, 1.0).setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> DURABLE = ATTRIBUTES.register(
            "generic.durable",
            () -> new RangedAttribute("generic.durable", 0.0, 0.0, 1.0).setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> RANGE_ATTACK_DAMAGE = ATTRIBUTES.register(
            "generic.range_attack_damage",
            () -> new RangedAttribute("generic.range_attack_damage", 0.0, 0.0, 2048.0).setSyncable(true)
    );

    private CustomEntityAttributes() {
    }
}
