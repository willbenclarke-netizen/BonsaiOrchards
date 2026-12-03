package com.bonsaiorchards;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The bonsai pot. Right-click with soil (dirt, sand, gravel, clay) first, then with a sapling.
 * Once both are in, the pot produces that sapling's resource every MAX_GROWTH ticks.
 * Empty hand: takes the sapling back out first, then the soil.
 */
public class BonsaiPotBlock extends BaseEntityBlock {
    public static final BooleanProperty HAS_SOIL = BooleanProperty.create("has_soil");
    public static final BooleanProperty HAS_SAPLING = BooleanProperty.create("has_sapling");
    /** Which plant is shown in the pot (0-27, see BonsaiDrops.treeIndex). */
    public static final IntegerProperty TREE = IntegerProperty.create("tree", 0, 28);

    // 12 x 7 x 12 pixels, matching the pot model (2..14, 0..7, 2..14)
    private static final VoxelShape SHAPE = Shapes.box(0.125, 0.0, 0.125, 0.875, 0.4375, 0.875);

    public BonsaiPotBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HAS_SOIL, false).setValue(HAS_SAPLING, false).setValue(TREE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HAS_SOIL, HAS_SAPLING, TREE);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BonsaiPotBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof BonsaiPotBlockEntity potBe) {
            ItemStack heldItem = player.getMainHandItem();
            var inv = potBe.getInventory();

            if (inv.get(0).isEmpty() && isSoilItem(heldItem)) {
                inv.set(0, heldItem.split(1));
                changed(level, pos, state, potBe);
                return InteractionResult.SUCCESS;
            } else if (!inv.get(0).isEmpty() && inv.get(1).isEmpty() && isSaplingItem(heldItem)) {
                String type = BonsaiPotBlockEntity.typeOf(heldItem.getItem());
                if (type != null && !BonsaiDrops.accepts(type, inv.get(0).getItem())) {
                    player.sendSystemMessage(Component.literal("This tree can't grow in that soil."));
                    return InteractionResult.SUCCESS;
                }
                inv.set(1, heldItem.split(1));
                changed(level, pos, state, potBe);
                return InteractionResult.SUCCESS;
            } else if (heldItem.isEmpty()) {
                if (!inv.get(1).isEmpty()) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, inv.get(1).copy());
                    inv.set(1, ItemStack.EMPTY);
                    changed(level, pos, state, potBe);
                    return InteractionResult.SUCCESS;
                } else if (!inv.get(0).isEmpty()) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, inv.get(0).copy());
                    inv.set(0, ItemStack.EMPTY);
                    changed(level, pos, state, potBe);
                    return InteractionResult.SUCCESS;
                }
            }
        }

        return InteractionResult.PASS;
    }

    /** Save the pot and update the visible block state to match what is inside it. */
    private static void changed(Level level, BlockPos pos, BlockState state, BonsaiPotBlockEntity potBe) {
        potBe.setChanged();
        level.setBlock(pos, stateFor(state, potBe), 3);
    }

    /** The block state that matches what is currently inside the pot. */
    public static BlockState stateFor(BlockState state, BonsaiPotBlockEntity potBe) {
        int tree = potBe.hasSapling() ? BonsaiDrops.treeIndex(potBe.getInventory().get(1).getItem()) : 0;
        return state
                .setValue(HAS_SOIL, potBe.hasSoil())
                .setValue(HAS_SAPLING, potBe.hasSapling())
                .setValue(TREE, tree);
    }

    private boolean isSoilItem(ItemStack stack) {
        return BonsaiDrops.isSoil(stack.getItem());
    }

    private boolean isSaplingItem(ItemStack stack) {
        return BonsaiOrchardsMod.SAPLINGS.containsValue(stack.getItem())
                || BonsaiDrops.vanillaTypeOf(stack.getItem()) != null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return BaseEntityBlock.createTickerHelper(type, BonsaiOrchardsMod.BONSAI_POT_BE,
                (level1, pos, state1, blockEntity) -> blockEntity.tick(level1, pos, state1, blockEntity));
    }
}
