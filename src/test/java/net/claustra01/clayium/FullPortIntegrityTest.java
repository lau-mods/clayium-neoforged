package net.claustra01.clayium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.claustra01.clayium.material.CMaterials;
import net.claustra01.clayium.material.CShape;
import net.claustra01.clayium.registry.ClayiumBlockEntities;
import net.claustra01.clayium.registry.ClayiumBlocks;
import net.claustra01.clayium.registry.ClayiumEntities;
import net.claustra01.clayium.registry.ClayiumItems;
import net.claustra01.clayium.registry.ClayiumMenus;
import net.claustra01.clayium.registry.ClayiumRecipeTypes;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FullPortIntegrityTest {
    private static Path projectDir;

    @BeforeAll
    static void setup() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        projectDir = Path.of(System.getProperty("clayium.projectDir", "."));
    }

    @Test
    void allRegistriesBlockEntitiesAndMaterialBindingsAreConsistent() throws IOException {
        assertEquals(428, ClayiumBlocks.all().size());
        assertEquals(303, ClayiumItems.standaloneItems().size());
        assertEquals(428, ClayiumItems.blockItems().size());
        assertEquals(731, ClayiumItems.REGISTRY.getEntries().size());

        assertEquals(44, ClayiumBlockEntities.REGISTRY.getEntries().size());
        for (var holder : ClayiumBlockEntities.REGISTRY.getEntries()) {
            BlockEntityType<?> type = holder.get();
            assertFalse(type.getValidBlocks().isEmpty(), "Empty valid blocks for " + holder.getId());
        }

        for (var entry : ClayiumBlocks.all().entrySet()) {
            Block block = entry.getValue().get();
            if (block instanceof EntityBlock entityBlock) {
                BlockEntity be = entityBlock.newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
                assertNotNull(be, "Null BlockEntity for " + entry.getKey());
                assertTrue(
                        be.getType().isValid(block.defaultBlockState()),
                        "BlockEntityType mismatch for " + entry.getKey()
                );
            }
        }

        assertEquals(2, ClayiumEntities.REGISTRY.getEntries().size());
        assertEquals(21, ClayiumMenus.REGISTRY.getEntries().size());
        assertEquals(26, ClayiumRecipeTypes.REGISTRY.getEntries().size());

        assertEquals(
                ClayiumItems.byPath("octuple_compressed_energetic_clay").get(),
                CMaterials.getItem(CMaterials.OCTUPLE_CLAY, CShape.BLOCK)
        );
        assertEquals(
                ClayiumItems.byPath("salt").get(),
                CMaterials.getItem(CMaterials.SALT, CShape.DUST)
        );

        Path mainJava = projectDir.resolve("src/main/java");
        Pattern itemLookup = Pattern.compile("ClayiumItems\\.byPath\\(\\s*\"([a-z0-9_]+)\"\\s*\\)");
        Pattern blockLookup = Pattern.compile("ClayiumBlocks\\.byPath\\(\\s*\"([a-z0-9_]+)\"\\s*\\)");
        try (Stream<Path> walk = Files.walk(mainJava)) {
            List<Path> files = walk.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".java")).toList();
            for (Path file : files) {
                String content = Files.readString(file);
                Matcher itemMatcher = itemLookup.matcher(content);
                while (itemMatcher.find()) {
                    String path = itemMatcher.group(1);
                    assertNotNull(ClayiumItems.byPath(path).get(), "Invalid item lookup " + path + " in " + file);
                }
                Matcher blockMatcher = blockLookup.matcher(content);
                while (blockMatcher.find()) {
                    String path = blockMatcher.group(1);
                    assertNotNull(ClayiumBlocks.byPath(path).get(), "Invalid block lookup " + path + " in " + file);
                }
            }
        }
    }

    @Test
    void allJsonAssetsModelsTexturesLootTablesAndTranslationsAreValid() throws IOException {
        Path genDir = projectDir.resolve("src/generated/resources");
        Path mainResDir = projectDir.resolve("src/main/resources");
        for (Path root : List.of(genDir, mainResDir)) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(root)) {
                List<Path> jsonFiles = walk.filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".json"))
                        .toList();
                for (Path jsonFile : jsonFiles) {
                    byte[] raw = Files.readAllBytes(jsonFile);
                    boolean hasBom = raw.length >= 3
                            && (raw[0] & 0xFF) == 0xEF
                            && (raw[1] & 0xFF) == 0xBB
                            && (raw[2] & 0xFF) == 0xBF;
                    assertFalse(hasBom, "UTF-8 BOM found in " + jsonFile);
                    JsonElement parsed = JsonParser.parseString(new String(raw, StandardCharsets.UTF_8));
                    assertNotNull(parsed, "Null JSON in " + jsonFile);
                }
            }
        }

        Path genAssets = genDir.resolve("assets/clayium_neoforged");
        Path mainAssets = mainResDir.resolve("assets/clayium_neoforged");
        Path genData = genDir.resolve("data/clayium_neoforged");

        JsonObject en = JsonParser.parseString(Files.readString(genAssets.resolve("lang/en_us.json"))).getAsJsonObject();
        JsonObject ja = JsonParser.parseString(Files.readString(genAssets.resolve("lang/ja_jp.json"))).getAsJsonObject();
        assertEquals(en.keySet(), ja.keySet(), "en_us and ja_jp language keys must match 1:1");
        for (String key : en.keySet()) {
            assertFalse(en.get(key).getAsString().isBlank(), "Blank en_us value for " + key);
            assertFalse(ja.get(key).getAsString().isBlank(), "Blank ja_jp value for " + key);
        }

        for (String blockPath : ClayiumBlocks.all().keySet()) {
            assertTrue(
                    Files.isRegularFile(genAssets.resolve("blockstates/" + blockPath + ".json"))
                            || Files.isRegularFile(mainAssets.resolve("blockstates/" + blockPath + ".json")),
                    "Missing blockstate for " + blockPath
            );
            assertTrue(
                    Files.isRegularFile(genData.resolve("loot_table/blocks/" + blockPath + ".json")),
                    "Missing loot table for " + blockPath
            );
            String langKey = "block.clayium_neoforged." + blockPath;
            assertTrue(en.has(langKey) && !en.get(langKey).getAsString().isBlank(), "Missing EN block key " + langKey);
            assertTrue(ja.has(langKey) && !ja.get(langKey).getAsString().isBlank(), "Missing JA block key " + langKey);
        }

        for (var holder : ClayiumItems.REGISTRY.getEntries()) {
            String itemPath = holder.getId().getPath();
            assertTrue(
                    Files.isRegularFile(genAssets.resolve("models/item/" + itemPath + ".json"))
                            || Files.isRegularFile(mainAssets.resolve("models/item/" + itemPath + ".json")),
                    "Missing item model for " + itemPath
            );
            if (!ClayiumBlocks.all().containsKey(itemPath)) {
                String langKey = "item.clayium_neoforged." + itemPath;
                assertTrue(en.has(langKey) && !en.get(langKey).getAsString().isBlank(), "Missing EN item key " + langKey);
                assertTrue(ja.has(langKey) && !ja.get(langKey).getAsString().isBlank(), "Missing JA item key " + langKey);
            }
        }

        for (Path modelsRoot : List.of(genAssets.resolve("models"), mainAssets.resolve("models"))) {
            if (!Files.isDirectory(modelsRoot)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(modelsRoot)) {
                List<Path> modelFiles = walk.filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".json"))
                        .toList();
                for (Path modelFile : modelFiles) {
                    JsonObject obj = JsonParser.parseString(Files.readString(modelFile)).getAsJsonObject();
                    if (obj.has("parent")) {
                        String parent = obj.get("parent").getAsString();
                        if (parent.startsWith("clayium_neoforged:")) {
                            String rel = parent.substring("clayium_neoforged:".length());
                            assertTrue(
                                    Files.isRegularFile(genAssets.resolve("models/" + rel + ".json"))
                                            || Files.isRegularFile(mainAssets.resolve("models/" + rel + ".json")),
                                    "Missing parent model " + parent + " in " + modelFile
                            );
                        }
                    }
                    if (obj.has("textures") && obj.get("textures").isJsonObject()) {
                        for (Map.Entry<String, JsonElement> texEntry : obj.getAsJsonObject("textures").entrySet()) {
                            String val = texEntry.getValue().getAsString();
                            if (val.startsWith("clayium_neoforged:")) {
                                String rel = val.substring("clayium_neoforged:".length());
                                assertTrue(
                                        Files.isRegularFile(mainAssets.resolve("textures/" + rel + ".png"))
                                                || Files.isRegularFile(genAssets.resolve("textures/" + rel + ".png")),
                                        "Missing texture " + val + " referenced in " + modelFile
                                );
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void dedicatedServerIsolationOptionalJeiAndMetadataHold() throws IOException {
        Path mainJava = projectDir.resolve("src/main/java");
        Pattern workflowTerm = Pattern.compile("(?i)st" + "ep\\s*[0-9]");
        Set<String> clientMarkers = Set.of(
                "net.minecraft.client.",
                "com.mojang.blaze3d.",
                "org.lwjgl.",
                "net.neoforged.neoforge.client."
        );
        Set<String> legacyMarkers = Set.of(
                "cofh.api.",
                "invtweaks.",
                "codechicken.",
                "ic2.",
                "minetweaker.",
                "gregtech.",
                "cpw.mods.",
                "TO" + "DO",
                "FIX" + "ME"
        );
        List<String> violations = new ArrayList<>();

        try (Stream<Path> walk = Files.walk(mainJava)) {
            List<Path> files = walk.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".java")).toList();
            for (Path file : files) {
                String rel = mainJava.relativize(file).toString().replace('\\', '/');
                String content = Files.readString(file);
                boolean isClientAllowed = rel.startsWith("net/claustra01/clayium/client/")
                        || rel.startsWith("net/claustra01/clayium/datagen/")
                        || rel.startsWith("net/claustra01/clayium/integration/jei/");
                if (!isClientAllowed) {
                    for (String marker : clientMarkers) {
                        if (content.contains(marker)) {
                            violations.add(rel + ": client marker " + marker);
                        }
                    }
                }
                if (!rel.startsWith("net/claustra01/clayium/integration/jei/") && content.contains("mezz.jei.")) {
                    violations.add(rel + ": JEI reference outside integration/jei");
                }
                for (String marker : legacyMarkers) {
                    if (content.contains(marker)) {
                        violations.add(rel + ": forbidden marker " + marker);
                    }
                }
                if (workflowTerm.matcher(content).find()) {
                    violations.add(rel + ": workflow term match");
                }
            }
        }
        assertEquals(List.of(), violations, "Unexpected server/dependency/hygiene violations: " + violations);

        String modsToml = Files.readString(projectDir.resolve("src/main/templates/META-INF/neoforge.mods.toml"));
        assertTrue(modsToml.contains("modId=\"jei\"") && modsToml.contains("type=\"optional\""));
        assertTrue(Files.isRegularFile(projectDir.resolve("LICENCE")));
        assertFalse(Files.exists(projectDir.resolve("src/main/resources/mcmod.info")));
        assertFalse(Files.exists(projectDir.resolve("src/main/resources/assets/clayium")));
    }
}
