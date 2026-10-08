package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Fixture ownership guards, not substitutes for the real native API rows. */
class NativeStorageOracleTest {
    private String source() throws Exception {
        return Files.readString(Path.of("src/testSupport/java/com/bettercontent/journaltestsupport/NativeStorageContract.java"));
    }
    @Test void pinnedForgeDirectionsRetainHorizontalGearAndExposeVerticalFullMain() throws Exception {
        String s = source();
        String directions = s.substring(s.indexOf("if (allDirections)"), s.indexOf("ItemStack incoming = new ItemStack(Items.TORCH"));
        assertTrue(directions.contains("facing.getAxis().isHorizontal()"));
        assertTrue(directions.contains("view.getSlots() == 5"));
        assertTrue(directions.contains("view.getSlots() == 9 + facade.capacity()"));
        assertFalse(s.contains("Direction.NORTH"), "main-view fixture calls must use pinned native vertical routing");
        assertTrue(s.contains("Direction.UP"));
    }
    @Test void fullCapacityAssertionsIdentifyDefaultDispatchWithoutGeneralVirtualIndices() throws Exception {
        String s = source();
        assertTrue(s.contains("Inventory.contains missed last native cell"));
        assertTrue(s.contains("Container.hasAnyMatching default dispatch missed last native cell"));
        assertTrue(s.contains("ordinary == (nativeSlots <= 27 ? 9 + nativeSlots - 1 : -1)"));
        assertTrue(s.contains("recipeIndex == (nativeSlots <= 27 ? 9 + nativeSlots - 1 : 1000 + nativeSlots - 1)"));
        assertTrue(s.contains("player.getInventory().getItem(recipeIndex)"));
    }
    @Test void upgradeMetadataDeltaIsPredictedBeforeMutationAndLeavesEveryOtherNbtKeyExact() throws Exception {
        String s = source();
        String predictor = s.substring(s.indexOf("private static ItemStack expectedUpgradeEnvelope"), s.indexOf("private static void replaceExpectedEnvelope"));
        assertTrue(predictor.contains("ListTag predictedIcons = icons.copy()"));
        assertTrue(predictor.contains("ItemHandlerHelper.copyStackWithSize(upgrade, 1).save(new CompoundTag())"));
        assertTrue(predictor.contains("predictedEnvelope.getTag().getCompound(\"renderInfo\").put(\"upgradeItems\", predictedIcons)"));
        assertFalse(predictor.contains("remove("));
        String install = s.substring(s.indexOf("StorageBinding beforeBinding"), s.indexOf("var facade = access(player); int last = facade.capacity() - 1; ItemStack template"));
        assertTrue(install.indexOf("expectedUpgradeEnvelope(envelopeBefore") < install.indexOf("upgrades.insertItem("));
        assertTrue(install.contains("same(envelopeExpected, bag.stack()"));
        assertTrue(install.contains("beforeBinding.equals(PortableStorageAccess.binding(player))"));
        assertTrue(install.contains("upgrades.getSlots() == beforeUpgradeSlots"));
        assertTrue(install.contains("replaceExpectedEnvelope(expectedUpgrade, envelopeBefore, envelopeExpected)"));
    }
    @Test void installedUpgradeAndAllCountRemainderAssertionsRemainExact() throws Exception {
        String s = source();
        assertTrue(s.contains("same(upgradeBefore, upgrades.getStackInSlot(target)"));
        assertTrue(s.contains("validateUpgradeRecord(upgrades.serializeNBT(), target, upgradeBefore, beforeUpgradeSlots)"));
        assertTrue(s.contains("expectedRecord.putInt(\"Slot\", target)"));
        assertTrue(s.contains("items.getCompound(0).equals(expectedRecord)"));
        assertTrue(s.contains("limit - 1"));
        assertTrue(s.contains("simulated native-limit remainder"));
        assertTrue(s.contains("native-limit exact real remainder"));
        assertTrue(s.contains("native upgraded extraction + bounded cursor + remainder"));
        assertTrue(s.contains("Integer.MAX_VALUE"));
        String key = s.substring(s.indexOf("private static void add("), s.indexOf("private static Map<String, Long> ledger("));
        assertTrue(key.contains("JournalContract.key(stack)"));
        assertFalse(key.contains("renderInfo"), "full ledger keys must never globally exempt native metadata");
    }
}
