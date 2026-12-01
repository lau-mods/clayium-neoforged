package net.claustra01.clayium.integration.jei;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import org.jetbrains.annotations.Nullable;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.claustra01.clayium.ClayiumMod;
import net.claustra01.clayium.client.screen.ClayCraftingTableScreen;
import net.claustra01.clayium.client.screen.ClayWorkTableScreen;
import net.claustra01.clayium.client.screen.ProcessingMachineScreen;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.MachineCategorySpec;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.MachineDisplayEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiCatalog.SeparatorDisplayEntry;
import net.claustra01.clayium.integration.jei.ClayiumJeiTransferInfos.ClayCraftingTableTransferInfo;
import net.claustra01.clayium.integration.jei.ClayiumJeiTransferInfos.ClayWorkTableTransferInfo;
import net.claustra01.clayium.integration.jei.ClayiumJeiTransferInfos.ProcessingMachineTransferInfo;
import net.claustra01.clayium.menu.ProcessingMachineMenu;
import net.claustra01.clayium.recipe.ClayMachineRecipe;
import net.claustra01.clayium.recipe.ClayWorkTableRecipe;
import net.claustra01.clayium.recipe.FluidTransferMachineRecipes;
import net.claustra01.clayium.registry.ClayiumBlocks;
import net.claustra01.clayium.registry.ClayiumItems;
import net.claustra01.clayium.registry.ClayiumRecipeTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * Isolated optional JEI plugin registering all Clayium recipe categories, catalysts,
 * screen click areas, recipe transfer handlers, dynamic crafting displays, and item subtype interpreters.
 */
@JeiPlugin
public class ClayiumJeiPlugin implements IModPlugin {
    public static final ResourceLocation PLUGIN_UID = ClayiumJeiCatalog.PLUGIN_UID;

    private static final String[] CAPSULE_PATHS = {
            "fluid_capsule_1000",
            "fluid_capsule_125",
            "fluid_capsule_25",
            "fluid_capsule_5",
            "fluid_capsule_1"
    };

    private static final String[] COBBLESTONE_GENERATOR_PATHS = {
            "clay_cobblestone_generator",
            "dense_clay_cobblestone_generator",
            "simple_cobblestone_generator",
            "basic_cobblestone_generator",
            "advanced_cobblestone_generator",
            "precision_cobblestone_generator",
            "clay_steel_cobblestone_generator"
    };

