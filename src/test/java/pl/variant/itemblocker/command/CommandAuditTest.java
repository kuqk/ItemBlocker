package pl.variant.itemblocker.command;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import pl.variant.itemblocker.rule.Action;
import pl.variant.itemblocker.rule.ItemFilter;
import pl.variant.itemblocker.rule.ItemPattern;
import pl.variant.itemblocker.rule.ItemRule;
import pl.variant.itemblocker.rule.WorldScope;
import pl.variant.itemblocker.testing.PluginTest;
import pl.variant.itemblocker.testing.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regression cases discovered during the project audit. */
class CommandAuditTest extends PluginTest {

    @Test
    void invalidScanScopesNeverStartOrMoveItems() {
        block(Material.TNT, Action.PICKUP);
        ItemStack original = new ItemStack(Material.TNT, 7);
        player.getInventory().setItem(0, original.clone());
        for (String request : List.of("players remove world:nonexistent", "players confiscate radius:abc",
                "containers remove world:world radius:1", "containers confiscate radius:abc world:world")) {
            List<String> output = console("ib scan " + request);
            assertTrue(output.stream().anyMatch(line -> line.contains("Unknown option") || line.contains("Usage:")), output.toString());
        }
        server.getScheduler().performTicks(2);
        assertEquals(original, player.getInventory().getItem(0));
        assertTrue(plugin.confiscated().owners().isEmpty());
    }

    @Test
    void malformedOptionsDoNotCreateBroaderRules() {
        for (String request : List.of("block stick actions:all,unknown", "block stick worlds:,", "block stick worlds:world,",
                "filter add bad type:stick data:=17", "filter add bad type:stick data:rpg:id=",
                "filter add bad type:stick name:\"Long Name actions:pickup", "filter add bad name:Ruby\"")) {
            console("ib " + request);
            assertTrue(plugin.rules().rules().defaultPreset().items().isEmpty(), request);
            assertTrue(plugin.rules().rules().defaultPreset().filters().isEmpty(), request);
        }
    }

    @Test
    void differentActionsInDifferentWorldsRequireSeparatePresets() {
        console("ib block tnt actions:place worlds:world");
        List<String> response = console("ib block tnt actions:drop worlds:world_nether");
        assertTrue(response.get(0).contains("separate preset"), response.toString());
        assertEquals(new ItemRule(Set.of(Action.PLACE), WorldScope.of(List.of("world"))),
                plugin.rules().rules().defaultPreset().item(Material.TNT).orElseThrow());
    }

    @Test
    void showUsesTheIntersectionWithPresetWorlds() {
        console("ib preset edit default worlds arena");
        assertTrue(console("ib block tnt actions:place").get(0).endsWith("in arena."));
        assertTrue(console("ib show tnt").get(1).endsWith("in arena"));
        assertTrue(console("ib list items").get(1).endsWith("in arena"));
        console("ib edit tnt worlds:arena,lobby");
        assertTrue(console("ib show tnt").get(1).endsWith("in arena"));
        console("ib edit tnt worlds:lobby");
        assertTrue(console("ib show tnt").get(1).endsWith("in none"));
    }

    @Test
    void blockBypassNoneRevokesAnExistingRuleExemption() {
        console("ib block tnt actions:place bypass:vip.tnt");
        assertEquals("vip.tnt", plugin.rules().rules().defaultPreset().item(Material.TNT)
                .orElseThrow().bypassPermission());

        console("ib block tnt actions:place bypass:none");

        assertNull(plugin.rules().rules().defaultPreset().item(Material.TNT)
                .orElseThrow().bypassPermission(), "The documented bypass:none option must revoke the permission");
    }

    @Test
    void addingActionsPreservesAnOmittedBypassAndAllowsExplicitReplacement() {
        console("ib block tnt actions:place bypass:vip.tnt");

        console("ib block tnt actions:crafting");

        ItemRule merged = plugin.rules().rules().defaultPreset().item(Material.TNT).orElseThrow();
        assertEquals(Set.of(Action.PLACE, Action.CRAFTING), merged.actions());
        assertEquals("vip.tnt", merged.bypassPermission());

        console("ib block tnt actions:drop bypass:staff.tnt");

        assertEquals("staff.tnt", plugin.rules().rules().defaultPreset().item(Material.TNT)
                .orElseThrow().bypassPermission());
    }

    @Test
    void handInsideAQuotedFilterNameIsTextRatherThanTheHandFlag() {
        List<String> output = console("ib filter add kings name:\"Sword hand of Kings\" actions:use");

        assertTrue(plugin.rules().rules().defaultPreset().filter("kings").isPresent(), output.toString());
        assertEquals("Sword hand of Kings", plugin.rules().rules().defaultPreset().filter("kings")
                .orElseThrow().filter().name());
    }

    @Test
    void standaloneHandAfterQuotedValuesStillCopiesTheHeldType() {
        player.setOp(true);
        player.getInventory().setItemInMainHand(new ItemStack(Material.STONE));

        server.dispatchCommand(player,
                "ib filter add kings name:\"Sword hand of Kings\" lore:\"hand made\" HAND actions:use");

        ItemFilter filter = plugin.rules().rules().defaultPreset().filter("kings")
                .orElseThrow(() -> new AssertionError(messages().toString())).filter();
        assertEquals(Material.STONE, filter.type());
        assertEquals("Sword hand of Kings", filter.name());
        assertEquals("hand made", filter.lore());
    }

    @Test
    void showReportsARestrictionIntroducedByAnItemGroup() {
        updateDefault(preset -> preset.withGroup(ItemPattern.parse("*_sword").orElseThrow(),
                ItemRule.blockEverything()));

        List<String> output = console("ib show diamond_sword");

        assertFalse(output.stream().anyMatch(line -> line.contains("No preset blocks")), output.toString());
        assertTrue(output.stream().anyMatch(line -> line.contains("default")), output.toString());
    }

    @Test
    void showKeepsGroupRulesWithDifferentWorldsSeparate() {
        updateDefault(preset -> preset
                .withGroup(ItemPattern.parse("*_sword").orElseThrow(),
                        new ItemRule(Set.of(Action.USE), WorldScope.of(List.of("arena"))))
                .withGroup(ItemPattern.parse("diamond_*").orElseThrow(),
                        new ItemRule(Set.of(Action.DROP), WorldScope.of(List.of("spawn")))));

        List<String> output = console("ib show diamond_sword");

        assertTrue(output.stream().anyMatch(line -> line.contains("use") && line.contains("arena")), output.toString());
        assertTrue(output.stream().anyMatch(line -> line.contains("drop") && line.contains("spawn")), output.toString());
        assertFalse(output.stream().anyMatch(line -> line.contains("No preset blocks")), output.toString());
    }

    @Test
    void showDoesNotReportGroupRestrictionsForAnAllowedItem() {
        updateDefault(preset -> preset.withGroup(ItemPattern.parse("*_sword").orElseThrow(),
                ItemRule.blockEverything()).withAllowed(Material.DIAMOND_SWORD));

        List<String> output = console("ib show diamond_sword");

        assertTrue(output.stream().anyMatch(line -> line.contains("No preset blocks")), output.toString());
    }

    private List<String> console(String command) {
        while (server.getConsoleSender().nextMessage() != null) {
            // Clear messages from earlier steps.
        }
        server.dispatchCommand(server.getConsoleSender(), command);
        List<String> output = new ArrayList<>();
        for (String line = server.getConsoleSender().nextMessage(); line != null;
             line = server.getConsoleSender().nextMessage()) {
            output.add(Text.plain(line));
        }
        return output;
    }
}
