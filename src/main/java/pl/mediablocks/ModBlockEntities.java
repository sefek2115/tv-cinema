package pl.mediablocks;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class ModBlockEntities {

    public static final BlockEntityType<MediaBlockEntity> MEDIA_BLOCK_ENTITY = register(
            "media_block_entity",
            MediaBlockEntity::new,
            ModBlocks.SMALL_TV,
            ModBlocks.LARGE_TV,
            ModBlocks.HUGE_TV,
            ModBlocks.RADIO
    );

    private static <T extends BlockEntity> BlockEntityType<T> register(
            String name,
            FabricBlockEntityTypeBuilder.Factory<? extends T> factory,
            Block... blocks
    ) {
        Identifier id = Identifier.fromNamespaceAndPath(MediaBlocks.MOD_ID, name);
        return Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                id,
                FabricBlockEntityTypeBuilder.<T>create(factory, blocks).build()
        );
    }

    public static void init() {
        // Wymusza inicjalizację klasy i rejestrację MEDIA_BLOCK_ENTITY.
    }
}
