package draylar.tiered.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class TieredConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue LOOT_CONTAINER_MODIFIER;
    public static final ModConfigSpec.DoubleValue REFORGE_MODIFIER;
    public static final ModConfigSpec.IntValue X_ICON_POSITION;
    public static final ModConfigSpec.IntValue Y_ICON_POSITION;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        LOOT_CONTAINER_MODIFIER = builder
                .comment("Items in loot containers (for example mineshaft chests) get modifiers")
                .define("lootContainerModifier", true);

        REFORGE_MODIFIER = builder
                .comment("Decreases the biggest weights when reforging")
                .defineInRange("reforgeModifier", 0.9, 0.0, 1.0);

        X_ICON_POSITION = builder
                .comment("Horizontal offset for the Anvil/Reforge tab icon")
                .defineInRange("xIconPosition", 0, -1000, 1000);

        Y_ICON_POSITION = builder
                .comment("Vertical offset for the Anvil/Reforge tab icon")
                .defineInRange("yIconPosition", 0, -1000, 1000);

        SPEC = builder.build();
    }

    private TieredConfig() {
    }
}
