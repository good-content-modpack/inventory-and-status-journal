package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

/** Public action-entry ownership guards; actual EMI fills still require the client fixture. */
class EmiIntentApiTest {
    private static String source() throws Exception {
        return Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/JournalEmiPlugin.java"));
    }
    @Test
    void registeredHandlerCapturesIntentOnlyAtOfficialCraftActionThenDelegatesDefault() throws Exception {
        String s=source();
        assertTrue(s.contains("registry.addRecipeHandler(JournalMenus.JOURNAL, new JournalRecipeHandler())"));
        assertTrue(s.contains("implements StandardRecipeHandler<JournalMenu>"));
        int start=s.indexOf("public boolean craft(EmiRecipe recipe, EmiCraftContext<JournalMenu> context)");
        assertTrue(start>=0);
        String craft=s.substring(start,s.indexOf("public boolean supportsRecipe",start));
        assertTrue(craft.contains("!supportsRecipe(recipe) || !canCraft(recipe, context)"));
        assertFalse(craft.contains("context.getAmount()"), "amount/destination policy belongs to EMI's default fill algorithm");
        assertTrue(craft.contains("context.getScreen() instanceof JournalInventoryScreen journal"));
        assertTrue(craft.contains("player.containerMenu != context.getScreenHandler()"));
        assertTrue(craft.indexOf("context.getScreenHandler()") < craft.indexOf("journal.noteStorageIntent()"));
        assertTrue(craft.indexOf("journal.noteStorageIntent()") < craft.indexOf("StandardRecipeHandler.super.craft(recipe, context)"));
        assertEquals(1,s.split(Pattern.quote("journal.noteStorageIntent();"),-1).length-1);
        assertFalse(s.substring(0,start).contains("noteStorageIntent"));
        assertFalse(s.substring(s.indexOf("public boolean supportsRecipe",start)).contains("noteStorageIntent"));
    }
    @Test
    void rejectedOrThrowingDefaultFillDoesNotLeaveAnIntentAndRecipeScreenContextIsUsed() throws Exception {
        String s=source();
        assertTrue(s.contains("boolean filled = false"));
        assertTrue(s.contains("filled = StandardRecipeHandler.super.craft(recipe, context)"));
        assertTrue(s.contains("finally {"));
        assertTrue(s.contains("if (!filled) journal.clearStorageIntent()"));
        assertFalse(s.contains("StorageClientNetwork.noteIntent"), "current Minecraft screen can be EMI's recipe overlay; capture context screen directly");
        assertFalse(s.contains("setScreen("));
        assertFalse(s.contains("sendFillRecipe("));
        assertFalse(s.contains("performFill("));
        assertFalse(s.contains("clientFill("));
    }
    @Test
    void fullSourceAndShapedShapelessTargetSemanticsRemainNative() throws Exception {
        String s=source();
        assertTrue(s.contains("JournalMenu.BAG_START + menu.bagCount()"));
        assertTrue(s.contains("backing.canCraftInDimensions(2, 2)"));
        assertTrue(s.contains("EmiCraftingTargets.forRecipe(physicalCraftingSlots(menu), false)"));
        assertTrue(s.contains("crafting.shapeless"));
        assertTrue(s.contains("EmiCraftingTargets.forRecipe(physicalCraftingSlots(menu), true)"));
        assertTrue(s.contains("menu.getSlot(JournalMenu.RESULT)"));
    }
    @Test
    void actualTypedForgeSendObservesOnlyNativeFillAndCannotReplaceOrCancelTheMessage() throws Exception {
        String s=Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/mixin/StorageEmiPacketIntentMixin.java"));
        assertTrue(s.contains("@Mixin(value=SimpleChannel.class, remap=false)"));
        assertTrue(s.contains("sendToServer(Ljava/lang/Object;)V"));
        assertTrue(s.contains("at=@At(\"HEAD\")"));
        assertTrue(s.contains("message instanceof FillRecipeC2SPacket fill"));
        assertTrue(s.contains("message.getClass()!=FillRecipeC2SPacket.class"));
        assertTrue(s.contains("(Object)this!=EmiPacketHandler.CHANNEL"));
        assertTrue(s.contains("Unpooled.buffer(128,1_048_576)"));
        assertTrue(s.contains("fill.write(observation)"));
        assertTrue(s.contains("StorageClientNetwork.noteEmiPacketIntent(observation.readInt())"));
        assertTrue(s.contains("catch(RuntimeException ignored)"));
        assertTrue(s.contains("finally {"));
        assertTrue(s.contains("if(observation!=null)observation.release()"));
        assertFalse(s.contains("cancellable=true"));
        assertFalse(s.contains("ci.cancel("));
        assertFalse(s.contains("@Redirect"));
        assertFalse(s.contains("@Modify"));
        assertFalse(s.contains("@Overwrite"));
        assertFalse(s.contains("@Mixin(value=FillRecipe"));
        assertFalse(s.contains("targets=\"dev.emi"));
        assertFalse(s.contains("getDeclared"));
        assertFalse(s.contains("setAccessible"));
        assertFalse(s.contains("new FillRecipeC2SPacket"));
        assertFalse(s.contains(".sendToServer("));
        assertFalse(s.contains("LOGGER"));
    }
    @Test
    void overlayPresentationReferenceIsWeakAndCannotSubstituteAnotherLiveMenu() throws Exception {
        String s=Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/StorageClientNetwork.java"));
        assertTrue(s.contains("WeakReference<AbstractContainerScreen<?>>"));
        assertTrue(s.contains("container.getMenu()!=mc.player.containerMenu"));
        assertTrue(s.contains("storageScreen.clear();storageScreenMenu=-1"));
        assertTrue(s.contains("dev.emi.emi.screen.RecipeScreen recipe)return recipe.old"));
        assertTrue(s.contains("dev.emi.emi.screen.BoMScreen bom)return bom.old"));
        int start=s.indexOf("public static void noteEmiPacketIntent(int menuId)");
        String action=s.substring(start,s.indexOf("/** Read-only diagnostics",start));
        assertTrue(action.contains("!mc.isSameThread()"));
        assertTrue(action.contains("mc.player.containerMenu.containerId!=menuId"));
        assertTrue(action.contains("storageScreenMenu!=menuId || screen.getMenu()!=mc.player.containerMenu"));
        assertTrue(action.indexOf("screen instanceof JournalInventoryScreen)return") < action.indexOf("JournalSurfaceChrome.noteStorageIntent(screen)"));
        String presentation=s.substring(s.indexOf("private static AbstractContainerScreen<?> presentationScreen"),start);
        assertFalse(presentation.contains("noteStorageIntent"));
        assertFalse(presentation.contains("getItem("));
        assertFalse(presentation.contains("getDeclared"));
        assertFalse(presentation.contains("setAccessible"));
        assertTrue(s.contains("var screen=rememberStorageScreen(mc.screen);\n        if(screen instanceof JournalInventoryScreen journal)journal.authoritativeStorageChanged()"));
    }
    @Test
    void obsoleteEmiClassMutationIsRemovedRatherThanWhitelisted() throws Exception {
        assertFalse(Files.exists(Path.of("src/main/java/com/bettercontent/betterjournalinventory/mixin/StorageEmiIntentMixin.java")));
        String s=source();
        assertFalse(s.contains("@Mixin"));
        assertFalse(s.contains("getDeclared"));
        assertFalse(s.contains("setAccessible"));
        assertFalse(s.contains("taint"));
        assertFalse(s.contains("LOGGER.warn"));
    }
}
