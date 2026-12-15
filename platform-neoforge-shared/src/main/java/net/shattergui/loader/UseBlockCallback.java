package net.shattergui.loader;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

public interface UseBlockCallback {
    Listeners<UseBlockCallback> EVENT = new Listeners<>();

    InteractionResult interact(Player player, Level level, InteractionHand hand, BlockHitResult hit);
}
