package net.claustra01.clayium.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ClayOrePlacementTest {
    @BeforeAll
    static void setup() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void defaultsPreserveVanillaCountSpreadAndHeightRandomSequence() {
        BlockPos origin = new BlockPos(-64, 0, 16);
        for (boolean large : new boolean[]{false, true}) {
            var actual = ClayOrePlacement.defaults(large).positions(RandomSource.create(42), origin, -64, 320, false).toList();
            assertEquals(large ? 4 : 12, actual.size());
            var random = RandomSource.create(42);
            for (BlockPos pos : actual) {
                assertEquals(origin.getX() + random.nextInt(16), pos.getX());
                assertEquals(origin.getZ() + random.nextInt(16), pos.getZ());
                assertEquals(Mth.randomBetweenInclusive(random, large ? -56 : -16, large ? -24 : 112), pos.getY());
            }
        }
    }

    @Test
    void customPlacementRespectsPackOverridesAndBuildLimits() {
        var json = PlacementModifier.CODEC.encodeStart(JsonOps.INSTANCE, ClayOrePlacement.defaults(false)).getOrThrow().getAsJsonObject();
        assertEquals("clayium_neoforged:clay_ore_veins", json.get("type").getAsString());
        json.addProperty("count", 3);
        json.addProperty("min_y", -5);
        json.addProperty("max_y", 0);
        var custom = (ClayOrePlacement) PlacementModifier.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        var points = custom.positions(RandomSource.create(9), BlockPos.ZERO, 0, 320).toList();
        assertEquals(3, points.size());
        assertTrue(points.stream().allMatch(pos -> pos.getY() == 0));
        assertEquals(0, custom.positions(RandomSource.create(9), BlockPos.ZERO, 1, 320).count());
        json.addProperty("count", 0);
        var disabled = (ClayOrePlacement) PlacementModifier.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(0, disabled.positions(RandomSource.create(9), BlockPos.ZERO, -64, 320).count());
    }
}
