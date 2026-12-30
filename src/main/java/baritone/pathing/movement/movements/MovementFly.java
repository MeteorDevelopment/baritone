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

package baritone.pathing.movement.movements;

import baritone.Baritone;
import baritone.api.IBaritone;
import baritone.api.pathing.movement.MovementStatus;
import baritone.api.utils.BetterBlockPos;
import baritone.api.utils.IPlayerContext;
import baritone.api.utils.input.Input;
import baritone.pathing.movement.CalculationContext;
import baritone.pathing.movement.Movement;
import baritone.pathing.movement.MovementHelper;
import baritone.pathing.movement.MovementState;
import baritone.utils.BlockStateInterface;
import com.google.common.collect.ImmutableSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Movement implementation for creative flight.
 * Supports 3D movement in all directions with collision detection.
 */
public class MovementFly extends Movement {

    private static final double WALK_ONE_BLOCK_COST = 20 / 4.317;

    public MovementFly(IBaritone baritone, BetterBlockPos src, BetterBlockPos dest) {
        super(baritone, src, dest, new BetterBlockPos[0], null);
    }

    @Override
    public void reset() {
        super.reset();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double calculateCost(CalculationContext context) {
        if (!context.creativeFlight && !context.baritone.getPlayerContext().player().getAbilities().mayFly) {
            return COST_INF;
        }
        return cost(context, src.x, src.y, src.z, dest.x, dest.y, dest.z);
    }

    /**
     * Calculate cost for a flight movement with specified destination.
     * Checks for collision using the player's bounding box.
     *
     * @param context  The calculation context
     * @param srcX     Source x
     * @param srcY     Source y
     * @param srcZ     Source z
     * @param destX    Destination x
     * @param destY    Destination y
     * @param destZ    Destination z
     * @return The movement cost, or COST_INF if collision detected
     */
    public static double cost(CalculationContext context, int srcX, int srcY, int srcZ,
                              int destX, int destY, int destZ) {
        // Check if creative flight is enabled
        if (!context.creativeFlight && !context.baritone.getPlayerContext().player().getAbilities().mayFly) {
            return COST_INF;
        }

        // Calculate distance
        double dx = destX - srcX;
        double dy = destY - srcY;
        double dz = destZ - srcZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (distance < 0.001) {
            return 0;
        }

        // Check collision using the player's bounding box
        // Minecraft player dimensions: ~0.6 wide, ~1.8 tall (eyes at ~1.62)
        double playerWidth = 0.6;
        double playerHeight = 1.8;

        // Check the destination block and surrounding area
        // The player's feet position at destination
        int feetY = destY;

        // Check if the block at destination feet position is solid
        BlockState destBlock = context.get(destX, feetY, destZ);
        if (destBlock.getBlock() == Blocks.AIR) {
            // Destination is air, check if there's solid block above (ceiling check)
            BlockState aboveBlock = context.get(destX, feetY + 1, destZ);
            if (aboveBlock.getBlock() != Blocks.AIR && !MovementHelper.canWalkThrough(context.bsi, destX, feetY + 1, destZ)) {
                // There's a ceiling - can't fly here
                return COST_INF;
            }
            // Check if player's body would intersect with blocks
            // Player bounding box: from feetY to feetY + playerHeight
            // Check points across the player width
            for (int checkX = -1; checkX <= 1; checkX++) {
                for (int checkZ = -1; checkZ <= 1; checkZ++) {
                    BlockState checkBlock = context.get(destX + checkX, feetY + 1, destZ + checkZ);
                    if (checkBlock.getBlock() != Blocks.AIR && !MovementHelper.canWalkThrough(context.bsi, destX + checkX, feetY + 1, destZ + checkZ)) {
                        // Collision detected with block above
                        return COST_INF;
                    }
                }
            }
        } else {
            // Destination is not air - check if player can stand there
            if (!MovementHelper.canWalkOn(context.bsi, destX, feetY, destZ, destBlock)) {
                // Can't stand on this block
                return COST_INF;
            }
        }

        // Calculate cost based on Euclidean distance
        double cost = distance * WALK_ONE_BLOCK_COST;

        // Add slight penalty for vertical movement to encourage horizontal travel when possible
        if (Math.abs(dy) > 0) {
            cost += Math.abs(dy) * WALK_ONE_BLOCK_COST * 0.3;
        }

        return cost;
    }

    @Override
    protected Set<BetterBlockPos> calculateValidPositions() {
        return ImmutableSet.of(src, dest);
    }

    @Override
    public MovementState updateState(MovementState state) {
        super.updateState(state);

        // Use the IPlayerContext field from Movement base class (ctx)
        // ctx is of type IPlayerContext, available from the Movement superclass
        if (ctx == null) {
            return state.setStatus(MovementStatus.FAILED);
        }

        // Get player position and destination using IPlayerContext methods
        BlockPos playerFeet = ctx.playerFeet();
        BetterBlockPos destBetter = getDest();

        // Calculate direction vector
        int dx = destBetter.getX() - playerFeet.getX();
        int dy = destBetter.getY() - playerFeet.getY();
        int dz = destBetter.getZ() - playerFeet.getZ();

        // Normalize direction for input
        boolean movingForward = false;
        boolean movingBack = false;
        boolean movingLeft = false;
        boolean movingRight = false;
        boolean jumping = false;
        boolean sneaking = false;

        // Determine movement inputs based on direction
        if (dy > 0) {
            // Ascending - jump
            jumping = true;
            if (dx != 0 || dz != 0) {
                // Moving diagonally while ascending
                if (dx > 0) {
                    movingRight = true;
                } else if (dx < 0) {
                    movingLeft = true;
                }
                if (dz > 0) {
                    movingForward = true;
                } else if (dz < 0) {
                    movingBack = true;
                }
            }
        } else if (dy < 0) {
            // Descending - sneak
            sneaking = true;
            if (dx != 0 || dz != 0) {
                if (dx > 0) {
                    movingRight = true;
                } else if (dx < 0) {
                    movingLeft = true;
                }
                if (dz > 0) {
                    movingForward = true;
                } else if (dz < 0) {
                    movingBack = true;
                }
            }
        } else {
            // Horizontal movement
            if (dx > 0) {
                movingRight = true;
            } else if (dx < 0) {
                movingLeft = true;
            }
            if (dz > 0) {
                movingForward = true;
            } else if (dz < 0) {
                movingBack = true;
            }
        }

        // Set inputs
        state.setInput(Input.MOVE_FORWARD, movingForward);
        state.setInput(Input.MOVE_BACK, movingBack);
        state.setInput(Input.MOVE_LEFT, movingLeft);
        state.setInput(Input.MOVE_RIGHT, movingRight);
        state.setInput(Input.JUMP, jumping);
        state.setInput(Input.SNEAK, sneaking);

        // Check if we've reached the destination
        if (playerFeet.equals(destBetter)) {
            // Release all inputs on success
            state.setInput(Input.MOVE_FORWARD, false);
            state.setInput(Input.MOVE_BACK, false);
            state.setInput(Input.MOVE_LEFT, false);
            state.setInput(Input.MOVE_RIGHT, false);
            state.setInput(Input.JUMP, false);
            state.setInput(Input.SNEAK, false);
            return state.setStatus(MovementStatus.SUCCESS);
        }

        // Check for collision - if we're about to hit something, stop
        if (checkCollision(ctx, playerFeet, destBetter)) {
            // Stop moving in this direction and release all inputs
            state.setInput(Input.MOVE_FORWARD, false);
            state.setInput(Input.MOVE_BACK, false);
            state.setInput(Input.MOVE_LEFT, false);
            state.setInput(Input.MOVE_RIGHT, false);
            state.setInput(Input.JUMP, false);
            state.setInput(Input.SNEAK, false);
            return state;
        }

        // Move towards destination using MovementHelper pattern
        // MovementHelper.moveTowards expects IPlayerContext
        moveTowards(ctx, state, destBetter);

        return state;
    }

    /**
     * Check for collision between player and destination using swept AABB.
     * The player's full bounding box must be checked along the movement segment.
     * Returns true if collision detected (path blocked).
     */
    private boolean checkCollision(IPlayerContext ctx, BlockPos playerFeet, BetterBlockPos dest) {
        // Get player bounding box dimensions
        double playerWidth = 0.6;
        double playerHeight = 1.8;

        // Calculate movement vector
        double dx = dest.getX() - playerFeet.getX();
        double dy = dest.getY() - playerFeet.getY();
        double dz = dest.getZ() - playerFeet.getZ();

        // Normalize to unit vector
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 0.001) {
            return false;
        }
        dx /= length;
        dy /= length;
        dz /= length;

        // Check multiple positions along the path using swept AABB approach
        // Sample at start, 20%, 40%, 60%, 80%, and end positions
        int samplePoints = 6;
        boolean collisionDetected = false;
        for (int i = 1; i < samplePoints; i++) {
            double t = (double) i / (double) (samplePoints - 1);
            if (checkIntermediatePosition(ctx, playerFeet, dx, dy, dz, t, playerWidth, playerHeight)) {
                collisionDetected = true;
            }
        }

        // Also check the destination
        if (checkIntermediatePosition(ctx, playerFeet, dx, dy, dz, 1.0, playerWidth, playerHeight)) {
            collisionDetected = true;
        }

        return collisionDetected;
    }

