package com.breachpoint.bomb;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The planted charge. Holding use on it defuses it (BombService keeps the clock and the progress). */
public class ChargeBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(3, 0, 4, 13, 5, 12);

    public ChargeBlock(Properties p) { super(p); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            BombService.defuseInteract(sp).ifPresent(msg -> sp.displayClientMessage(Component.literal(msg), true));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
