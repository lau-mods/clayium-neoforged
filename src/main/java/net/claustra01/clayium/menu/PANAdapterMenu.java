package net.claustra01.clayium.menu;

import javax.annotation.Nullable;
import net.claustra01.clayium.blockentity.PANAdapterBlockEntity;
import net.claustra01.clayium.filter.ClayiumFilterMatcher;
import net.claustra01.clayium.network.IClayButtonMenu;
import net.claustra01.clayium.registry.ClayiumMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Menu for PAN Adapter (T10..T13): 3x3 pattern memory slots, 3x3 result preview slots across 1..8 pages,
 * plus 9 bottom sub-item slots.
 */
public class PANAdapterMenu extends ClayiumBaseMenu implements IClayButtonMenu {
    public static final int BUTTON_PREVIOUS_PAGE = NormalInventoryMenu.BUTTON_PREVIOUS_PAGE;
    public static final int BUTTON_NEXT_PAGE = NormalInventoryMenu.BUTTON_NEXT_PAGE;

    @Nullable
    private final PANAdapterBlockEntity adapter;
    private final Container backingContainer;
    private int currentPage = 0;
    private int maxPage = 1;

    public PANAdapterMenu(int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        this(
                containerId,
                playerInv,
                readTarget(buf),
                buf.readBlockPos(),
                buf.readableBytes() > 0 ? buf.readVarInt() : 0
        );
    }

    public PANAdapterMenu(int containerId, Inventory playerInv, BlockPos targetPos, BlockPos interactionPos) {
        this(containerId, playerInv, playerInv.player.level().getBlockEntity(targetPos), interactionPos, 0);
    }

    public PANAdapterMenu(
            int containerId,
            Inventory playerInv,
            BlockEntity be,
            BlockPos interactionPos,
            int syncedPageNum) {
        super(ClayiumMenus.PAN_ADAPTER.get(), containerId, playerInv, interactionPos, null, null);
        this.adapter = be instanceof PANAdapterBlockEntity pa ? pa : null;
        int resolvedPages = syncedPageNum > 0
                ? syncedPageNum
                : (this.adapter != null ? this.adapter.getPageNum() : 1);
        this.maxPage = Math.max(1, Math.min(PANAdapterBlockEntity.MAX_PAGES, resolvedPages));
        if (this.adapter != null && !playerInv.player.level().isClientSide) {
            this.adapter.onSlotChange();
        }
        this.backingContainer = (!this.level.isClientSide && this.adapter != null)
                ? wrapContainer(this.adapter)
                : new SimpleContainer(PANAdapterBlockEntity.TOTAL_SLOTS);
        initializeLayout();

        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return currentPage;
            }

            @Override
            public void set(int value) {
                setPage(value);
            }
        });
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return maxPage;
            }

            @Override
            public void set(int value) {
                maxPage = Math.max(1, value);
            }
        });
    }

    @Override
    protected void configureLayout() {
        this.machineGuiSizeY = 96;
    }

    @Override
    protected void addMachineSlots() {
        int patternOffsetX = (this.machineGuiSizeX - 54) / 2 - 30 + 1;
        int previewOffsetX = (this.machineGuiSizeX - 54) / 2 + 30 + 1;
        for (int page = 0; page < this.maxPage; page++) {
            final int pageIndex = page;
            int pageBase = page * PANAdapterBlockEntity.SLOTS_PER_PAGE;
            for (int j = 0; j < 3; j++) {
                for (int i = 0; i < 3; i++) {
                    addSlot(new ClayMemorySlot(
                            this.backingContainer,
                            pageBase + i + j * 3,
                            i * 18 + patternOffsetX,
                            j * 18 + 18,
                            SlotTextureKind.SMALL) {
                        @Override
                        public boolean isActive() {
                            return PANAdapterMenu.this.currentPage == pageIndex;
                        }

                        @Override
                        public void handlePhantomClick(ItemStack carried) {
                            if (carried.isEmpty()) {
                                set(ItemStack.EMPTY);
                            } else {
                                ItemStack copy = carried.copy();
                                if (ClayiumFilterMatcher.isFilter(copy) && ClayiumFilterMatcher.isCopyMode(copy)) {
                                    ClayiumFilterMatcher.withCopyFlag(copy, false);
                                }
                                set(copy);
                            }
                        }
                    });
                }
            }

            for (int j = 0; j < 3; j++) {
                for (int i = 0; i < 3; i++) {
                    addSlot(new ClayResultSlot(
                            this.backingContainer,
                            pageBase + 9 + i + j * 3,
                            i * 18 + previewOffsetX,
                            j * 18 + 18,
                            SlotTextureKind.SMALL) {
                        @Override
                        public boolean isActive() {
                            return PANAdapterMenu.this.currentPage == pageIndex;
                        }

                        @Override
                        public boolean mayPickup(Player player) {
                            return false;
                        }
                    });
                }
            }
        }

        int subOffsetX = (this.machineGuiSizeX - 162) / 2 + 1;
        for (int i = 0; i < PANAdapterBlockEntity.SUB_SLOT_COUNT; i++) {
            addSlot(new ClaySlot(
                    this.backingContainer,
                    PANAdapterBlockEntity.SUB_SLOT_START + i,
                    i * 18 + subOffsetX,
                    74,
                    SlotTextureKind.SMALL));
        }
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < this.machineSlotCount && !this.slots.get(slotId).isActive()) {
            return;
        }
        super.clicked(slotId, button, clickType, player);
        if (!this.level.isClientSide && this.adapter != null && slotId >= 0 && slotId < this.machineSlotCount) {
            this.adapter.onSlotChange();
            broadcastChanges();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return (this.level.isClientSide || (this.adapter != null && !this.adapter.isRemoved()))
                && super.stillValid(player);
    }

    @Override
    protected boolean canTransferToMachineInventory(ItemStack stack) {
        return false;
    }

    @Override
    protected boolean transferStackFromMachineInventory(ItemStack stack, int slotIndex) {
        int subSlotStart = this.maxPage * PANAdapterBlockEntity.SLOTS_PER_PAGE;
        if (slotIndex < subSlotStart) {
            return false;
        }
        return super.transferStackFromMachineInventory(stack, slotIndex);
    }

    public boolean isMultipage() {
        return this.maxPage > 1;
    }

    public int getPresentPageNum() {
        return this.currentPage + 1;
    }

    public int getMaxPageNum() {
        return this.maxPage;
    }

    public void setPage(int page) {
        if (this.maxPage <= 1) {
            this.currentPage = 0;
            return;
        }
        this.currentPage = Math.floorMod(page, this.maxPage);
    }

    @Override
    public void handleGuiButton(ServerPlayer player, int buttonId) {
        if (buttonId == BUTTON_PREVIOUS_PAGE) {
            setPage(this.currentPage - 1);
            broadcastChanges();
        } else if (buttonId == BUTTON_NEXT_PAGE) {
            setPage(this.currentPage + 1);
            broadcastChanges();
        }
    }
}
