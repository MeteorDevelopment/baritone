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

import baritone.api.utils.IPlayerContext;
import baritone.api.utils.IPlayerController;
import net.minecraft.SharedConstants;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import org.junit.BeforeClass;
import org.junit.Test;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class BlockPlaceHelperTest {

    private static InteractionResult transformed;

    private static List<String> clicks;

    // a player without a game: never constructed, and it only answers what the helper asks
    private static class HandsOnly extends LocalPlayer {

        private HandsOnly() {
            super(null, null, null, null, null, null, false, null, null);
        }

        @Override
        public ItemStack getItemInHand(InteractionHand hand) {
            return new ItemStack(Items.STONE);
        }

        @Override
        public boolean swing(InteractionHand hand, SwingAnimation animation, boolean sendToSwingingEntity) {
            return clicks.add("swing " + hand);
        }
    }

    @BeforeClass
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Items.STONE.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY); // the game does this when a world loads
        transformed = InteractionResult.SUCCESS.heldItemTransformedTo(new ItemStack(Items.STONE));
    }

    private static List<String> click(InteractionResult onBlock, InteractionResult onItem) throws Exception {
        clicks = new ArrayList<>();
        Field unsafe = Unsafe.class.getDeclaredField("theUnsafe");
        unsafe.setAccessible(true);
        Object player = ((Unsafe) unsafe.get(null)).allocateInstance(HandsOnly.class);
        ClassLoader loader = BlockPlaceHelperTest.class.getClassLoader();
        Object controller = Proxy.newProxyInstance(loader, new Class[]{IPlayerController.class}, (proxy, method, args) -> {
            boolean block = method.getName().equals("processRightClickBlock");
            clicks.add((block ? "block " : "item ") + args[2]);
            return block ? onBlock : onItem;
        });
        IPlayerContext ctx = (IPlayerContext) Proxy.newProxyInstance(loader, new Class[]{IPlayerContext.class}, (proxy, method, args) -> switch (method.getName()) {
            case "player" -> player;
            case "playerController" -> controller;
            default -> null;
        });
        BlockPlaceHelper.rightClick(ctx, null);
        return clicks;
    }

    @Test
    public void failedPlaceEndsTheClick() throws Exception {
        assertEquals(Arrays.asList("block MAIN_HAND"), click(InteractionResult.FAIL, InteractionResult.SUCCESS));
    }

    @Test
    public void everySuccessOnTheBlockEndsTheClick() throws Exception {
        assertEquals(Arrays.asList("block MAIN_HAND", "swing MAIN_HAND"), click(InteractionResult.SUCCESS, InteractionResult.PASS));
        assertEquals(Arrays.asList("block MAIN_HAND", "swing MAIN_HAND"), click(transformed, InteractionResult.PASS));
        assertEquals(Arrays.asList("block MAIN_HAND"), click(InteractionResult.CONSUME, InteractionResult.PASS));
        assertEquals(Arrays.asList("block MAIN_HAND"), click(InteractionResult.SUCCESS_SERVER, InteractionResult.PASS));
    }

    @Test
    public void everySuccessOfTheItemEndsTheClick() throws Exception {
        assertEquals(Arrays.asList("block MAIN_HAND", "item MAIN_HAND", "swing MAIN_HAND"), click(InteractionResult.PASS, transformed));
        assertEquals(Arrays.asList("block MAIN_HAND", "item MAIN_HAND"), click(InteractionResult.PASS, InteractionResult.CONSUME));
    }

    @Test
    public void passGoesOnToTheOtherHand() throws Exception {
        List<String> both = Arrays.asList("block MAIN_HAND", "item MAIN_HAND", "block OFF_HAND", "item OFF_HAND");
        assertEquals(both, click(InteractionResult.PASS, InteractionResult.PASS));
        assertEquals(both, click(InteractionResult.TRY_WITH_EMPTY_HAND, InteractionResult.FAIL));
    }
}
