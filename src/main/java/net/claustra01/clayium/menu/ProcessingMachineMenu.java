package net.claustra01.clayium.menu;

import javax.annotation.Nullable;
import net.claustra01.clayium.blockentity.AbstractClayMachineBlockEntity;
import net.claustra01.clayium.blockentity.AssemblerBlockEntity;
import net.claustra01.clayium.blockentity.BlastFurnaceBlockEntity;
import net.claustra01.clayium.blockentity.CACondenserBlockEntity;
import net.claustra01.clayium.blockentity.CAReactorBlockEntity;
import net.claustra01.clayium.blockentity.CentrifugeBlockEntity;
import net.claustra01.clayium.blockentity.ChemicalMetalSeparatorBlockEntity;
import net.claustra01.clayium.blockentity.ChemicalReactorBlockEntity;
import net.claustra01.clayium.blockentity.PANDuplicatorBlockEntity;
import net.claustra01.clayium.blockentity.ReactorBlockEntity;
import net.claustra01.clayium.network.IClayButtonMenu;
import net.claustra01.clayium.recipe.ClayMachineRecipeLookup;
import net.claustra01.clayium.recipe.SmelterRecipeHelper;
import net.claustra01.clayium.registry.ClayiumItems;
import net.claustra01.clayium.registry.ClayiumMenus;
import net.claustra01.clayium.util.UtilTier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Menu covering all Clayium processing machines (Simple, Assembler, Centrifuge, Chemical Reactor,
 * Chemical Metal Separator, CA Injector/Condenser/Reactor, Blast Furnace, Reactor, PAN Duplicator).
 */
public class ProcessingMachineMenu extends ClayiumBaseMenu implements IClayButtonMenu {
    public static final int PROGRESS_FURNACE = 0;
    public static final int PROGRESS_SEPARATOR = 1;
    public static final int PROGRESS_BLAST_FURNACE = 2;
    public static final int PROGRESS_REACTOR = 3;
    public static final int PROGRESS_CA_REACTOR = 4;

    public static final int BUTTON_MANUAL_CRAFT = 1;
    public static final int BUTTON_REACTOR_STATUS = 2;

    enum Layout {
        SIMPLE(1, PROGRESS_FURNACE),
        ASSEMBLER(2, PROGRESS_FURNACE),
        CENTRIFUGE(1, PROGRESS_FURNACE),
        CHEMICAL_REACTOR(2, PROGRESS_FURNACE),
        SEPARATOR(1, PROGRESS_SEPARATOR),
        BLAST_FURNACE(2, PROGRESS_BLAST_FURNACE),
        REACTOR(2, PROGRESS_REACTOR),
        CA_REACTOR(1, PROGRESS_CA_REACTOR);

        final int inputs;
        final int progressMode;

        Layout(int inputs, int progressMode) {
            this.inputs = inputs;
            this.progressMode = progressMode;
        }

        static Layout forMachine(@Nullable AbstractClayMachineBlockEntity machine) {
            return switch (machine) {
                case ChemicalMetalSeparatorBlockEntity ignored -> SEPARATOR;
                case CentrifugeBlockEntity ignored -> CENTRIFUGE;
                // All multiblock controllers inherit ChemicalReactor, but CA has only slots 0 and 1 exposed.
                case CAReactorBlockEntity ignored -> CA_REACTOR;
                case ReactorBlockEntity ignored -> REACTOR;
                case BlastFurnaceBlockEntity ignored -> BLAST_FURNACE;
                case ChemicalReactorBlockEntity ignored -> CHEMICAL_REACTOR;
                case AssemblerBlockEntity ignored -> ASSEMBLER;
                case PANDuplicatorBlockEntity ignored -> ASSEMBLER;
                case null, default -> SIMPLE;
            };
        }
    }

    @Nullable
    private final AbstractClayMachineBlockEntity machine;
    private final Container container;
    private final Layout layout;
    private final int resultSlotNum;
    private final String recipeCategoryId;

