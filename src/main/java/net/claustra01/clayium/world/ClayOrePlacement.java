package net.claustra01.clayium.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.claustra01.clayium.ClayiumConfig;
import net.claustra01.clayium.registry.ClayiumFeatures;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Configurable equivalent of count, in_square and uniform height_range, in that order. */
public final class ClayOrePlacement extends PlacementModifier {
    public static final MapCodec<ClayOrePlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.fieldOf("large_dense").forGetter(p -> p.largeDense),
            Codec.intRange(0, 256).fieldOf("count").forGetter(p -> p.count),
            Codec.INT.fieldOf("min_y").forGetter(p -> p.minY),
            Codec.INT.fieldOf("max_y").forGetter(p -> p.maxY)
    ).apply(instance, ClayOrePlacement::new));

    private final boolean largeDense;
    private final int count;
    private final int minY;
    private final int maxY;

    private ClayOrePlacement(boolean largeDense, int count, int minY, int maxY) {
        this.largeDense = largeDense;
        this.count = count;
        this.minY = minY;
        this.maxY = maxY;
    }

    public static ClayOrePlacement defaults(boolean largeDense) {
        return new ClayOrePlacement(largeDense,
                (largeDense ? ClayiumConfig.LARGE_DENSE_CLAY_ORE_VEIN_NUMBER : ClayiumConfig.CLAY_ORE_VEIN_NUMBER).getDefault(),
                (largeDense ? ClayiumConfig.LARGE_DENSE_CLAY_ORE_VEIN_MIN_Y : ClayiumConfig.CLAY_ORE_VEIN_MIN_Y).getDefault(),
                (largeDense ? ClayiumConfig.LARGE_DENSE_CLAY_ORE_VEIN_MAX_Y : ClayiumConfig.CLAY_ORE_VEIN_MAX_Y).getDefault());
    }

    private static int configured(int jsonValue, IntValue option) {
        // Preserve explicit datapack overrides. Only generated defaults follow the common config.
        return jsonValue == option.getDefault() && ClayiumConfig.SPEC.isLoaded() ? option.getAsInt() : jsonValue;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos origin) {
        return positions(random, origin, context.getMinBuildHeight(), context.getLevel().getMaxBuildHeight());
    }

    Stream<BlockPos> positions(RandomSource random, BlockPos origin, int bottom, int topExclusive) {
        return positions(random, origin, bottom, topExclusive, true);
    }

    Stream<BlockPos> positions(RandomSource random, BlockPos origin, int bottom, int topExclusive, boolean useConfig) {
        int attempts = useConfig
                ? configured(count, largeDense ? ClayiumConfig.LARGE_DENSE_CLAY_ORE_VEIN_NUMBER : ClayiumConfig.CLAY_ORE_VEIN_NUMBER)
                : count;
        int lower = Math.max(bottom, useConfig
                ? configured(minY, largeDense ? ClayiumConfig.LARGE_DENSE_CLAY_ORE_VEIN_MIN_Y : ClayiumConfig.CLAY_ORE_VEIN_MIN_Y)
                : minY);
        int upper = Math.min(topExclusive - 1, useConfig
                ? configured(maxY, largeDense ? ClayiumConfig.LARGE_DENSE_CLAY_ORE_VEIN_MAX_Y : ClayiumConfig.CLAY_ORE_VEIN_MAX_Y)
                : maxY);
        if (lower > upper) {
            return Stream.empty();
        }
        return IntStream.range(0, attempts).mapToObj(i -> {
            int x = origin.getX() + random.nextInt(16);
            int z = origin.getZ() + random.nextInt(16);
            return new BlockPos(x, Mth.randomBetweenInclusive(random, lower, upper), z);
        });
    }

    @Override
    public PlacementModifierType<?> type() {
        return ClayiumFeatures.CLAY_ORE_PLACEMENT.get();
    }
}
