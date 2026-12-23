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

package baritone.pathing.movement;

import baritone.pathing.precompute.Ternary;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HarmfulPlantsTest {

    @BeforeClass
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    public void witherRoseIsNotWalkedThrough() {
        assertEquals(Ternary.NO, MovementHelper.canWalkThroughBlockState(Blocks.WITHER_ROSE.defaultBlockState()));
        assertEquals(Ternary.NO, MovementHelper.fullyPassableBlockState(Blocks.WITHER_ROSE.defaultBlockState()));
    }

    @Test
    public void witherRoseIsAvoided() {
        assertTrue(MovementHelper.avoidWalkingInto(Blocks.WITHER_ROSE.defaultBlockState()));
        assertFalse(MovementHelper.avoidWalkingInto(Blocks.POPPY.defaultBlockState()));
    }
}
