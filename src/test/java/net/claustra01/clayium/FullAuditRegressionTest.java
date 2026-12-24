package net.claustra01.clayium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.claustra01.clayium.blockentity.LaserInterfaceBlockEntity;
import net.claustra01.clayium.blockentity.MetalChestBlockEntity;
import net.claustra01.clayium.blockentity.QuartzCrucibleBlockEntity;
import net.claustra01.clayium.blockentity.RedstoneInterfaceBlockEntity;
import net.claustra01.clayium.blockentity.SaltExtractorBlockEntity;
import net.claustra01.clayium.blockentity.SimpleClayMachineBlockEntity;
import net.claustra01.clayium.blockentity.WaterWheelBlockEntity;
import net.claustra01.clayium.datagen.ClayiumTranslations;
import net.claustra01.clayium.filter.ClayiumFilterMatcher;
import net.claustra01.clayium.registry.ClayiumBlocks;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FullAuditRegressionTest {
    private static RegistryAccess.Frozen registries;

    @BeforeAll
    static void setup() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    private static BlockState state(String id) {
        return ClayiumBlocks.byPath(id).get().defaultBlockState();
    }

    @Test
    void saltExtractorAcceptsEnergeticClayViaSidedItemHandler() {
        SaltExtractorBlockEntity be = new SaltExtractorBlockEntity(BlockPos.ZERO, state("advanced_salt_extractor"));
        // Default insert route 0 is on relative side BACK (id 3); find its world direction.
        Direction back = be.toWorldDirection(net.claustra01.clayium.util.ClayDirection.RelativeSide.BACK);
        IItemHandler handler = be.getItemHandler(back);
        ItemStack energeticClay = new ItemStack(ClayiumBlocks.byPath("energetic_clay").get(), 4);
        assertTrue(handler.isItemValid(be.clayEnergySlot, energeticClay));
        ItemStack remainder = handler.insertItem(be.clayEnergySlot, energeticClay, false);
        assertEquals(3, remainder.getCount());
        assertEquals(1, be.getStack(be.clayEnergySlot).getCount());
    }

    @Test
    void metalChestEnablesAutomationOnAllSixSidesByDefault() {
        MetalChestBlockEntity chest = new MetalChestBlockEntity(BlockPos.ZERO, state("zinc_chest"));
        for (Direction dir : Direction.values()) {
            IItemHandler handler = chest.getItemHandler(dir);
            assertTrue(handler.insertItem(0, new ItemStack(Items.CLAY_BALL, 2), false).isEmpty(), "insert " + dir);
            assertEquals(2, handler.extractItem(0, 2, false).getCount(), "extract " + dir);
        }
    }

    @Test
    void processingMachineExternalControlSupportsContinuousAndQueuedOnce() {
        SimpleClayMachineBlockEntity grinder = new SimpleClayMachineBlockEntity(BlockPos.ZERO, state("basic_grinder"));
        grinder.stopWork();
        assertEquals(-1, grinder.externalControlState);
        grinder.startWork();
        assertEquals(0, grinder.externalControlState);

        grinder.stopWork();
        grinder.doWorkOnce();
        assertEquals(1, grinder.externalControlState);
        grinder.doWorkOnce();
        assertEquals(2, grinder.externalControlState);
    }

    @Test
    void redstoneInterfaceResetsLastSignalOnStateChange() {
        RedstoneInterfaceBlockEntity ri = new RedstoneInterfaceBlockEntity(BlockPos.ZERO, state("advanced_redstone_interface"));
        ri.setControlState("Do work");
        assertEquals("Do work", ri.getControlState());
        CompoundTag tag = ri.saveCustomOnly(registries);
        assertEquals(-1, tag.getInt("LastSignal"));
    }

    @Test
    void laserInterfaceLoadWithoutLevelPreservesSavedCoordinates() {
        LaserInterfaceBlockEntity be = new LaserInterfaceBlockEntity(BlockPos.ZERO, state("clay_steel_clay_laser_interface"));
        CompoundTag tag = new CompoundTag();
        tag.putInt("CoreBlockX", 10);
        tag.putInt("CoreBlockY", -5);
        tag.putInt("CoreBlockZ", 22);
        tag.putBoolean("Synced", true);
        tag.putString("CoreBlockDimension", "minecraft:the_nether");
        be.loadCustomOnly(tag, registries);
        assertEquals(new BlockPos(10, -5, 22), be.getCoreBlockOffset());
        assertEquals("minecraft:the_nether", be.getCoreDimension().location().toString());
    }

    @Test
    void waterWheelTier2KeepsBaseEfficiency1000() {
        WaterWheelBlockEntity wheel1 = new WaterWheelBlockEntity(BlockPos.ZERO, state("clay_water_wheel"));
        WaterWheelBlockEntity wheel2 = new WaterWheelBlockEntity(BlockPos.ZERO, state("dense_clay_water_wheel"));
        assertEquals(1000, wheel1.progressEfficiency);
        assertEquals(1000, wheel2.progressEfficiency);
    }

    @Test
    void quartzCruciblePersistsCraftTimeAsIntAboveShortMax() {
        QuartzCrucibleBlockEntity crucible = new QuartzCrucibleBlockEntity(BlockPos.ZERO, state("quartz_crucible"));
        crucible.ingotQuantity = 9;
        crucible.craftTime = 40000;
        CompoundTag tag = crucible.saveCustomOnly(registries);
        QuartzCrucibleBlockEntity loaded = new QuartzCrucibleBlockEntity(BlockPos.ZERO, state("quartz_crucible"));
        loaded.loadCustomOnly(tag, registries);
        assertEquals(40000, loaded.craftTime);
        assertEquals(9, loaded.ingotQuantity);
    }

    @Test
    void fuzzyTagClassifierExcludesUmbrellaTags() {
        assertFalse(ClayiumFilterMatcher.isFuzzyEquivalenceTag(tag("c", "dusts")));
        assertFalse(ClayiumFilterMatcher.isFuzzyEquivalenceTag(tag("c", "ingots")));
        assertFalse(ClayiumFilterMatcher.isFuzzyEquivalenceTag(tag("c", "ores")));
        assertFalse(ClayiumFilterMatcher.isFuzzyEquivalenceTag(tag("c", "ores_in_ground/stone")));
        assertFalse(ClayiumFilterMatcher.isFuzzyEquivalenceTag(tag("c", "ores_in_ground/deepslate")));
        assertFalse(ClayiumFilterMatcher.isFuzzyEquivalenceTag(tag("clayium_neoforged", "shapes/dust")));
        assertFalse(ClayiumFilterMatcher.isFuzzyEquivalenceTag(tag("minecraft", "beacon_payment_items")));

        assertTrue(ClayiumFilterMatcher.isFuzzyEquivalenceTag(tag("c", "dusts/iron")));
        assertTrue(ClayiumFilterMatcher.isFuzzyEquivalenceTag(tag("c", "ingots/copper")));
        assertTrue(ClayiumFilterMatcher.isFuzzyEquivalenceTag(tag("c", "ores/clay")));
        assertTrue(ClayiumFilterMatcher.isFuzzyEquivalenceTag(tag("clayium_neoforged", "circuits/basic")));
        assertTrue(ClayiumFilterMatcher.isFuzzyEquivalenceTag(ItemTags.PLANKS));
        assertTrue(ClayiumFilterMatcher.isFuzzyEquivalenceTag(ItemTags.LOGS));
    }

    @Test
    void translatableComponentKeysDoNotUseUnsupportedIntegerFormatSpecifiers() {
        Pattern badSpecifier = Pattern.compile("%[0-9$]*d");
        for (Map<String, String> lang : List.of(ClayiumTranslations.enUs(), ClayiumTranslations.jaJp())) {
            for (String key : lang.keySet()) {
                if (key.equals("gui.Common.tier")
                        || key.startsWith("gui.WaterWheel.")
                        || key.startsWith("tooltip.MetalChest.capacity")
                        || key.startsWith("message.CAReactor.")) {
                    assertFalse(
                            badSpecifier.matcher(lang.get(key)).find(),
                            "Unsupported %d specifier in " + key + ": " + lang.get(key)
                    );
                }
            }
        }
    }

    private static TagKey<Item> tag(String ns, String path) {
        return ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ns, path));
    }
}
