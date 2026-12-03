package com.bonsaiorchards;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

public class BonsaiPotBlockEntity extends BlockEntity implements BlockEntityTicker<BonsaiPotBlockEntity> {
    private final NonNullList<ItemStack> inventory = NonNullList.withSize(2, ItemStack.EMPTY); // 0: soil, 1: sapling
    private int growthProgress = 0;
    /** Drops from a finished cycle that did not fit in the container below yet. The pot waits until they are delivered. */
    private final NonNullList<ItemStack> pending = NonNullList.withSize(16, ItemStack.EMPTY);

    public BonsaiPotBlockEntity(BlockPos pos, BlockState state) {
        super(BonsaiOrchardsMod.BONSAI_POT_BE, pos, state);
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, inventory);
        output.putInt("GrowthProgress", growthProgress);
        ContainerHelper.saveAllItems(output.child("Pending"), pending);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        super.loadAdditional(input);
        ContainerHelper.loadAllItems(input, inventory);
        growthProgress = input.getIntOr("GrowthProgress", 0);
        for (int i = 0; i < pending.size(); i++) {
            pending.set(i, ItemStack.EMPTY);
        }
        ContainerHelper.loadAllItems(input.childOrEmpty("Pending"), pending);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    public List<ItemStack> getInventory() {
        return inventory;
    }

    public boolean hasSoil() {
        return !inventory.get(0).isEmpty();
    }

    public boolean hasSapling() {
        return !inventory.get(1).isEmpty();
    }

    public int getGrowthProgress() {
        return growthProgress;
    }

    @Override
    public void tick(Level level, BlockPos pos, BlockState state, BonsaiPotBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // Keep the visible plant in sync with the contents (also fixes pots placed before this update).
        if (level.getGameTime() % 40L == 0L) {
            BlockState wanted = BonsaiPotBlock.stateFor(state, this);
            if (!wanted.equals(state)) {
                level.setBlock(pos, wanted, 3);
            }
        }

        // Output is blocked: keep trying to deliver the stored drops, and do not grow until they are all out.
        if (hasPending()) {
            if (level.getGameTime() % 10L == 0L) {
                flushPending(level, pos);
            }
            return;
        }

        String type = hasSapling() ? typeOf(inventory.get(1).getItem()) : null;
        if (hasSoil() && type != null && BonsaiDrops.accepts(type, inventory.get(0).getItem())) {
            growthProgress++;
            if (growthProgress >= BonsaiDrops.cycleTime(type, inventory.get(0).getItem())) {
                growthProgress = 0;
                harvestAndOutput(level, pos, type);
            }
            setChanged();
        } else {
            if (growthProgress > 0) {
                growthProgress = 0;
                setChanged();
            }
        }
    }

    private boolean hasPending() {
        for (ItemStack stack : pending) {
            if (!stack.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** One growth cycle: every drop entry rolls independently (see BonsaiDrops). Whatever does not fit is stored. */
    private void harvestAndOutput(Level level, BlockPos pos, String type) {
        int slot = 0;
        float chanceMultiplier = BonsaiDrops.soilDropMultiplier(inventory.get(0).getItem());
        for (ItemStack drop : BonsaiDrops.roll(type, level.getRandom(), chanceMultiplier)) {
            if (slot < pending.size()) {
                pending.set(slot++, drop);
            } else {
                dropAbove(level, pos, drop);
            }
        }
        flushPending(level, pos);
        setChanged();
    }

    /**
     * Moves stored drops into the container directly below. If something is left over the pot pauses
     * (see tick). If there is no container below at all, the items are dropped above the pot instead.
     */
    private void flushPending(Level level, BlockPos pos) {
        // Same lookup a hopper uses: a double chest comes back as one combined container.
        Container target = HopperBlockEntity.getContainerAt(level, pos.below());
        for (int i = 0; i < pending.size(); i++) {
            ItemStack stack = pending.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (target == null) {
                dropAbove(level, pos, stack);
                pending.set(i, ItemStack.EMPTY);
            } else {
                ItemStack left = insertInto(target, stack);
                pending.set(i, left);
            }
        }
        if (target != null) {
            target.setChanged();
        }
        setChanged();
    }

    /** Inserts as much of the stack as fits and returns what is left (EMPTY if everything fit). */
    private static ItemStack insertInto(Container target, ItemStack remaining) {
        // First top up matching stacks...
        for (int i = 0; i < target.getContainerSize() && !remaining.isEmpty(); i++) {
            ItemStack inSlot = target.getItem(i);
            if (!inSlot.isEmpty()
                    && ItemStack.isSameItemSameComponents(inSlot, remaining)
                    && inSlot.getCount() < inSlot.getMaxStackSize()
                    && target.canPlaceItem(i, remaining)) {
                int toAdd = Math.min(inSlot.getMaxStackSize() - inSlot.getCount(), remaining.getCount());
                inSlot.grow(toAdd);
                remaining.shrink(toAdd);
            }
        }
        // ...then use empty slots that accept it.
        for (int i = 0; i < target.getContainerSize() && !remaining.isEmpty(); i++) {
            if (target.getItem(i).isEmpty() && target.canPlaceItem(i, remaining)) {
                target.setItem(i, remaining.copy());
                remaining = ItemStack.EMPTY;
            }
        }
        return remaining;
    }

    private static void dropAbove(Level level, BlockPos pos, ItemStack stack) {
        level.addFreshEntity(new ItemEntity(
                level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, stack));
    }

    /** When the pot is broken, give back the soil, the sapling and any output that was waiting. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        Level level = getLevel();
        if (level == null || level.isClientSide()) {
            return;
        }
        for (int i = 0; i < inventory.size(); i++) {
            if (!inventory.get(i).isEmpty()) {
                dropAbove(level, pos, inventory.get(i));
                inventory.set(i, ItemStack.EMPTY);
            }
        }
        for (int i = 0; i < pending.size(); i++) {
            if (!pending.get(i).isEmpty()) {
                dropAbove(level, pos, pending.get(i));
                pending.set(i, ItemStack.EMPTY);
            }
        }
    }

    /** Finds which tree type a sapling item belongs to (null if it is not one of ours). */
    static String typeOf(Item saplingItem) {
        for (Map.Entry<String, Item> entry : BonsaiOrchardsMod.SAPLINGS.entrySet()) {
            if (entry.getValue() == saplingItem) {
                return entry.getKey();
            }
        }
        return BonsaiDrops.vanillaTypeOf(saplingItem);
    }
}
