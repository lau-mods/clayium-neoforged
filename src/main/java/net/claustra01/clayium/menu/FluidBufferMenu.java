package net.claustra01.clayium.menu;

import javax.annotation.Nullable;
import net.claustra01.clayium.blockentity.FluidTranslatorBlockEntity;
import net.claustra01.clayium.registry.ClayiumMenus;
import net.claustra01.clayium.transfer.FluidContainerHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Menu for Tier 4..13 Fluid Buffers ({@link FluidTranslatorBlockEntity}):
 * displays container input/output slots and synced tank contents in mB.
 */
public class FluidBufferMenu extends ClayiumBaseMenu {
    @Nullable
    private final FluidTranslatorBlockEntity fluidBuffer;
    private final Container container;
    private final ContainerData data;
    // 0: fluid registry ID (-1 if empty), 1..2: fluid amount (high, low), 3..4: capacity (high, low)
    private final int[] synced = new int[5];

    public FluidBufferMenu(int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        this(containerId, playerInv, readTarget(buf), buf.readBlockPos());
    }

    public FluidBufferMenu(int containerId, Inventory playerInv, BlockEntity be, BlockPos interactionPos) {
        super(ClayiumMenus.FLUID_BUFFER.get(), containerId, playerInv, interactionPos, null, null);
        this.fluidBuffer = be instanceof FluidTranslatorBlockEntity ft ? ft : null;
        this.container = this.fluidBuffer != null && !this.level.isClientSide
                ? wrapContainer(this.fluidBuffer)
                : new SimpleContainer(2);
        initializeLayout();

        this.data = new ContainerData() {
            @Override
            public int get(int index) {
                if (fluidBuffer == null || level.isClientSide) {
                    return synced[index];
                }
                FluidStack fs = fluidBuffer.getFluid();
                int amount = fs.getAmount();
                int capacity = fluidBuffer.getTank().getCapacity();
                return switch (index) {
                    case 0 -> fs.isEmpty() ? -1 : BuiltInRegistries.FLUID.getId(fs.getFluid());
                    case 1 -> (amount >>> 16) & 0xFFFF;
                    case 2 -> amount & 0xFFFF;
                    case 3 -> (capacity >>> 16) & 0xFFFF;
                    case 4 -> capacity & 0xFFFF;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                synced[index] = value;
            }

            @Override
            public int getCount() {
                return 5;
            }
        };
        addDataSlots(this.data);
    }

    @Override
    protected void addMachineSlots() {
        addSlot(new ClaySlot(this.container, FluidTranslatorBlockEntity.SLOT_CONTAINER_IN, 44, 28, SlotTextureKind.SMALL) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return FluidContainerHelper.isFluidContainer(stack);
            }
        });
        addSlot(new ClayResultSlot(this.container, FluidTranslatorBlockEntity.SLOT_CONTAINER_OUT, 116, 28, SlotTextureKind.SMALL));
    }

    @Nullable
    public FluidTranslatorBlockEntity getFluidBuffer() {
        return this.fluidBuffer;
    }

    public FluidStack getTankFluid() {
        if (this.fluidBuffer != null && !this.level.isClientSide) {
            return this.fluidBuffer.getFluid();
        }
        int fluidId = this.data.get(0);
        int amount = ((this.data.get(1) & 0xFFFF) << 16) | (this.data.get(2) & 0xFFFF);
        if (fluidId < 0 || amount <= 0) {
            return FluidStack.EMPTY;
        }
        Fluid fluid = BuiltInRegistries.FLUID.byId(fluidId);
        return fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    public int getTankCapacity() {
        if (this.fluidBuffer != null && !this.level.isClientSide) {
            return this.fluidBuffer.getTank().getCapacity();
        }
        int cap = ((this.data.get(3) & 0xFFFF) << 16) | (this.data.get(4) & 0xFFFF);
        return Math.max(1000, cap);
    }

    @Override
    protected boolean transferStackToMachineInventory(ItemStack stack) {
        return moveItemStackTo(stack, 0, 1, false);
    }

    @Override
    protected boolean transferStackFromMachineInventory(ItemStack stack, int slotIndex) {
        return moveItemStackToPlayerInventory(stack, slotIndex >= 1);
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.fluidBuffer != null && this.fluidBuffer.isRemoved()) {
            return false;
        }
        return super.stillValid(player);
    }
}
