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

package baritone.cache;

import baritone.utils.pathing.PathingBlockType;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class CachedChunkBottomTest {

    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;

    private static DimensionType overworld;

    @BeforeClass
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        overworld = new DimensionType(false, true, false, false, 1.0, MIN_Y, HEIGHT, HEIGHT, HolderSet.empty(), 0.0F,
                new DimensionType.MonsterSettings(UniformInt.of(0, 7), 0), DimensionType.Skybox.OVERWORLD, CardinalLighting.Type.DEFAULT,
                EnvironmentAttributeMap.EMPTY, HolderSet.empty(), Optional.empty());
    }

    // solid up to y=70 with a chest inside, y in here is the real one
    private static CachedChunk chunk(BlockPos chest) {
        BitSet data = new BitSet(CachedChunk.size(HEIGHT));
        boolean[] solid = PathingBlockType.SOLID.getBits();
        for (int y = MIN_Y; y <= 70; y++) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    int index = CachedChunk.getPositionIndex(x, y - MIN_Y, z);
                    data.set(index, solid[0]);
                    data.set(index + 1, solid[1]);
                }
            }
        }
        BlockState[] overview = new BlockState[256];
        Arrays.fill(overview, Blocks.GRASS_BLOCK.defaultBlockState());
        Map<String, List<BlockPos>> special = Collections.singletonMap("chest", Collections.singletonList(chest));
        return new CachedChunk(0, 0, MIN_Y, HEIGHT, data, overview, special, 0);
    }

    private static Block at(CachedChunk chunk, int x, int y, int z) {
        return chunk.getBlock(x, y - MIN_Y, z, overworld, Level.OVERWORLD).getBlock(); // what CachedRegion does
    }

    @Test
    public void specialBlockIsWhereItWas() {
        CachedChunk chunk = chunk(new BlockPos(3, 20, 5));
        assertSame(Blocks.CHEST, at(chunk, 3, 20, 5));
        assertSame(Blocks.STONE, at(chunk, 3, 20 + MIN_Y, 5));
        // the list for finding and saving them keeps the real y
        assertEquals(new BlockPos(3, 20, 5), chunk.getAbsoluteBlocks("chest").get(0));
    }

    @Test
    public void bottomLayersCostMore() {
        CachedChunk chunk = chunk(new BlockPos(3, 20, 5));
        assertSame(Blocks.OBSIDIAN, at(chunk, 0, -64, 0));
        assertSame(Blocks.OBSIDIAN, at(chunk, 0, -60, 0));
        assertSame(Blocks.STONE, at(chunk, 0, -59, 0));
        assertSame(Blocks.GRASS_BLOCK, at(chunk, 0, 70, 0));
    }
}
