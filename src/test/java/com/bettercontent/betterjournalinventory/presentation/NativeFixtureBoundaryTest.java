package com.bettercontent.betterjournalinventory.presentation;

import org.junit.jupiter.api.Test;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

/** Structural supplement only; never substitutes for a live client/packet/accounting gate. */
class NativeFixtureBoundaryTest {
    private String source(String name)throws Exception{return Files.readString(Path.of("src/testSupport/java/com/bettercontent/nativeinventorytestsupport/"+name+".java"));}
    @Test void normalClientActionsDoNotRepairOrResendMenus()throws Exception{
        String s=source("NativeClient");assertTrue(s.contains("handleInventoryMouseClick"));assertTrue(s.contains("handlePlaceRecipe"));assertTrue(s.contains("EmiRecipeFiller.performFill"));assertTrue(s.contains("KeyMapping.click"));
        for(String forbidden:new String[]{"setScreen(","broadcastFullState","broadcastChanges","setCarried(",".clicked(","guiScale","glfw","JournalMenu","StorageNetwork"})assertFalse(s.contains(forbidden),forbidden);
    }
    @Test void independentServerLedgerExcludesRecipePreviewAndRequiresStoredOutput()throws Exception{
        String s=source("NativeContract");assertTrue(s.contains("!(slot instanceof ResultSlot)"));assertTrue(s.contains("expected.equals(ledger())"));assertTrue(s.contains("stored(output)-outputBefore"));assertTrue(s.contains("aborted after prerequisite failure"));assertTrue(s.contains("originalCurios"));
        assertFalse(s.contains("broadcastFullState"));assertFalse(s.contains("setCarried("));assertFalse(s.contains(".clicked("));
    }
    @Test void persistenceVerifyNeverSeedsOrRepairsNativeStorage()throws Exception{
        String s=source("NativeCheckpoint");String verify=s.substring(s.indexOf("read-only verify requires"),s.indexOf("passed=true;"));
        for(String forbidden:new String[]{"seed(","setStackInSlot(","insertItem(","saveAll(","setContentsUuid(","broadcastFullState"})assertFalse(verify.contains(forbidden),forbidden);
        assertTrue(s.contains("CREATE_NEW"));assertTrue(s.contains("main.getSlots()==36"));assertTrue(s.contains("rootBefore.equals(existingContents"));assertTrue(s.contains("Integer.MAX_VALUE"));assertTrue(s.contains("full_nbt"));
    }
    @Test void baselineRecipesAreExplicitAndPreconditionEvidenceIsRecorded()throws Exception{
        String s=source("NativeContract");assertTrue(s.contains("minecraft:oak_planks"));assertTrue(s.contains("minecraft:honey_block"));assertFalse(s.contains("getAllRecipesFor"));assertTrue(s.contains("-seed.json"));assertTrue(s.contains("recipe.matches(grid,p.level())"));assertTrue(s.contains("recipe_class"));assertTrue(s.contains("assembled"));
    }
    @Test void queuedNativeResultIsObservedOnBoundedOrdinaryTicksWithoutForcingIt()throws Exception{
        String s=source("NativeContract");String await=s.substring(s.indexOf("void awaitSeedResult()"),s.indexOf("void fill("));
        assertTrue(s.contains("if(pendingSeedAction!=null){awaitSeedResult();return;}"));assertTrue(await.contains("elapsed<=20"));assertTrue(await.contains("if(actual.isEmpty())return;"));assertTrue(await.contains("ItemStack.isSameItemSameTags(actual,output)"));assertTrue(await.contains("actual.getCount()==output.getCount()"));assertTrue(await.contains("-seed-readiness.json"));
        for(String forbidden:new String[]{"setItem(",".set(","slotChangedCraftingGrid","queueSlotUpdate","broadcast", ".clicked(","FastBenchUtil"})assertFalse(await.contains(forbidden),forbidden);
    }
    @Test void nativeScreenIsOpenedAndAcknowledgedBeforeGridSeeding()throws Exception{
        String s=source("NativeContract");String prepare=s.substring(s.indexOf("void prepare()"),s.indexOf("void advance("));String advance=s.substring(s.indexOf("void advance("),s.indexOf("void send("));
        assertFalse(prepare.contains("seed(recipe,3)"));assertTrue(prepare.contains("send(table?\"snapshot\":\"open\",null)"));assertTrue(advance.contains("seed(recipe,3)"));assertTrue(advance.contains("pendingSeedAction=\"click\""));
    }
    @Test void emptySnapshotUsesWireSemanticsButNonemptyNbtIsRetained()throws Exception{
        String s=source("NativeSupport");assertTrue(s.contains("item.isEmpty()?\"minecraft:air\""));assertTrue(s.contains("item.isEmpty()?0:item.getCount()"));assertTrue(s.contains("item.isEmpty()||item.getTag()==null?\"\":canonical(item.getTag())"));assertTrue(s.contains("canonical(copy.save(new CompoundTag()))"));
    }
    @Test void fixtureBarriersRespectNormalServerCommandSpamBudget()throws Exception{
        String s=source("NativeContract");assertTrue(s.contains("barrierDue=ticks+20"));assertTrue(s.contains("ticks>=barrierDue"));
        for(String forbidden:new String[]{"setPermissionLevel","getOps()","chatSpamTickCount","setSpam","op("})assertFalse(s.contains(forbidden),forbidden);
    }
    @Test void disposablePlayerCombatIsolationRetainsSurvivalAndRestoresProtection()throws Exception{
        String s=source("NativeContract");assertTrue(s.contains("originalInvulnerable=p.isInvulnerable()"));assertTrue(s.contains("p.setInvulnerable(true)"));assertTrue(s.contains("!p.getAbilities().instabuild"));assertTrue(s.contains("p.isAlive()"));assertTrue(s.contains("getPlayer(p.getUUID())==p"));assertTrue(s.contains("finally{p.setInvulnerable(originalInvulnerable);p.setGameMode(originalMode);}"));assertTrue(s.contains("fixture-player-isolation.json"));assertFalse(s.contains("GameType.CREATIVE"));
    }
    @Test void nativeInboundObserversCannotCancelOrReplacePackets()throws Exception{
        for(String name:new String[]{"NativeClientPacketMixin"}){
            String s=Files.readString(Path.of("src/testSupport/java/com/bettercontent/nativeinventorytestsupport/diagnostics/"+name+".java"));assertTrue(s.contains("observePacket"));assertFalse(s.contains("cancellable=true"));assertFalse(s.contains(".cancel("));assertFalse(s.contains(".send("));
        }
    }
}
