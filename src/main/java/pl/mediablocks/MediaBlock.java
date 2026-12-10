package pl.mediablocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class MediaBlock extends Block implements EntityBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** true = telewizor / radio włączone (ekran świeci, radio ma podświetloną skalę) */
    public static final BooleanProperty ON = BooleanProperty.create("on");

    /** Obrys bloku patrząc na północ: minX, minY, minZ, maxX, maxY, maxZ (0-16). */
    private final double[] box;
    private VoxelShape[] shapes;

    public MediaBlock(Properties properties, double[] box) {
        super(properties);
        this.box = box;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ON, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ON);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(ON, false);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (shapes == null) {
            double x0 = box[0], y0 = box[1], z0 = box[2], x1 = box[3], y1 = box[4], z1 = box[5];
            shapes = new VoxelShape[4];
            // 0 = north, 1 = east, 2 = south, 3 = west
            shapes[0] = Block.box(x0, y0, z0, x1, y1, z1);
            shapes[1] = Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
            shapes[2] = Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            shapes[3] = Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
        }
        return switch (state.getValue(FACING)) {
            case EAST -> shapes[1];
            case SOUTH -> shapes[2];
            case WEST -> shapes[3];
            default -> shapes[0];
        };
    }

    public double[] box() {
        return box;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MediaBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!level.isClientSide() || type != ModBlockEntities.MEDIA_BLOCK_ENTITY) {
            return null;
        }
        return (lvl, pos, st, be) -> MediaBlockEntity.clientTick(lvl, pos, st, (MediaBlockEntity) be);
    }
}
