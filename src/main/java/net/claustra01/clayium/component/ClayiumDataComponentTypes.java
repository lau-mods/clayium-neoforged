package net.claustra01.clayium.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Serializable DataComponent payload records used across Clayium items and blocks.
 */
public final class ClayiumDataComponentTypes {
    private ClayiumDataComponentTypes() {}

    public record DirectionMemoryData(
            double startX,
            double startY,
            double startZ,
            double hitX,
            double hitY,
            double hitZ,
            Direction side) {

        public static final Codec<DirectionMemoryData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("start_x").forGetter(DirectionMemoryData::startX),
                Codec.DOUBLE.fieldOf("start_y").forGetter(DirectionMemoryData::startY),
                Codec.DOUBLE.fieldOf("start_z").forGetter(DirectionMemoryData::startZ),
                Codec.DOUBLE.fieldOf("hit_x").forGetter(DirectionMemoryData::hitX),
                Codec.DOUBLE.fieldOf("hit_y").forGetter(DirectionMemoryData::hitY),
                Codec.DOUBLE.fieldOf("hit_z").forGetter(DirectionMemoryData::hitZ),
                Direction.CODEC.fieldOf("side").forGetter(DirectionMemoryData::side)
        ).apply(instance, DirectionMemoryData::new));

        public static final StreamCodec<ByteBuf, DirectionMemoryData> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public DirectionMemoryData decode(ByteBuf buf) {
                return new DirectionMemoryData(
                        ByteBufCodecs.DOUBLE.decode(buf),
                        ByteBufCodecs.DOUBLE.decode(buf),
                        ByteBufCodecs.DOUBLE.decode(buf),
                        ByteBufCodecs.DOUBLE.decode(buf),
                        ByteBufCodecs.DOUBLE.decode(buf),
                        ByteBufCodecs.DOUBLE.decode(buf),
                        Direction.STREAM_CODEC.decode(buf)
                );
            }

            @Override
            public void encode(ByteBuf buf, DirectionMemoryData value) {
                ByteBufCodecs.DOUBLE.encode(buf, value.startX());
                ByteBufCodecs.DOUBLE.encode(buf, value.startY());
                ByteBufCodecs.DOUBLE.encode(buf, value.startZ());
                ByteBufCodecs.DOUBLE.encode(buf, value.hitX());
                ByteBufCodecs.DOUBLE.encode(buf, value.hitY());
                ByteBufCodecs.DOUBLE.encode(buf, value.hitZ());
                Direction.STREAM_CODEC.encode(buf, value.side());
            }
        };
    }

    public record FilterConfigData(
            String pattern,
            boolean regex,
            ItemContainerContents slots,
            boolean copy) {

        public FilterConfigData(String pattern, boolean regex, ItemContainerContents slots) {
            this(pattern, regex, slots, false);
        }

        public static final Codec<FilterConfigData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.optionalFieldOf("pattern", "").forGetter(FilterConfigData::pattern),
                Codec.BOOL.optionalFieldOf("regex", false).forGetter(FilterConfigData::regex),
                ItemContainerContents.CODEC.optionalFieldOf("slots", ItemContainerContents.EMPTY).forGetter(FilterConfigData::slots),
                Codec.BOOL.optionalFieldOf("copy", false).forGetter(FilterConfigData::copy)
        ).apply(instance, FilterConfigData::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, FilterConfigData> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, FilterConfigData::pattern,
                ByteBufCodecs.BOOL, FilterConfigData::regex,
                ItemContainerContents.STREAM_CODEC, FilterConfigData::slots,
                ByteBufCodecs.BOOL, FilterConfigData::copy,
                FilterConfigData::new
        );
    }

    public record ContainerIoMemoryData(
            String facingMode,
            Direction facing,
            boolean pipeMode,
            List<Integer> insertRoutes,
            List<Integer> extractRoutes) {

        public static final Codec<ContainerIoMemoryData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("facing_mode").forGetter(ContainerIoMemoryData::facingMode),
                Direction.CODEC.fieldOf("facing").forGetter(ContainerIoMemoryData::facing),
                Codec.BOOL.optionalFieldOf("pipe_mode", false).forGetter(ContainerIoMemoryData::pipeMode),
                Codec.INT.listOf().fieldOf("insert_routes").forGetter(ContainerIoMemoryData::insertRoutes),
                Codec.INT.listOf().fieldOf("extract_routes").forGetter(ContainerIoMemoryData::extractRoutes)
        ).apply(instance, ContainerIoMemoryData::new));

        public static final StreamCodec<ByteBuf, ContainerIoMemoryData> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, ContainerIoMemoryData::facingMode,
                Direction.STREAM_CODEC, ContainerIoMemoryData::facing,
                ByteBufCodecs.BOOL, ContainerIoMemoryData::pipeMode,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), ContainerIoMemoryData::insertRoutes,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), ContainerIoMemoryData::extractRoutes,
                ContainerIoMemoryData::new
        );
    }

    public record MarkerPosData(
            Optional<BlockPos> first,
            Optional<BlockPos> second) {

        public static final Codec<MarkerPosData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.optionalFieldOf("first").forGetter(MarkerPosData::first),
                BlockPos.CODEC.optionalFieldOf("second").forGetter(MarkerPosData::second)
        ).apply(instance, MarkerPosData::new));

        public static final StreamCodec<ByteBuf, MarkerPosData> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), MarkerPosData::first,
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), MarkerPosData::second,
                MarkerPosData::new
        );
    }

    public record StorageContentData(
            Item item,
            long count,
            int maxStorage,
            DataComponentPatch components,
            ItemContainerContents filter) {

        public StorageContentData(Item item, long count, int maxStorage) {
            this(item, count, maxStorage, DataComponentPatch.EMPTY, ItemContainerContents.EMPTY);
        }

        public ItemStack template() {
            if (this.count <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = new ItemStack(this.item);
            stack.applyComponents(this.components);
            return stack;
        }

        public static final int DEFAULT_MAX_STORAGE = 65536;

        public StorageContentData(Item item, long count) {
            this(item, count, DEFAULT_MAX_STORAGE);
        }

        public static final Codec<StorageContentData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(StorageContentData::item),
                Codec.LONG.fieldOf("count").forGetter(StorageContentData::count),
                Codec.INT.optionalFieldOf("max_storage", DEFAULT_MAX_STORAGE).forGetter(StorageContentData::maxStorage),
                DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY).forGetter(StorageContentData::components),
                ItemContainerContents.CODEC.optionalFieldOf("filter", ItemContainerContents.EMPTY).forGetter(StorageContentData::filter)
        ).apply(instance, StorageContentData::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, StorageContentData> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.registry(net.minecraft.core.registries.Registries.ITEM), StorageContentData::item,
                ByteBufCodecs.VAR_LONG, StorageContentData::count,
                ByteBufCodecs.VAR_INT, StorageContentData::maxStorage,
                DataComponentPatch.STREAM_CODEC, StorageContentData::components,
                ItemContainerContents.STREAM_CODEC, StorageContentData::filter,
                StorageContentData::new
        );
    }

    public record ClaySteelToolConfigData(
            int mode,
            List<BlockPos> customOffsets) {

        public ClaySteelToolConfigData {
            customOffsets = List.copyOf(customOffsets);
        }

        public static final Codec<ClaySteelToolConfigData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("mode", 0).forGetter(ClaySteelToolConfigData::mode),
                BlockPos.CODEC.listOf().optionalFieldOf("custom_offsets", List.of()).forGetter(ClaySteelToolConfigData::customOffsets)
        ).apply(instance, ClaySteelToolConfigData::new));

        public static final StreamCodec<ByteBuf, ClaySteelToolConfigData> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ClaySteelToolConfigData::mode,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), ClaySteelToolConfigData::customOffsets,
                ClaySteelToolConfigData::new
        );
    }
}
