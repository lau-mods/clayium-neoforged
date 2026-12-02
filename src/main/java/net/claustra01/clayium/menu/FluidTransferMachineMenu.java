package net.claustra01.clayium.menu;

import javax.annotation.Nullable;
import net.claustra01.clayium.blockentity.FluidTransferMachineBlockEntity;
import net.claustra01.clayium.recipe.FluidTransferMachineRecipes;
import net.claustra01.clayium.registry.ClayiumMenus;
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
 * Menu for Advanced Fluid Transfer Machine (Tier 5): displays 2 input container slots,
 * internal 16,000 mB fluid tank, 2 output container slots, progress bar, and CE readout.
 */
public class FluidTransferMachineMenu extends ClayiumBaseMenu {
    @Nullable
    private final FluidTransferMachineBlockEntity machine;
    private final Container container;
    private final ContainerData data;
    // 0..3 CE, 4..5 craftTime, 6..7 timeToCraft, 8 fluidId, 9..10 amount, 11..12 capacity
    private final int[] synced = new int[13];

    public FluidTransferMachineMenu(int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        this(containerId, playerInv, buf.readBlockPos(), buf.readBlockPos());
    }

    public FluidTransferMachineMenu(int containerId, Inventory playerInv, BlockPos targetPos, BlockPos interactionPos) {
        super(ClayiumMenus.FLUID_TRANSFER_MACHINE.get(), containerId, playerInv, interactionPos, null, null);
        BlockEntity be = playerInv.player.level().getBlockEntity(targetPos);
        this.machine = be instanceof FluidTransferMachineBlockEntity ftm ? ftm : null;
        this.container = this.machine != null ? wrapContainer(this.machine) : new SimpleContainer(5);
        initializeLayout();

        this.data = new ContainerData() {
            @Override
            public int get(int index) {
                if (machine == null || level.isClientSide) {
                    return synced[index];
                }
                int[] ceBuf = new int[4];
                if (index < 4) {
                    putLongIntoDataSlots(machine.getClayEnergy(), ceBuf);
                    return ceBuf[index];
                }
                FluidStack fs = machine.getTank().getFluid();
                int amount = fs.getAmount();
                int cap = machine.getTank().getCapacity();
                return switch (index) {
                    case 4 -> (int) ((machine.machineCraftTime >>> 16) & 0xFFFFL);
                    case 5 -> (int) (machine.machineCraftTime & 0xFFFFL);
                    case 6 -> (int) ((machine.machineTimeToCraft >>> 16) & 0xFFFFL);
                    case 7 -> (int) (machine.machineTimeToCraft & 0xFFFFL);
                    case 8 -> fs.isEmpty() ? -1 : BuiltInRegistries.FLUID.getId(fs.getFluid());
                    case 9 -> (amount >>> 16) & 0xFFFF;
                    case 10 -> amount & 0xFFFF;
                    case 11 -> (cap >>> 16) & 0xFFFF;
                    case 12 -> cap & 0xFFFF;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                synced[index] = value;
            }

            @Override
            public int getCount() {
                return 13;
            }
        };
        addDataSlots(this.data);
    }

    @Override
    protected void addMachineSlots() {
        addSlot(new ClaySlot(this.container, FluidTransferMachineBlockEntity.SLOT_IN_A, 28, 35, SlotTextureKind.IMPORT_1));
        addSlot(new ClaySlot(this.container, FluidTransferMachineBlockEntity.SLOT_IN_B, 46, 35, SlotTextureKind.IMPORT_2));
        addSlot(new ClayResultSlot(this.container, FluidTransferMachineBlockEntity.SLOT_OUT_A, 114, 35, SlotTextureKind.EXPORT_1));
        addSlot(new ClayResultSlot(this.container, FluidTransferMachineBlockEntity.SLOT_OUT_B, 132, 35, SlotTextureKind.EXPORT_2));
    }

    @Nullable
    public FluidTransferMachineBlockEntity getMachine() {
        return this.machine;
    }

    public long getClayEnergy() {
        if (this.machine != null && !this.level.isClientSide) {
            return this.machine.getClayEnergy();
        }
        return readLongFrom4Shorts(this.data.get(0), this.data.get(1), this.data.get(2), this.data.get(3));
    }

    public int getCraftProgressScaled(int width) {
        long craft = this.machine != null && !this.level.isClientSide
                ? this.machine.machineCraftTime
                : (((long) (this.data.get(4) & 0xFFFF)) << 16) | (this.data.get(5) & 0xFFFFL);
        long total = this.machine != null && !this.level.isClientSide
                ? this.machine.machineTimeToCraft
                : (((long) (this.data.get(6) & 0xFFFF)) << 16) | (this.data.get(7) & 0xFFFFL);
        if (total <= 0L || craft <= 0L) {
            return 0;
        }
        return (int) Math.min(width, craft * width / total);
    }

    public FluidStack getTankFluid() {
        if (this.machine != null && !this.level.isClientSide) {
            return this.machine.getTank().getFluid();
        }
        int fluidId = this.data.get(8);
        int amount = ((this.data.get(9) & 0xFFFF) << 16) | (this.data.get(10) & 0xFFFF);
        if (fluidId < 0 || amount <= 0) {
            return FluidStack.EMPTY;
        }
        Fluid fluid = BuiltInRegistries.FLUID.byId(fluidId);
        return fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    public int getTankCapacity() {
        if (this.machine != null && !this.level.isClientSide) {
            return this.machine.getTank().getCapacity();
        }
        int cap = ((this.data.get(11) & 0xFFFF) << 16) | (this.data.get(12) & 0xFFFF);
        return Math.max(FluidTransferMachineBlockEntity.TANK_CAPACITY_MB, cap);
    }

    @Override
    protected boolean canTransferToMachineInventory(ItemStack stack) {
        return FluidTransferMachineRecipes.getFluidHandler(stack.copyWithCount(1)).isPresent();
    }

    @Override
    protected boolean transferStackToMachineInventory(ItemStack stack) {
        return moveItemStackTo(stack, 0, 2, false);
    }

    @Override
    protected boolean transferStackFromMachineInventory(ItemStack stack, int slotIndex) {
        return moveItemStackToPlayerInventory(stack, slotIndex >= 2);
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.machine != null && this.machine.isRemoved()) {
            return false;
        }
        return super.stillValid(player);
    }
}