    private final ContainerData syncedData;
    private final int[] clientSynced = new int[31];

    public ProcessingMachineMenu(int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        this(containerId, playerInv, readTarget(buf), buf.readBlockPos(), buf.readableBytes() > 0 ? buf.readUtf() : "");
    }

    public ProcessingMachineMenu(int containerId, Inventory playerInv, BlockPos targetPos, BlockPos interactionPos) {
        this(containerId, playerInv, playerInv.player.level().getBlockEntity(targetPos), interactionPos, "");
    }

    public ProcessingMachineMenu(
            int containerId,
            Inventory playerInv,
            BlockEntity be,
            BlockPos interactionPos,
            String syncedCategoryId) {
        super(ClayiumMenus.PROCESSING_MACHINE.get(), containerId, playerInv, interactionPos, null, null);
        this.machine = be instanceof AbstractClayMachineBlockEntity m ? m : null;
        this.container = this.machine != null ? wrapContainer(this.machine) : new SimpleContainer(20);
        if (syncedCategoryId != null && !syncedCategoryId.isEmpty()) {
            this.recipeCategoryId = syncedCategoryId;
        } else if (this.machine instanceof ChemicalMetalSeparatorBlockEntity) {
            this.recipeCategoryId = "chemical_metal_separator";
        } else {
            this.recipeCategoryId = this.machine != null ? this.machine.getRecipeCategoryId() : "";
        }

        this.layout = Layout.forMachine(this.machine);
        this.resultSlotNum = this.machine instanceof CentrifugeBlockEntity cf ? Math.clamp(cf.resultSlotNum, 1, 4) : 1;
        initializeLayout();

        this.syncedData = new ContainerData() {
            private long lastResonanceTick = Long.MIN_VALUE;
            private double resonance;

            private double caValue() {
                if (machine instanceof CAReactorBlockEntity reactor) {
                    return reactor.getEfficiency();
                }
                if (machine instanceof CACondenserBlockEntity condenser) {
                    // Four data slots must share a single scan of the surrounding 5x5x5 cube.
                    if (this.lastResonanceTick != level.getGameTime()) {
                        this.resonance = condenser.getResonance();
                        this.lastResonanceTick = level.getGameTime();
                    }
                    return this.resonance;
                }
                return 0.0;
            }

            @Override
            public int get(int index) {
                if (machine == null || level.isClientSide) {
                    return clientSynced[index];
                }
                int[] shorts = new int[4];
                if (index < 4) {
                    putLongIntoDataSlots(machine.machineCraftTime, shorts);
                    return shorts[index];
                }
                if (index < 8) {
                    putLongIntoDataSlots(machine.machineTimeToCraft, shorts);
                    return shorts[index - 4];
                }
                if (index < 12) {
                    putLongIntoDataSlots(machine.machineConsumingEnergy, shorts);
                    return shorts[index - 8];
                }
                if (index < 16) {
                    putLongIntoDataSlots(machine.getClayEnergy(), shorts);
                    return shorts[index - 12];
                }
                if (index >= 23 && index < 27) {
                    long laser = machine instanceof ReactorBlockEntity r ? r.lastLaserEnergy : 0L;
                    putLongIntoDataSlots(laser, shorts);
                    return shorts[index - 23];
                }
                if (index >= 27 && index < 31) {
                    putLongIntoDataSlots(Double.doubleToRawLongBits(caValue()), shorts);
                    return shorts[index - 27];
                }
                return switch (index) {
                    case 16 -> machine.getTier();
                    case 17 -> machine.getRecipeTier();
                    case 18 -> (int) Math.round(machine.overclockTotalFactor * 1000.0);
                    case 19 -> UtilTier.canManualCraft(machine.getTier()) && machine.canPushButton() != 0 ? 1 : 0;
                    case 20 -> machine instanceof net.claustra01.clayium.blockentity.AbstractMultiblockMachineBlockEntity mb
                            ? (mb.constructed ? 1 : 0)
                            : 1;
                    case 21 -> machine instanceof CAReactorBlockEntity car ? (int) Math.round(car.reactorRank * 1000.0) : 0;
                    case 22 -> machine instanceof CAReactorBlockEntity car ? car.reactorHullNum : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                clientSynced[index] = value;
            }

            @Override
            public int getCount() {
                return 31;
            }
        };
        addDataSlots(this.syncedData);
    }

    @Override
    protected void configureLayout() {
        if (this.layout == Layout.SEPARATOR) {
            this.machineGuiSizeY = 96;
        } else if (this.layout == Layout.CENTRIFUGE) {
            this.machineGuiSizeY = (this.resultSlotNum + 1) * 9 + 46;
        }
    }

    @Override
    protected void addMachineSlots() {
        switch (this.layout) {
            case ASSEMBLER -> {
                addSlot(new ClaySlot(this.container, 0, 32, 35, SlotTextureKind.IMPORT_1));
                addSlot(new ClaySlot(this.container, 1, 50, 35, SlotTextureKind.IMPORT_2));
                addSlot(new ClayResultSlot(this.container, 2, 116, 35, SlotTextureKind.LARGE));
            }
            case CENTRIFUGE -> {
                addSlot(new ClaySlot(this.container, 0, 44, 35, SlotTextureKind.LARGE));
                for (int i = 0; i < this.resultSlotNum; i++) {
                    addSlot(new ClayResultSlot(
                            this.container,
                            i + 1,
                            116,
                            35 + 18 * i - 9 * (this.resultSlotNum - 1),
                            SlotTextureKind.SMALL
                    ));
                }
            }
            case CHEMICAL_REACTOR, BLAST_FURNACE, REACTOR -> {
                addSlot(new ClaySlot(this.container, 0, 32, 35, SlotTextureKind.IMPORT_1));
                addSlot(new ClaySlot(this.container, 1, 50, 35, SlotTextureKind.IMPORT_2));
                addSlot(new ClayResultSlot(this.container, 2, 110, 35, SlotTextureKind.EXPORT_1));
                addSlot(new ClayResultSlot(this.container, 3, 128, 35, SlotTextureKind.EXPORT_2));
            }
            case SEPARATOR -> {
                addSlot(new ClaySlot(this.container, 0, 25, 44, SlotTextureKind.LARGE));
                for (int i = 0; i < 4; i++) {
                    for (int j = 0; j < 4; j++) {
                        addSlot(new ClayResultSlot(this.container, i * 4 + j + 1, 85 + 18 * j, 17 + 18 * i, SlotTextureKind.SMALL));
                    }
                }
            }
            case SIMPLE, CA_REACTOR -> {
                addSlot(new ClaySlot(this.container, 0, 44, 35, SlotTextureKind.LARGE));
                addSlot(new ClayResultSlot(this.container, 1, 116, 35, SlotTextureKind.LARGE));
            }
        }
    }

    public int getProgressMode() {
        return this.layout.progressMode;
    }

    public long getMachineCraftTime() {
        return readLongFrom4Shorts(
                this.syncedData.get(0),
                this.syncedData.get(1),
                this.syncedData.get(2),
                this.syncedData.get(3)
        );
    }

    public long getMachineTimeToCraft() {
        return readLongFrom4Shorts(
                this.syncedData.get(4),
                this.syncedData.get(5),
                this.syncedData.get(6),
                this.syncedData.get(7)
        );
    }

    public long getConsumingEnergy() {
        return readLongFrom4Shorts(
                this.syncedData.get(8),
                this.syncedData.get(9),
                this.syncedData.get(10),
                this.syncedData.get(11)
        );
    }

    public long getClayEnergy() {
        return readLongFrom4Shorts(
                this.syncedData.get(12),
                this.syncedData.get(13),
                this.syncedData.get(14),
                this.syncedData.get(15)
        );
    }

    public int getTier() {
        int synced = this.syncedData.get(16);
        if (synced == 0 && this.machine != null) {
            return this.machine.getTier();
        }
        return synced;
    }

    public int getRecipeTier() {
        return this.syncedData.get(17);
    }

    public double getCaEfficiency() {
        return this.layout == Layout.CA_REACTOR ? syncedCaValue() : 0.0;
    }

    private double syncedCaValue() {
        return Double.longBitsToDouble(readLongFrom4Shorts(
                this.syncedData.get(27),
                this.syncedData.get(28),
                this.syncedData.get(29),
                this.syncedData.get(30)
        ));
    }

    public double getOverclockTotalFactor() {
        return this.syncedData.get(18) / 1000.0;
    }

    public boolean canPushButton() {
        return this.syncedData.get(19) != 0;
    }

    public boolean isConstructed() {
        return this.syncedData.get(20) != 0;
    }

    public double getCaRank() {
        return this.syncedData.get(21) / 1000.0;
    }

    public double getCaResonance() {
        return isCaCondenser() ? syncedCaValue() : 0.0;
    }

    public int getCaHullNum() {
        return this.syncedData.get(22);
    }

    public long getReactorLaserEnergy() {
        return readLongFrom4Shorts(
                this.syncedData.get(23),
                this.syncedData.get(24),
                this.syncedData.get(25),
                this.syncedData.get(26)
        );
    }

    public int getCraftProgressScaled(int width) {
        long total = getMachineTimeToCraft();
        long cur = getMachineCraftTime();
        if (total <= 0L) {
            return 0;
        }
        return (int) Math.min(width, (cur * width) / total);
    }

    public boolean isCaCondenser() {
        return this.machine instanceof CACondenserBlockEntity;
    }

    @Nullable
    public AbstractClayMachineBlockEntity getMachine() {
        return this.machine;
    }

    @Override
    public void handleGuiButton(ServerPlayer player, int buttonId) {
        if (this.machine == null || !stillValid(player)) {
            return;
        }
        if (buttonId == BUTTON_REACTOR_STATUS && this.machine instanceof CAReactorBlockEntity reactor) {
            if (!reactor.constructed && !reactor.errorMessage.isEmpty()) {
                player.sendSystemMessage(Component.literal(reactor.errorMessage));
            }
        } else if (buttonId == BUTTON_MANUAL_CRAFT && UtilTier.canManualCraft(this.machine.getTier())) {
            this.machine.pushButton();
            broadcastChanges();
        }
    }

    public String getRecipeCategoryId() {
        return this.recipeCategoryId;
    }

    public int getInputSlotCount() {
        return this.layout.inputs;
    }

    @Override
    protected boolean canTransferToMachineInventory(ItemStack stack) {
        if (this.machine instanceof ChemicalMetalSeparatorBlockEntity) {
            return stack.is(ClayiumItems.byPath("industrial_clay_dust").get());
        }
        String categoryId = getRecipeCategoryId();
        if (SmelterRecipeHelper.CATEGORY.equals(categoryId) && SmelterRecipeHelper.vanillaSmelting(this.level, stack) != null) {
            return true;
        }
        if (!categoryId.isEmpty() && this.level != null) {
            var recipes = ClayMachineRecipeLookup.recipesForCategory(this.level, categoryId);
            if (!recipes.isEmpty()) {
                return ClayMachineRecipeLookup.isCraftableAnyInput(recipes, stack, getRecipeTier());
            }
        }
        return true;
    }

    @Override
    protected boolean transferStackToMachineInventory(ItemStack stack) {
        return moveItemStackTo(stack, 0, getInputSlotCount(), false);
    }

    @Override
    protected boolean transferStackFromMachineInventory(ItemStack stack, int slotIndex) {
        return moveItemStackToPlayerInventory(stack, slotIndex >= getInputSlotCount());
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.machine != null && this.machine.isRemoved()) {
            return false;
        }
        return super.stillValid(player);
    }
}
