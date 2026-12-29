/*
 * This file is part of Baritone.
 *
 * Baritone is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package baritone.pathing.movement;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MovementHelperFluidTest {

    @BeforeClass
    public static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    public void recognizesSourceAndFlowingWater() {
        BlockState source = Blocks.WATER.defaultBlockState();
        BlockState flowing = source.setValue(LiquidBlock.LEVEL, 1);

        assertTrue(source.getFluidState().isSource());
        assertFalse(flowing.getFluidState().isSource());
        assertTrue(MovementHelper.isWater(source));
        assertTrue(MovementHelper.isWater(flowing));
        assertFalse(MovementHelper.isWater(Blocks.LAVA.defaultBlockState()));
    }

    @Test
    public void recognizesSourceAndFlowingLava() {
        BlockState source = Blocks.LAVA.defaultBlockState();
        BlockState flowing = source.setValue(LiquidBlock.LEVEL, 1);

        assertTrue(source.getFluidState().isSource());
        assertFalse(flowing.getFluidState().isSource());
        assertTrue(MovementHelper.isLava(source));
        assertTrue(MovementHelper.isLava(flowing));
        assertFalse(MovementHelper.isLava(Blocks.WATER.defaultBlockState()));
    }
}
