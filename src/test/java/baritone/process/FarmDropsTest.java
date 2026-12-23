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

import baritone.api.utils.BetterBlockPos;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FarmDropsTest {

    @BeforeClass
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static BlockPos feetOnDropOn(Block block) {
        double top = block.defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y);
        return FarmProcess.feetAtDrop(new Vec3(0.5, 64 + top, 0.5));
    }

    @Test
    public void standsOnTopOfTheBlockUnderADrop() {
        BlockPos above = new BetterBlockPos(0, 65, 0);
        assertEquals(above, feetOnDropOn(Blocks.DIRT));
        assertEquals(above, feetOnDropOn(Blocks.FARMLAND));
        assertEquals(above, feetOnDropOn(Blocks.SOUL_SAND));
        assertEquals(new BetterBlockPos(0, 64, 0), feetOnDropOn(Blocks.STONE_SLAB));
    }

    @Test
    public void leavesDropsOutsideTheRange() {
        BlockPos center = new BlockPos(100, 64, 100);
        assertTrue(FarmProcess.isDropInRange(new BlockPos(110, 64, 100), center, 10));
        assertTrue(FarmProcess.isDropInRange(new BlockPos(111, 64, 100), center, 10)); // off the edge of the last crop
        assertTrue(FarmProcess.isDropInRange(new BlockPos(109, 50, 100), center, 10)); // fell down
        assertFalse(FarmProcess.isDropInRange(new BlockPos(113, 64, 100), center, 10));
        assertTrue(FarmProcess.isDropInRange(new BlockPos(500, 64, 100), center, 0)); // no range given
    }
}