    private static final String[] SALT_EXTRACTOR_PATHS = {
            "basic_salt_extractor",
            "advanced_salt_extractor",
            "precision_salt_extractor",
            "clay_steel_salt_extractor"
    };

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        ISubtypeInterpreter<ItemStack> capsuleInterpreter = new ISubtypeInterpreter<>() {
            @Override
            public @Nullable Object getSubtypeData(ItemStack ingredient, UidContext context) {
                return interpretFluidCapsuleSubtype(ingredient, context);
            }

            @Override
            @SuppressWarnings("removal")
            public String getLegacyStringSubtypeInfo(ItemStack ingredient, UidContext context) {
                String info = interpretFluidCapsuleSubtype(ingredient, context);
                return info != null ? info : "";
            }
        };
        for (String path : CAPSULE_PATHS) {
            registration.registerSubtypeInterpreter(ClayiumItems.byPath(path).get(), capsuleInterpreter);
        }
        ISubtypeInterpreter<ItemStack> storageInterpreter = new ISubtypeInterpreter<>() {
            @Override
            public @Nullable Object getSubtypeData(ItemStack ingredient, UidContext context) {
                return interpretStorageContainerSubtype(ingredient, context);
            }

            @Override
            @SuppressWarnings("removal")
            public String getLegacyStringSubtypeInfo(ItemStack ingredient, UidContext context) {
                String info = interpretStorageContainerSubtype(ingredient, context);
                return info != null ? info : "";
            }
        };
        registration.registerSubtypeInterpreter(
                ClayiumItems.byPath("storage_container").get(),
                storageInterpreter
        );
    }

    public static @Nullable String interpretFluidCapsuleSubtype(ItemStack stack, UidContext context) {
        return ClayiumJeiCatalog.interpretFluidCapsuleSubtype(stack);
    }

    public static @Nullable String interpretStorageContainerSubtype(ItemStack stack, UidContext context) {
        return ClayiumJeiCatalog.interpretStorageContainerSubtype(stack);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper guiHelper = registration.getJeiHelpers().getGuiHelper();
        for (MachineCategorySpec spec : ClayiumJeiCatalog.machineCategorySpecs()) {
            RecipeType<MachineDisplayEntry> recipeType = ClayiumJeiRecipeTypes.forMachineCategory(spec.categoryId());
            if (recipeType != null) {
                registration.addRecipeCategories(new ClayMachineJeiCategory(guiHelper, recipeType, spec));
            }
        }
        registration.addRecipeCategories(
                new ChemicalMetalSeparatorJeiCategory(guiHelper),
                new ClayWorkTableJeiCategory(guiHelper),
                new DescriptionJeiCategories.CobblestoneGeneratorCategory(guiHelper),
                new DescriptionJeiCategories.SaltExtractorCategory(guiHelper),
                new DescriptionJeiCategories.QuartzCrucibleCategory(guiHelper),
                new DescriptionJeiCategories.SolarClayFabricatorCategory(guiHelper),
                new DescriptionJeiCategories.ClayTreeCategory(guiHelper)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            RecipeManager recipeManager = level.getRecipeManager();
            for (MachineCategorySpec spec : ClayiumJeiCatalog.machineCategorySpecs()) {
                RecipeType<MachineDisplayEntry> jeiType = ClayiumJeiRecipeTypes.forMachineCategory(spec.categoryId());
                if (jeiType == null) {
                    continue;
                }
                List<RecipeHolder<ClayMachineRecipe>> raw = recipeManager.getAllRecipesFor(
                        ClayiumRecipeTypes.byCategory(spec.categoryId()).get());
                List<MachineDisplayEntry> entries = new ArrayList<>(raw.size());
                for (RecipeHolder<ClayMachineRecipe> holder : raw) {
                    entries.add(MachineDisplayEntry.fromRecipe(holder.id(), holder.value(), spec.tierTable()));
                }
                if ("fluid_transfer_machine".equals(spec.categoryId())) {
                    int idx = 0;
                    for (ClayMachineRecipe ftm : FluidTransferMachineRecipes.buildDisplayRecipes()) {
                        entries.add(MachineDisplayEntry.fromRecipe(
                                ClayiumMod.id("jei/fluid_transfer_" + (idx++)),
                                ftm,
                                spec.tierTable()
                        ));
                    }
                }
                entries.sort(ClayiumJeiCatalog.MACHINE_COMPARATOR);
                registration.addRecipes(jeiType, entries);
            }

            List<SeparatorDisplayEntry> separatorEntries = ClayiumJeiCatalog.expandSeparatorRecipes(
                    recipeManager.getAllRecipesFor(ClayiumRecipeTypes.CHEMICAL_METAL_SEPARATOR.get()));
            registration.addRecipes(ClayiumJeiRecipeTypes.CHEMICAL_METAL_SEPARATOR, separatorEntries);

            List<RecipeHolder<ClayWorkTableRecipe>> workTableRecipes = new ArrayList<>(
                    recipeManager.getAllRecipesFor(ClayiumRecipeTypes.CLAY_WORK_TABLE.get()));
            workTableRecipes.sort(ClayiumJeiCatalog.WORK_TABLE_COMPARATOR);
            registration.addRecipes(ClayiumJeiRecipeTypes.CLAY_WORK_TABLE, workTableRecipes);
        }

        registration.addRecipes(ClayiumJeiRecipeTypes.COBBLESTONE_GENERATOR, ClayiumJeiCatalog.buildCobblestoneGeneratorEntries());
        registration.addRecipes(ClayiumJeiRecipeTypes.SALT_EXTRACTOR, ClayiumJeiCatalog.buildSaltExtractorEntries());
        registration.addRecipes(ClayiumJeiRecipeTypes.QUARTZ_CRUCIBLE, ClayiumJeiCatalog.buildQuartzCrucibleEntries());
        registration.addRecipes(ClayiumJeiRecipeTypes.SOLAR_CLAY_FABRICATOR, ClayiumJeiCatalog.buildSolarClayFabricatorEntries());
        registration.addRecipes(ClayiumJeiRecipeTypes.CLAY_TREE, ClayiumJeiCatalog.buildClayTreeEntries());

        registration.addRecipes(RecipeTypes.CRAFTING, ClayiumJeiCatalog.buildSpecialCraftingRecipes());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (MachineCategorySpec spec : ClayiumJeiCatalog.machineCategorySpecs()) {
            RecipeType<MachineDisplayEntry> jeiType = ClayiumJeiRecipeTypes.forMachineCategory(spec.categoryId());
            if (jeiType == null) {
                continue;
            }
            for (String path : spec.catalystPaths()) {
                registration.addRecipeCatalyst(ClayiumBlocks.byPath(path).get(), jeiType);
                if ("smelter".equals(spec.categoryId())) {
                    registration.addRecipeCatalyst(ClayiumBlocks.byPath(path).get(), RecipeTypes.SMELTING);
                }
            }
        }
        registration.addRecipeCatalyst(
                ClayiumBlocks.byPath("chemical_metal_separator").get(),
                ClayiumJeiRecipeTypes.CHEMICAL_METAL_SEPARATOR
        );
        registration.addRecipeCatalyst(
                ClayiumBlocks.byPath("clay_work_table").get(),
                ClayiumJeiRecipeTypes.CLAY_WORK_TABLE
        );
        registration.addRecipeCatalyst(
                ClayiumBlocks.byPath("clay_crafting_table").get(),
                RecipeTypes.CRAFTING
        );
        for (String path : COBBLESTONE_GENERATOR_PATHS) {
            registration.addRecipeCatalyst(ClayiumBlocks.byPath(path).get(), ClayiumJeiRecipeTypes.COBBLESTONE_GENERATOR);
        }
        for (String path : SALT_EXTRACTOR_PATHS) {
            registration.addRecipeCatalyst(ClayiumBlocks.byPath(path).get(), ClayiumJeiRecipeTypes.SALT_EXTRACTOR);
        }
        registration.addRecipeCatalyst(ClayiumBlocks.byPath("quartz_crucible").get(), ClayiumJeiRecipeTypes.QUARTZ_CRUCIBLE);
        registration.addRecipeCatalyst(ClayiumBlocks.byPath("solar_clay_fabricator_mk1").get(), ClayiumJeiRecipeTypes.SOLAR_CLAY_FABRICATOR);
        registration.addRecipeCatalyst(ClayiumBlocks.byPath("solar_clay_fabricator_mk2").get(), ClayiumJeiRecipeTypes.SOLAR_CLAY_FABRICATOR);
        registration.addRecipeCatalyst(ClayiumBlocks.byPath("lithium_solar_clay_fabricator").get(), ClayiumJeiRecipeTypes.SOLAR_CLAY_FABRICATOR);
        registration.addRecipeCatalyst(ClayiumBlocks.byPath("clay_tree_sapling").get(), ClayiumJeiRecipeTypes.CLAY_TREE);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(ProcessingMachineScreen.class, new IGuiContainerHandler<>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(ProcessingMachineScreen screen) {
                if (screen.getMenu().getProgressMode() == ProcessingMachineMenu.PROGRESS_CA_REACTOR) {
                    return List.of(new Rect2i(
                            screen.getGuiLeft() + screen.getMenu().machineGuiSizeX - 84,
                            screen.getGuiTop() + screen.getMenu().machineGuiSizeY - 1,
                            80,
                            12
                    ));
                }
                return List.of();
            }

            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(
                    ProcessingMachineScreen screen,
                    double guiMouseX,
                    double guiMouseY) {
                String catId = screen.getMenu().getRecipeCategoryId();
                if ("chemical_metal_separator".equals(catId)) {
                    return List.of(IGuiClickableArea.createBasic(
                            55, 44, 24, 17, ClayiumJeiRecipeTypes.CHEMICAL_METAL_SEPARATOR));
                }
                int barX = (screen.getMenu().machineGuiSizeX - 24) / 2;
                if ("smelter".equals(catId)) {
                    RecipeType<MachineDisplayEntry> smelterType = ClayiumJeiRecipeTypes.forMachineCategory("smelter");
                    if (smelterType != null) {
                        return List.of(IGuiClickableArea.createBasic(
                                barX, 35, 24, 17, smelterType, RecipeTypes.SMELTING));
                    }
                }
                RecipeType<MachineDisplayEntry> machineType = ClayiumJeiRecipeTypes.forMachineCategory(catId);
                if (machineType != null) {
                    return List.of(IGuiClickableArea.createBasic(barX, 35, 24, 17, machineType));
                }
                return List.of();
            }
        });

        registration.addRecipeClickArea(
                ClayWorkTableScreen.class, 48, 29, 80, 16, ClayiumJeiRecipeTypes.CLAY_WORK_TABLE);
        registration.addRecipeClickArea(
                ClayCraftingTableScreen.class, 89, 35, 24, 17, RecipeTypes.CRAFTING);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new ClayCraftingTableTransferInfo(RecipeTypes.CRAFTING));
        registration.addRecipeTransferHandler(new ClayWorkTableTransferInfo());

        for (MachineCategorySpec spec : ClayiumJeiCatalog.machineCategorySpecs()) {
            RecipeType<MachineDisplayEntry> jeiType = ClayiumJeiRecipeTypes.forMachineCategory(spec.categoryId());
            if (jeiType != null) {
                registration.addRecipeTransferHandler(new ProcessingMachineTransferInfo<>(
                        jeiType,
                        spec.categoryId(),
                        MachineDisplayEntry::tier,
                        entry -> entry.inputs().size()
                ));
            }
        }
        registration.addRecipeTransferHandler(new ProcessingMachineTransferInfo<>(
                ClayiumJeiRecipeTypes.CHEMICAL_METAL_SEPARATOR,
                "chemical_metal_separator",
                SeparatorDisplayEntry::tier,
                entry -> 1
        ));
        registration.addRecipeTransferHandler(new ProcessingMachineTransferInfo<>(
                RecipeTypes.SMELTING,
                "smelter",
                holder -> 0,
                holder -> 1
        ));
    }
}
