package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Source boundaries supplement, but never replace, the actual client/network ledger rows. */
class NativeCraftingReturnTest {
    private static final Path ROOT = Path.of("src");

    @Test void extendsOnlyTheCapturedNativeCraftingInputReturnRoute() throws Exception {
        String source = Files.readString(ROOT.resolve("main/java/com/bettercontent/betterjournalinventory/SurplusQuickMove.java"));
        for (String guard : new String[] {
                "menu.getClass() != net.minecraft.world.inventory.CraftingMenu.class",
                "menu.getType() != net.minecraft.world.inventory.MenuType.CRAFTING",
                "slotId < 1 || slotId > 9", "player.isCreative() || player.isSpectator()",
                "player.containerMenu != menu", "StorageTransfers.owner(menu) != player",
                "binding.bagId() == null", "PortableStorageAccess.resolve(player, binding).isEmpty()",
                "surplusStart() != 46", "surplusBagStart() != 27",
                "surplusCount() != binding.capacity() - 27", "menu.slots.size()",
                "slot instanceof JournalBagSlot", "binding.equals(bag.binding())", "bag.stillValid(player)"
        }) assertTrue(source.contains(guard), guard);
        String method = source.substring(source.indexOf("private static ItemStack returnCraftingInput"),
                source.indexOf("private static ItemStack move("));
        String original = "StorageTransfers.move(menu, player, live, 10, 46, false)";
        String spill = "StorageTransfers.move(menu, player, live, start, start + count, false)";
        assertTrue(method.indexOf(original) >= 0);
        assertTrue(method.indexOf(spill) > method.indexOf(original));
        assertTrue(method.contains("if (!live.isEmpty())"));
        assertTrue(method.contains("source.mayPickup(player)"));
        assertTrue(method.contains("live.getCount() == original.getCount()"));
        assertTrue(method.contains("source.setByPlayer(ItemStack.EMPTY)"));
        assertTrue(method.contains("source.onTake(player, live)"));
        assertFalse(method.contains("setStackInSlot"));
        assertFalse(method.contains("new Slot"));
    }

    @Test void actualNetworkRowsRequireHiddenDeliveryAndBlockedConservation() throws Exception {
        String fixture = Files.readString(ROOT.resolve("testSupport/java/com/bettercontent/journaltestsupport/JournalContract.java"));
        String manifest = Files.readString(ROOT.resolve("testSupport/resources/journal-contract-manifest.json"));
        for (String id : new String[] {"client.foreign_grid_return", "client.foreign_grid_return_blocked"}) {
            assertTrue(fixture.contains(id));
            assertTrue(manifest.contains(id));
        }
        assertTrue(fixture.contains("action = \"click\""));
        assertTrue(fixture.contains("\"click_type\", \"QUICK_MOVE\""));
        assertTrue(fixture.contains("beforeClient.equals(ledger())"));
        assertTrue(fixture.contains("native grid return missed hidden destination/count/NBT"));
        assertTrue(fixture.contains("blocked native return changed crafting input"));
        assertTrue(fixture.contains("blocked native return moved page"));
        assertFalse(fixture.contains("glfwSetWindowSize"));
        String setup = fixture.substring(fixture.indexOf("void prepareForeignEmi"),
                fixture.indexOf("int foreignEmiDestinationSlot"));
        assertTrue(setup.contains("table.getMenuProvider(p.serverLevel(), foreignCraftingPos)"));
        assertTrue(setup.contains("p.containerMenu.stillValid(p)"));
        assertTrue(setup.contains("original.isAir()"));
        assertTrue(setup.contains("p.canReach(candidate, 0.0)"));
        assertTrue(setup.contains("depth <= 4"));
        assertTrue(setup.contains("support.isFaceSturdy(world, below, net.minecraft.core.Direction.UP)"));
        assertTrue(setup.contains("BlockTags.LEAVES"));
        assertTrue(setup.contains("BlockTags.LOGS"));
        assertTrue(setup.contains("native-crafting-fixture-"));
        assertTrue(setup.contains("no artificial support or relocation"));
        assertFalse(setup.contains("p.teleportTo("));
        assertFalse(setup.contains("ContainerLevelAccess.NULL"));
        assertFalse(setup.contains("slotsChanged("));
        assertFalse(setup.contains("getSlot(0).set("));
        assertTrue(fixture.contains("fixture crafting block restoration mismatch"));
    }
}
