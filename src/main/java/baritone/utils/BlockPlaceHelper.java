/*
 * This file is part of Baritone.
 *
 * Baritone is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Baritone is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Baritone.  If not, see <https://www.gnu.org/licenses/>.
 */

package baritone.utils;

import baritone.Baritone;
import baritone.api.utils.IPlayerContext;
import baritone.api.utils.Rotation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class BlockPlaceHelper {
    // base ticks between places caused by tick logic
    private static final int BASE_PLACE_DELAY = 1;

    private final IPlayerContext ctx;
    private int rightClickTimer;

    BlockPlaceHelper(IPlayerContext playerContext) {
        this.ctx = playerContext;
    }

    public void tick(boolean rightClickRequested) {
        if (rightClickTimer > 0) {
            rightClickTimer--;
            return;
        }
        HitResult mouseOver = ctx.objectMouseOver();
        if (!rightClickRequested || ctx.player().isHandsBusy() || mouseOver == null || mouseOver.getType() != HitResult.Type.BLOCK) {
            return;
        }
        rightClickTimer = Baritone.settings().rightClickSpeed.value - BASE_PLACE_DELAY;
        // mc reads the angles from the player, and with free look those aren't the ones mouseOver was found with
        Rotation rotation = ctx.playerRotations();
        Rotation prevRotation = new Rotation(ctx.player().getYRot(), ctx.player().getXRot());
        ctx.player().setYRot(rotation.getYaw());
        ctx.player().setXRot(rotation.getPitch());
        try {
            rightClick(ctx, (BlockHitResult) mouseOver);
        } finally {
            ctx.player().setYRot(prevRotation.getYaw());
            ctx.player().setXRot(prevRotation.getPitch());
        }
    }

    // same as Minecraft.startUseItem: any success ends the click, and so does a failed use on the block
    // only a pass is allowed to go on to the item itself and then to the other hand
    static void rightClick(IPlayerContext ctx, BlockHitResult target) {
        for (InteractionHand hand : InteractionHand.values()) {
            SwingAnimation animation = ctx.player().getItemInHand(hand).getInteractAnimation(); // the item can be gone after the click
            InteractionResult onBlock = ctx.playerController().processRightClickBlock(ctx.player(), ctx.world(), hand, target);
            if (onBlock instanceof InteractionResult.Success success) {
                swing(ctx, hand, success, animation);
                return;
            }
            if (onBlock instanceof InteractionResult.Fail) {
                return;
            }
            if (!ctx.player().getItemInHand(hand).isEmpty() && ctx.playerController().processRightClick(ctx.player(), ctx.world(), hand) instanceof InteractionResult.Success success) {
                swing(ctx, hand, success, animation);
                return;
            }
        }
    }

    private static void swing(IPlayerContext ctx, InteractionHand hand, InteractionResult.Success success, SwingAnimation animation) {
        if (success.swingSource() == InteractionResult.SwingSource.PREDICTED) {
            ctx.player().swing(hand, animation, false);
        }
    }
}
