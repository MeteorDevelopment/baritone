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

package baritone.api;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.Locale;

import static org.junit.Assert.assertSame;

public class SettingNamesTest {

    private static Locale systemLocale;

    @BeforeClass
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        systemLocale = Locale.getDefault();
    }

    @After
    public void restore() {
        Locale.setDefault(systemLocale);
    }

    @Test
    public void everySettingIsFoundInTurkish() {
        // where I becomes a dotless i
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        Settings settings = new Settings();
        for (Settings.Setting<?> setting : settings.allSettings) {
            assertSame(setting.getName(), setting, settings.byLowerName.get(setting.getName().toLowerCase(Locale.US)));
        }
    }
}