    /**
     * Check if the player's bounding box at a position along the movement vector collides with any block.
     * Returns true if collision detected (path blocked).
     */
    private boolean checkIntermediatePosition(IPlayerContext ctx, BlockPos start, double dx, double dy, double dz, double t, double playerWidth, double playerHeight) {
        // Calculate position at time t
        int checkX = start.getX() + (int) (dx * t);
        int checkY = start.getY() + (int) (dy * t);
        int checkZ = start.getZ() + (int) (dz * t);

        // Check the player's bounding box at this position
        // Player feet position (lower corner of AABB)
        BlockPos feetPos = new BlockPos(checkX, checkY, checkZ);
        // Use BlockStateInterface to get block state via IPlayerContext methods
        // Alternatively, use the world from ctx
        BlockState feetState = ctx.world().getBlockState(new BlockPos(checkX, checkY, checkZ));
        if (feetState.getBlock() != Blocks.AIR && !MovementHelper.canWalkThrough(ctx, new BetterBlockPos(checkX, checkY, checkZ))) {
            // Collision detected at feet position - player would intersect block below
            return true;
        }

        // Check if eyes position is in a solid block (ceiling check)
        // Eyes are at ~1.62 blocks above feet, we use checkY + 1 as approximation
        BlockPos eyesPos = new BlockPos(checkX, checkY + 1, checkZ);
        BlockState eyesState = ctx.world().getBlockState(new BlockPos(checkX, checkY + 1, checkZ));
        if (eyesState.getBlock() != Blocks.AIR && !MovementHelper.canWalkThrough(ctx, new BetterBlockPos(checkX, checkY + 1, checkZ))) {
            // Ceiling collision - player's head would hit block above
            return true;
        }

        return false;
    }

    @Override
    public boolean safeToCancel() {
        return true;
    }

    @Override
    public boolean calculatedWhileLoaded() {
        return true;
    }

    /**
     * Move the player towards the destination using creative flight controls.
     * Uses MovementHelper.moveTowards pattern for consistency with other movements.
     * MovementHelper.moveTowards expects IPlayerContext, not CalculationContext.
     */
    private void moveTowards(IPlayerContext ctx, MovementState state, BetterBlockPos dest) {
        // Use the existing MovementHelper to calculate rotation and set inputs
        // This follows the same pattern as MovementTraverse, MovementAscend, etc.
        // MovementHelper.moveTowards(IPlayerContext, MovementState, BlockPos)
        MovementHelper.moveTowards(ctx, state, dest);
    }
}