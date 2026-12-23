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

package baritone.process;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ElytraLandingBlockTest {

    private static final BlockPos SPOT = new BlockPos(0, 64, 0);

    @BeforeClass
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    // flat ground with one other block in it
    private static boolean nearLava(Block ground, BlockPos otherPos, Block other) {
        return ElytraProcess.isDeltaFloorNearLava(new BlockGetter() {
            @Override
            public BlockEntity getBlockEntity(BlockPos pos) {
                return null;
            }

            @Override
            public BlockState getBlockState(BlockPos pos) {
                if (pos.equals(otherPos)) {
                    return other.defaultBlockState();
                }
                return (pos.getY() <= SPOT.getY() ? ground : Blocks.AIR).defaultBlockState();
            }

            @Override
            public FluidState getFluidState(BlockPos pos) {
                return getBlockState(pos).getFluidState();
            }

            @Override
            public int getHeight() {
                return 128;
            }

            @Override
            public int getMinY() {
                return 0;
            }
        }, SPOT);
    }

    @Test
    public void landsInNetherForestsAndOnSnow() {
        for (Block block : new Block[]{Blocks.CRIMSON_NYLIUM, Blocks.WARPED_NYLIUM, Blocks.SNOW_BLOCK}) {
            assertTrue(block.toString(), ElytraProcess.isSafeBlock(block));
        }
    }

    @Test
    public void deltaFloorIsNotSafeEverywhere() {
        for (Block block : new Block[]{Blocks.BASALT, Blocks.BLACKSTONE}) {
            assertFalse(block.toString(), ElytraProcess.isSafeBlock(block));
            assertTrue(block.toString(), ElytraProcess.isDeltaFloor(block));
        }
    }

    @Test
    public void staysAwayFromMagma() {
        assertFalse(ElytraProcess.isSafeBlock(Blocks.MAGMA_BLOCK));
        assertFalse(ElytraProcess.isDeltaFloor(Blocks.MAGMA_BLOCK));
    }

    @Test
    public void looksForLavaThreeBlocksAround() {
        assertFalse(nearLava(Blocks.BASALT, SPOT, Blocks.BASALT));
        assertTrue(nearLava(Blocks.BASALT, SPOT.offset(3, 0, 0), Blocks.LAVA));
        assertTrue(nearLava(Blocks.BLACKSTONE, SPOT.offset(-3, 1, 3), Blocks.LAVA));
        assertTrue(nearLava(Blocks.BASALT, SPOT.offset(0, -1, -2), Blocks.LAVA));
        assertFalse(nearLava(Blocks.BASALT, SPOT.offset(4, 0, 0), Blocks.LAVA));
        assertFalse(nearLava(Blocks.BASALT, SPOT.offset(0, -2, 0), Blocks.LAVA));
    }

    @Test
    public void onlyForDeltaFloor() {
        assertFalse(nearLava(Blocks.NETHERRACK, SPOT.offset(2, 0, 0), Blocks.LAVA));
        assertFalse(nearLava(Blocks.NETHERRACK, SPOT.offset(2, 0, 0), Blocks.BASALT)); // not one we land on
    }
}
