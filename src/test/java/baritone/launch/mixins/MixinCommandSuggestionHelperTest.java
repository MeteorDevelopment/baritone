package baritone.launch.mixins;

import net.minecraft.client.gui.components.CommandSuggestions;
import org.junit.Test;

import java.lang.reflect.Field;

import static org.junit.Assert.assertEquals;

public class MixinCommandSuggestionHelperTest {

    @Test
    public void currentParseShadowMatchesMinecraftFieldType() throws ReflectiveOperationException {
        Field minecraftField = CommandSuggestions.class.getDeclaredField("currentParse");
        Class<?> mixinClass = Class.forName("baritone.launch.mixins.MixinCommandSuggestionHelper", false,
                getClass().getClassLoader());
        Field shadowField = mixinClass.getDeclaredField("currentParse");

        assertEquals("The Baritone @Shadow descriptor must match Minecraft's currentParse field",
                minecraftField.getType(), shadowField.getType());
    }
}
