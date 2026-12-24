package net.claustra01.clayium.blockentity;

import javax.annotation.Nullable;
import net.claustra01.clayium.laser.ClayLaser;
import net.claustra01.clayium.laser.IClayLaserMachine;
import net.claustra01.clayium.registry.ClayiumBlockEntities;
import net.claustra01.clayium.registry.ClayiumDataComponents;
import net.claustra01.clayium.registry.ClayiumItems;
import net.claustra01.clayium.util.ClayDirection.RelativeSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Clay Laser Interface (T7..T13): synchronizes with a core {@link IClayLaserMachine} (e.g. {@link ReactorBlockEntity})
 * and forwards irradiated Clay Lasers to the core.
 */
public class LaserInterfaceBlockEntity extends TieredClayContainerBlockEntity
        implements ISynchronizedInterface, IClayLaserMachine {
    protected int coreOffsetX = 0;
    protected int coreOffsetY = 0;
    protected int coreOffsetZ = 0;
    protected boolean synced = false;
    public boolean acceptCoordChanger = false;
    @Nullable
    protected ResourceKey<Level> coreDimension = null;

    public LaserInterfaceBlockEntity(BlockPos pos, BlockState state) {
        super(ClayiumBlockEntities.LASER_INTERFACE.get(), pos, state, 1);
        ensureTierInitialized();
    }

    @Override
    protected void initParams() {
        this.items = NonNullList.withSize(1, ItemStack.EMPTY);
        this.insertRoutes = new int[]{ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED};
        this.extractRoutes = new int[]{ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED};
        this.slotsDrop = new int[]{0};
        this.autoInsert = false;
        this.autoExtract = false;
    }

    @Override
    public boolean acceptEnergyClay() {
        return false;
    }

    @Override
    public boolean acceptInterfaceSync() {
        return false;
    }

    @Override
    public boolean setCoreBlockOffset(int dx, int dy, int dz) {
        markForSync();
        this.coreOffsetX = dx;
        this.coreOffsetY = dy;
        this.coreOffsetZ = dz;
        return syncCoreBlock();
    }

    @Override
    public boolean setCoreBlockDimension(ResourceKey<Level> dimension) {
        if (this.level != null && this.level.dimension().equals(dimension)) {
            this.coreDimension = null;
            return true;
        }
        this.coreDimension = dimension;
        return getCoreLevel() != null;
    }

    @Override
    public BlockPos getCoreBlockOffset() {
        return new BlockPos(this.coreOffsetX, this.coreOffsetY, this.coreOffsetZ);
    }

    @Override
    public boolean isSynced() {
        return this.synced;
    }

    @Override
    public boolean acceptsCoordChanger() {
        return this.acceptCoordChanger;
    }

    @Override
    public int getItemUseMode(ItemStack stack, Player player) {
        if (!stack.isEmpty()) {
            if (stack.is(ClayiumItems.byPath("synchronizer").get())) {
                return 90;
            }
            if (stack.is(ClayiumItems.byPath("synchronous_parts").get())) {
                return 91;
            }
        }
        return -1;
    }

    @Override
    public boolean isUsableTool(ItemStack stack, Player player, Direction hitFace) {
        int mode = getItemUseMode(stack, player);
        return mode == 90 || mode == 91;
    }

    @Override
    protected void useItemFromSide(ItemStack stack, Player player, RelativeSide relSide, int mode, Direction hitFace) {
        if (mode == 91 && !this.acceptCoordChanger) {
            this.acceptCoordChanger = true;
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.sendSystemMessage(Component.literal("Interface coordinate linking unlocked"));
            return;
        }
        if (mode == 90 && this.acceptCoordChanger) {
            GlobalPos gp = stack.get(ClayiumDataComponents.SYNCHRONIZER_TARGET.get());
            if (gp != null) {
                BlockPos target = gp.pos();
                if (setCoreBlockDimension(gp.dimension())
                        && setCoreBlockOffset(
                                target.getX() - this.worldPosition.getX(),
                                target.getY() - this.worldPosition.getY(),
                                target.getZ() - this.worldPosition.getZ())) {
                    player.sendSystemMessage(Component.literal(
                            "Set Core block Coord (" + target.getX() + "," + target.getY() + "," + target.getZ()
                                    + ") in dim " + gp.dimension().location()
                    ));
                }
            }
        }
    }

    @Nullable
    protected Level getCoreLevel() {
        if (this.level == null) {
            return null;
        }
        if (this.coreDimension == null || this.level.dimension().equals(this.coreDimension)) {
            return this.level;
        }
        if (this.level.getServer() != null) {
            return this.level.getServer().getLevel(this.coreDimension);
        }
        return null;
    }

    @Nullable
    public IClayLaserMachine getCoreLaserMachine() {
        Level coreLevel = getCoreLevel();
        if (coreLevel == null
                || (this.coreOffsetX == 0 && this.coreOffsetY == 0 && this.coreOffsetZ == 0 && this.coreDimension == null)) {
            return null;
        }
        BlockPos corePos = this.worldPosition.offset(this.coreOffsetX, this.coreOffsetY, this.coreOffsetZ);
        if (!coreLevel.hasChunkAt(corePos)) {
            return null;
        }
        BlockEntity be = coreLevel.getBlockEntity(corePos);
        return be instanceof IClayLaserMachine machine && be != this ? machine : null;
    }

    public boolean syncCoreBlock() {
        if (this.level == null || this.level.isClientSide) {
            return this.synced;
        }
        Level coreLevel = getCoreLevel();
        if (coreLevel == null
                || (this.coreOffsetX == 0 && this.coreOffsetY == 0 && this.coreOffsetZ == 0 && this.coreDimension == null)) {
            this.synced = false;
            return false;
        }
        BlockPos corePos = this.worldPosition.offset(this.coreOffsetX, this.coreOffsetY, this.coreOffsetZ);
        if (!coreLevel.hasChunkAt(corePos)) {
            this.synced = false;
            return false;
        }
        BlockEntity be = coreLevel.getBlockEntity(corePos);
        boolean valid = be instanceof IClayLaserMachine && be != this;
        this.synced = valid;
        return valid;
    }

    @Override
    public void serverTick() {
        syncCoreBlock();
        super.serverTick();
    }

    @Override
    public boolean irradiateClayLaser(ClayLaser laser, Direction incomingSide) {
        IClayLaserMachine core = getCoreLaserMachine();
        if (core != null) {
            return core.irradiateClayLaser(laser, incomingSide);
        }
        return false;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("CoreBlockX", this.coreOffsetX);
        tag.putInt("CoreBlockY", this.coreOffsetY);
        tag.putInt("CoreBlockZ", this.coreOffsetZ);
        tag.putBoolean("Synced", this.synced);
        tag.putBoolean("AcceptCoordChanger", this.acceptCoordChanger);
        tag.putBoolean("InterDimensional", this.coreDimension != null);
        if (this.coreDimension != null) {
            tag.putString("CoreBlockDimension", this.coreDimension.location().toString());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.coreOffsetX = tag.getInt("CoreBlockX");
        this.coreOffsetY = tag.getInt("CoreBlockY");
        this.coreOffsetZ = tag.getInt("CoreBlockZ");
        this.synced = tag.getBoolean("Synced");
        this.acceptCoordChanger = tag.getBoolean("AcceptCoordChanger");
        if (tag.contains("CoreBlockDimension")) {
            ResourceLocation dimId = ResourceLocation.tryParse(tag.getString("CoreBlockDimension"));
            if (dimId != null) {
                this.coreDimension = ResourceKey.create(Registries.DIMENSION, dimId);
            }
        } else {
            this.coreDimension = null;
        }
    }

    @Override
    @Nullable
    public ResourceKey<Level> getCoreDimension() {
        return this.coreDimension;
    }
}
