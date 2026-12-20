package draylar.tiered;

import com.mojang.serialization.JsonOps;
import draylar.tiered.api.AttributeTemplate;
import draylar.tiered.api.PotentialAttribute;
import draylar.tiered.compat.lyra.LyraCompat;
import draylar.tiered.component.TierData;
import draylar.tiered.data.AttributeDataLoader;
import draylar.tiered.util.SortList;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TieredPortTest {

    @Test
    void testLegacy118JsonDeserialization() {
        String legacyJson = """
                {
                  "id": "tiered:legendary",
                  "weight": 5,
                  "verifiers": [
                    { "tag": "trinket" },
                    { "id": "minecraft:diamond_sword" }
                  ],
                  "style": {
                    "color": "gold",
                    "bold": true
                  },
                  "attributes": [
                    {
                      "type": "minecraft:generic.attack_damage",
                      "modifier": {
                        "name": "tiered:legendary",
                        "operation": "ADDITION",
                        "amount": 2.5
                      },
                      "optional_equipment_slots": ["MAINHAND"]
                    },
                    {
                      "type": "reach-entity-attributes:reach",
                      "modifier": {
                        "name": "tiered:legendary_reach",
                        "operation": "MULTIPLY_BASE",
                        "amount": 0.15
                      },
                      "required_equipment_slots": ["MAINHAND", "OFFHAND"]
                    }
                  ],
                  "nbtValues": {
                    "Unbreakable": true,
                    "customFlag": "heroic"
                  }
                }
                """;

        PotentialAttribute parsed = AttributeDataLoader.GSON.fromJson(legacyJson, PotentialAttribute.class);
        assertNotNull(parsed);
        assertEquals("tiered:legendary", parsed.getID());
        assertEquals(5, parsed.getWeight());
        assertTrue(parsed.getStyle().isBold());
        assertEquals(TextColor.fromRgb(0xFFAA00), parsed.getStyle().getColor());
        assertEquals(2, parsed.getAttributes().size());

        AttributeTemplate first = parsed.getAttributes().get(0);
        assertEquals(AttributeModifier.Operation.ADD_VALUE, first.getEntityAttributeModifier().operation());
        assertEquals(2.5, first.getEntityAttributeModifier().amount(), 1e-6);
        assertArrayEquals(new EquipmentSlot[]{EquipmentSlot.MAINHAND}, first.getOptionalEquipmentSlots());

        AttributeTemplate second = parsed.getAttributes().get(1);
        assertEquals(AttributeModifier.Operation.ADD_MULTIPLIED_BASE, second.getEntityAttributeModifier().operation());
        assertEquals(
                ResourceLocation.withDefaultNamespace("player.block_interaction_range"),
                AttributeTemplate.resolveAttributeId(second.getAttributeTypeID())
        );

        // Round-trip serialization (used for server -> client network sync)
        String serialized = AttributeDataLoader.GSON.toJson(parsed);
        PotentialAttribute roundTripped = AttributeDataLoader.GSON.fromJson(serialized, PotentialAttribute.class);
        assertNotNull(roundTripped);
        assertEquals(parsed.getID(), roundTripped.getID());
        assertEquals(parsed.getStyle().isBold(), roundTripped.getStyle().isBold());
        assertEquals(parsed.getAttributes().size(), roundTripped.getAttributes().size());
        assertEquals(
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                roundTripped.getAttributes().get(1).getEntityAttributeModifier().operation()
        );
    }

    @Test
    void testModern1211JsonAndHexStyle() {
        String modernJson = """
                {
                  "id": "tiered:uncommon",
                  "weight": 15,
                  "verifiers": [
                    { "tag": "curio" }
                  ],
                  "style": {
                    "color": "#3FC43A"
                  },
                  "attributes": [
                    {
                      "type": "minecraft:generic.max_health",
                      "modifier": {
                        "id": "tiered:uncommon_hp",
                        "operation": "ADD_MULTIPLIED_TOTAL",
                        "amount": 0.1
                      }
                    }
                  ]
                }
                """;

        PotentialAttribute parsed = AttributeDataLoader.GSON.fromJson(modernJson, PotentialAttribute.class);
        assertNotNull(parsed);
        assertEquals(TextColor.fromRgb(0x3FC43A), parsed.getStyle().getColor());
        assertEquals(
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,
                parsed.getAttributes().get(0).getEntityAttributeModifier().operation()
        );
    }

    @Test
    void testTierDataCodecRoundTrip() {
        TierData original = new TierData(ResourceLocation.fromNamespaceAndPath("tiered", "legendary"), 123456, 250);
        var encoded = TierData.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        TierData decoded = TierData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(original, decoded);
    }

    @Test
    void testReachAttributeRemapping() {
        assertEquals(
                ResourceLocation.withDefaultNamespace("player.block_interaction_range"),
                AttributeTemplate.resolveAttributeId("reach-entity-attributes:reach")
        );
        assertEquals(
                ResourceLocation.withDefaultNamespace("player.entity_interaction_range"),
                AttributeTemplate.resolveAttributeId("reach-entity-attributes:attack_range")
        );
        assertEquals(
                ResourceLocation.fromNamespaceAndPath("tiered", "generic.crit_chance"),
                AttributeTemplate.resolveAttributeId("tiered:generic.crit_chance")
        );
    }

    @Test
    void testConcurrentSort() {
        List<Integer> weights = new ArrayList<>(Arrays.asList(30, 10, 20));
        List<String> names = new ArrayList<>(Arrays.asList("common", "legendary", "rare"));
        SortList.concurrentSort(weights, weights, names);
        assertEquals(List.of(10, 20, 30), weights);
        assertEquals(List.of("legendary", "rare", "common"), names);
    }

    @Test
    void testLyraPerMinionAttributeDetectionAndSlotMatching() {
        assertTrue(LyraCompat.isPerMinionSummonAttribute(LyraCompat.SUMMON_DAMAGE_ID));
        assertTrue(LyraCompat.isPerMinionSummonAttribute(LyraCompat.SUMMON_KNOCKBACK_ID));
        assertTrue(LyraCompat.isPerMinionSummonAttribute(LyraCompat.SUMMON_ARMOR_PIERCE_ID));
        assertFalse(LyraCompat.isPerMinionSummonAttribute(ResourceLocation.fromNamespaceAndPath("lyra", "minion_max_count")));
        assertFalse(LyraCompat.isPerMinionSummonAttribute(ResourceLocation.fromNamespaceAndPath("lyra", "summon_search_range")));
        assertFalse(LyraCompat.isPerMinionSummonAttribute(ResourceLocation.withDefaultNamespace("generic.attack_damage")));

        AttributeModifier dummy = new AttributeModifier(ResourceLocation.fromNamespaceAndPath("tiered", "test"), 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        assertTrue(LyraCompat.matchesSummonerWeaponSlot(new AttributeTemplate("lyra:summon_damage", dummy, (String[]) null, (String[]) null)));
        assertTrue(LyraCompat.matchesSummonerWeaponSlot(new AttributeTemplate("lyra:summon_damage", dummy, new String[]{"summon"}, null)));
        assertTrue(LyraCompat.matchesSummonerWeaponSlot(new AttributeTemplate("lyra:summon_damage", dummy, null, new EquipmentSlot[]{EquipmentSlot.MAINHAND})));
        assertTrue(LyraCompat.matchesSummonerWeaponSlot(new AttributeTemplate("lyra:summon_damage", dummy, new EquipmentSlot[]{EquipmentSlot.OFFHAND}, null)));
        assertFalse(LyraCompat.matchesSummonerWeaponSlot(new AttributeTemplate("lyra:summon_damage", dummy, new EquipmentSlot[]{EquipmentSlot.HEAD}, null)));
    }

    @Test
    void testLyraSummonAttributeMath() {
        List<AttributeModifier> addVal = List.of(
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath("tiered", "a"), 0.3, AttributeModifier.Operation.ADD_VALUE)
        );
        assertEquals(13.0f, LyraCompat.computeScaledMultiplier(10.0f, addVal), 1e-4f);

        List<AttributeModifier> mixed = List.of(
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath("tiered", "a"), 0.1, AttributeModifier.Operation.ADD_VALUE),
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath("tiered", "b"), 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
        );
        assertEquals(13.2f, LyraCompat.computeScaledMultiplier(10.0f, mixed), 1e-4f);

        List<AttributeModifier> negativeClamped = List.of(
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath("tiered", "neg"), -2.0, AttributeModifier.Operation.ADD_VALUE)
        );
        assertEquals(0.0f, LyraCompat.computeScaledMultiplier(10.0f, negativeClamped), 1e-4f);

        List<AttributeModifier> pierceMods = List.of(
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath("tiered", "p1"), 2.5, AttributeModifier.Operation.ADD_VALUE),
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath("tiered", "p2"), 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
        );
        assertEquals(12.0f, LyraCompat.computeFlatValue(7.5f, pierceMods), 1e-4f);
        assertEquals(3.0f, LyraCompat.computeFlatValue(0.0f, pierceMods), 1e-4f);
    }

    @Test
    void testSummonSlotJsonDeserializationAndRoundTrip() {
        String summonJson = """
                {
                  "id": "tiered:commanding",
                  "weight": 10,
                  "verifiers": [
                    { "tag": "summoner:minion_weapon" }
                  ],
                  "style": {
                    "color": "aqua"
                  },
                  "attributes": [
                    {
                      "type": "lyra:summon_damage",
                      "modifier": {
                        "name": "tiered:commanding_dmg",
                        "operation": "ADD_MULTIPLIED_BASE",
                        "amount": 0.25
                      },
                      "optional_equipment_slots": ["SUMMON"]
                    },
                    {
                      "type": "lyra:summon_armor_pierce",
                      "modifier": {
                        "name": "tiered:commanding_ap",
                        "operation": "ADD_VALUE",
                        "amount": 2.0
                      },
                      "required_equipment_slots": ["mainhand", "summon"]
                    }
                  ]
                }
                """;

        PotentialAttribute parsed = AttributeDataLoader.GSON.fromJson(summonJson, PotentialAttribute.class);
        assertNotNull(parsed);
        assertEquals(2, parsed.getAttributes().size());

        AttributeTemplate first = parsed.getAttributes().get(0);
        assertTrue(first.hasSummonSlot());
        assertEquals(0, first.getOptionalEquipmentSlots().length);
        assertTrue(LyraCompat.matchesSummonerWeaponSlot(first));

        AttributeTemplate second = parsed.getAttributes().get(1);
        assertTrue(second.hasSummonSlot());
        assertArrayEquals(new EquipmentSlot[]{EquipmentSlot.MAINHAND}, second.getRequiredEquipmentSlots());
        assertTrue(LyraCompat.matchesSummonerWeaponSlot(second));

        // Round-trip preserves "summon" slot name for network sync
        String serialized = AttributeDataLoader.GSON.toJson(parsed);
        PotentialAttribute roundTripped = AttributeDataLoader.GSON.fromJson(serialized, PotentialAttribute.class);
        assertNotNull(roundTripped);
        assertTrue(roundTripped.getAttributes().get(0).hasSummonSlot());
        assertTrue(roundTripped.getAttributes().get(1).hasSummonSlot());
        assertArrayEquals(new EquipmentSlot[]{EquipmentSlot.MAINHAND}, roundTripped.getAttributes().get(1).getRequiredEquipmentSlots());
    }
}
