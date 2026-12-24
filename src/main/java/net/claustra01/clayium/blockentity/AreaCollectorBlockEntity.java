package net.claustra01.clayium.blockentity;

import java.util.List;
import net.claustra01.clayium.filter.ClayiumFilterMatcher;
import net.claustra01.clayium.registry.ClayiumBlockEntities;
import net.claustra01.clayium.transfer.ClayiumTransfer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Area Collector (Tier 7): pulls matching dropped {@link ItemEntity} stacks inside its linked {@link net.minecraft.world.phys.AABB}.
 */
public class AreaCollectorBlockEntity extends AreaMinerBlockEntity {
    public AreaCollectorBlockEntity(BlockPos pos, BlockState blockState) {
        super(ClayiumBlockEntities.AREA_COLLECTOR.get(), pos, blockState);
        ensureTierInitialized();
    }

    @Override
    protected void initParamsByTier(int tier) {
        super.initParamsByTier(tier);
        // AreaMiner field initializers run after the virtual initParams() call.
        this.energyPerTick = 100L;
        this.progressPerJob = 10L;
        this.state = initState();
    }

    @Override
    protected int initState() {
        return STATE_REPEAT_START;
    }

    @Override
    protected void doWork() {
        if (this.level == null || this.axisAlignedBB == null) {
            return;
        }
        List<ItemEntity> entities = this.level.getEntitiesOfClass(
                ItemEntity.class,
                this.axisAlignedBB,
                e -> e.isAlive() && !e.getItem().isEmpty()
        );
        ItemStack filter = getStack(FILTER_HARVEST_SLOT);
        for (ItemEntity entity : entities) {
            ItemStack entityStack = entity.getItem();
            if (ClayiumFilterMatcher.isFilter(filter) && !ClayiumFilterMatcher.match(filter, entityStack)) {
                continue;
            }
            int moved = collect(entityStack);
            if (moved == entityStack.getCount()) {
                entity.discard();
            } else if (moved > 0) {
                // Keep the old tracked stack untouched so the client sees the new count.
                entity.setItem(entityStack.copyWithCount(entityStack.getCount() - moved));
            }
            if (!isDoingWork() || this.progress < this.progressPerJob) {
                break;
            }
        }
        this.progress = 0L;
    }

    int collect(ItemStack stack) {
        int requested = (int) Math.min(stack.getCount(), this.progress / this.progressPerJob);
        if (requested <= 0 || !isDoingWork()) {
            return 0;
        }
        if (this.state == STATE_ONCE_RUNNING) {
            requested = 1;
        }
        ItemStack remainder = ClayiumTransfer.produceItemStack(
                stack.copyWithCount(requested), this.items, 0, this.slotNum, getInventoryStackLimit(0));
        int moved = requested - remainder.getCount();
        if (moved > 0) {
            this.progress -= moved * this.progressPerJob;
            if (this.state == STATE_ONCE_RUNNING) {
                this.progress = 0L;
                setState(STATE_STOPPED);
            }
            markForSync();
        }
        return moved;
    }
}
