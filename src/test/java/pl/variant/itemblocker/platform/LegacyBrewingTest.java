package pl.variant.itemblocker.platform;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LegacyBrewingTest {

    @Test
    void distinguishesRecipesForDifferentBottlesInTheSameStand() {
        assertEquals("STRENGTH", LegacyBrewing.recipe("AWKWARD", Material.BLAZE_POWDER, false, false));
        assertEquals("MUNDANE", LegacyBrewing.recipe("WATER", Material.BLAZE_POWDER, false, false));
        assertNull(LegacyBrewing.recipe("SPEED", Material.BLAZE_POWDER, false, false));
        assertEquals("INSTANT_DAMAGE", LegacyBrewing.recipe("POISON", Material.FERMENTED_SPIDER_EYE, false, true));
        assertNull(LegacyBrewing.recipe("STRENGTH", Material.GLOWSTONE_DUST, true, false));
    }
}
