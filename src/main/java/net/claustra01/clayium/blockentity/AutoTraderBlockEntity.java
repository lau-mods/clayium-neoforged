package net.claustra01.clayium.blockentity;

import java.util.List;
import javax.annotation.Nullable;
import net.claustra01.clayium.registry.ClayiumBlockEntities;
import net.claustra01.clayium.transfer.ClayiumTransfer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Auto Trader (Tier 8): automatically trades with a {@link Merchant} entity standing above it using 10M CE per trade.
 */
public class AutoTraderBlockEntity extends TieredClayContainerBlockEntity {
    public static final long ENERGY_PER_TRADE = 10_000_000L;

    @Nullable
    public Merchant merchant;
    @Nullable
    public MerchantOffers merchantOffers;
    @Nullable
    public MerchantOffer currentOffer;
    public int currentRecipeIndex = 0;

    public AutoTraderBlockEntity(BlockPos pos, BlockState state) {
        super(ClayiumBlockEntities.AUTO_TRADER.get(), pos, state, 4);
        ensureTierInitialized();
    }

    @Override
    protected void initParams() {
        this.items = NonNullList.withSize(4, ItemStack.EMPTY);
        this.clayEnergySlot = 3;
        this.listSlotsInsert.add(new int[]{0});
        this.listSlotsInsert.add(new int[]{1});
        this.listSlotsInsert.add(new int[]{0, 1});
        this.listSlotsInsert.add(new int[]{3});
        this.listSlotsExtract.add(new int[]{2});
        this.insertRoutes = new int[]{ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED, 3, 0, 1};
        this.maxAutoExtract = new int[]{-1, -1, -1, 1};
        this.extractRoutes = new int[]{ROUTE_DISABLED, ROUTE_DISABLED, 0, ROUTE_DISABLED, ROUTE_DISABLED, ROUTE_DISABLED};
        this.maxAutoInsert = new int[]{-1};
        this.slotsDrop = new int[]{0, 1, 2, 3};
        this.autoInsert = true;
        this.autoExtract = true;
    }

    @Override
    protected void initParamsByTier(int tier) {
        setDefaultTransportationParamsByTier(tier, ParamMode.MACHINE);
    }

    @Override
    public boolean acceptEnergyClay() {
        return true;
    }

    public void setCurrentRecipeIndex(int index) {
        this.currentRecipeIndex = Math.max(0, index);
        markForSync();
    }

    @Override
    public void serverTick() {
        super.serverTick();
        if (this.level == null || this.level.isClientSide) {
            return;
        }

        AABB scanBox = new AABB(
                this.worldPosition.getX(),
                this.worldPosition.getY() + 1,
                this.worldPosition.getZ(),
                this.worldPosition.getX() + 1,
                this.worldPosition.getY() + 3,
                this.worldPosition.getZ() + 1
        );
        List<Entity> merchants = this.level.getEntities((Entity) null, scanBox, e -> e.isAlive() && e instanceof Merchant);
        if (!merchants.isEmpty()) {
            this.merchant = (Merchant) merchants.getFirst();
            this.merchantOffers = this.merchant.getOffers();
            if (this.merchantOffers != null && !this.merchantOffers.isEmpty()) {
                this.currentRecipeIndex = Math.max(0, Math.min(this.currentRecipeIndex, this.merchantOffers.size() - 1));
                this.currentOffer = this.merchantOffers.get(this.currentRecipeIndex);
            } else {
                this.currentOffer = null;
            }
        } else {
            this.merchant = null;
            this.merchantOffers = null;
            this.currentOffer = null;
        }

        if (this.merchant != null && this.currentOffer != null && executeTrade(this.currentOffer)) {
            this.merchant.notifyTrade(this.currentOffer);
            this.merchant.notifyTradeUpdated(getStack(2));
        }
    }

    protected boolean executeTrade(MerchantOffer offer) {
        if (offer.isOutOfStock()) {
            return false;
        }
        ItemStack in0 = getStack(0);
        ItemStack in1 = getStack(1);
        if (!offer.satisfiedBy(in0, in1) && !offer.satisfiedBy(in1, in0)) {
            return false;
        }

        ItemStack result = offer.assemble();
        if (result.isEmpty()
                || ClayiumTransfer.canProduceItemStack(result, this.items, 2, 3, getInventoryStackLimit(2)) < result.getCount()) {
            return false;
        }

        // Vanilla applies special prices, demand and component predicates. Stage payment until CE is available.
        ItemStack after0 = in0.copy();
        ItemStack after1 = in1.copy();
        if ((!offer.take(after0, after1) && !offer.take(after1, after0)) || !consumeClayEnergy(ENERGY_PER_TRADE)) {
            return false;
        }
        setStack(0, after0.isEmpty() ? ItemStack.EMPTY : after0);
        setStack(1, after1.isEmpty() ? ItemStack.EMPTY : after1);
        ClayiumTransfer.produceItemStack(result, this.items, 2, 3, getInventoryStackLimit(2));
        markForSync();
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("RecipeIndex", this.currentRecipeIndex);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.currentRecipeIndex = tag.getInt("RecipeIndex");
    }
}
