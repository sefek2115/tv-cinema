package pl.mediablocks;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

public class ModBlocks {

    // obrysy (patrząc na północ): minX, minY, minZ, maxX, maxY, maxZ
    public static final Block SMALL_TV = registerBlock("small_tv", new double[]{2, 0, 6, 14, 12, 10});
    public static final Block LARGE_TV = registerBlock("large_tv", new double[]{0, 0, 5, 16, 16, 10});
    public static final Block HUGE_TV = registerBlock("huge_tv", new double[]{0, 0, 13, 16, 16, 16});
    public static final Block RADIO = registerBlock("radio", new double[]{2, 0, 5, 14, 9, 11});

    private static Block registerBlock(String name, double[] box) {
        Identifier id = Identifier.fromNamespaceAndPath(MediaBlocks.MOD_ID, name);
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                .setId(key)
                .strength(1.5F)
                .noOcclusion()
                .lightLevel(state -> state.getValue(MediaBlock.ON) ? 6 : 0);
        Block block = new MediaBlock(props, box);
        return Registry.register(BuiltInRegistries.BLOCK, id, block);
    }

    private static void registerBlockItem(String name, Block block) {
        Identifier id = Identifier.fromNamespaceAndPath(MediaBlocks.MOD_ID, name);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item.Properties props = new Item.Properties().setId(key);
        BlockItem item = new BlockItem(block, props);
        Registry.register(BuiltInRegistries.ITEM, id, item);
    }

    public static void register() {
        // Rejestracja itemów do bloków
        registerBlockItem("small_tv", SMALL_TV);
        registerBlockItem("large_tv", LARGE_TV);
        registerBlockItem("huge_tv", HUGE_TV);
        registerBlockItem("radio", RADIO);

        // Dodanie do zakładki Building Blocks (kreatywna)
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(entries -> {
            entries.accept(SMALL_TV);
            entries.accept(LARGE_TV);
            entries.accept(HUGE_TV);
            entries.accept(RADIO);
        });
    }
}
