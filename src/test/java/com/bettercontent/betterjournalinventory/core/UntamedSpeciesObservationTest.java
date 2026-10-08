package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Minecraft-free source guards for a fixture observer, not evidence of a species remedy. */
class UntamedSpeciesObservationTest {
    private String source() throws Exception {
        return Files.readString(Path.of(
            "src/testSupport/java/com/bettercontent/journaltestsupport/diagnostics/UntamedSpeciesObservationMixin.java"));
    }

    @Test void targetsOnlyThePinnedNativeLookupAtNoncancellableStaticHead() throws Exception {
        String text = source();
        assertTrue(text.contains("@Mixin(targets = \"untamedwilds.util.EntityUtils\", remap = false)"));
        assertTrue(text.contains("@Inject(method = \"getNumberOfSpecies\", at = @At(\"HEAD\"), remap = false, cancellable = false, require = 1)"));
        assertTrue(text.contains("private static void journalObserveMissingSpecies(EntityType<?> type, CallbackInfoReturnable<Integer> callback)"));
        assertFalse(text.contains("@Overwrite"));
        assertFalse(text.substring(text.indexOf("private static void journalObserveMissingSpecies(")).contains("callback."),
            "observer body must not set a return value or cancel; the callback package import is not access");
        assertFalse(text.contains("setReturnValue("));
        assertFalse(text.contains("cancel("));
    }

    @Test void usesActualExplicitFixtureGateBeforeNativeStateAndHandlesNullOrObserverFailure() throws Exception {
        String text = source();
        int gate = text.indexOf("NonfiniteRotationMixinPlugin.explicitFixture(run, directory)");
        int lookup = text.indexOf("EntityDataListenerEvent.isEntityDataLoaded()");
        assertTrue(gate >= 0 && lookup > gate);
        assertTrue(text.contains("System.getProperty(\"bc.journal.contract.run_id\", \"\")"));
        assertTrue(text.contains("System.getProperty(\"bc.journal.contract.dir\", \"\")"));
        assertTrue(text.contains("if (type == null) return;"));
        assertTrue(text.indexOf("if (type == null) return;") < lookup);
        assertTrue(text.contains("catch (Throwable observerFailure)"));
        assertFalse(text.contains("System.setProperty("));
        assertFalse(text.contains("throw observerFailure"));
    }

    @Test void observesOnlyLoadedMissingTypeAndReadsNativeHolderWithoutInitializingCaches() throws Exception {
        String text = source();
        assertTrue(text.contains("ComplexMob.ENTITY_DATA_HASH.containsKey(type)"));
        assertTrue(text.contains("ComplexMob.CLIENT_DATA_HASH.containsKey(type)"));
        assertTrue(text.contains("if (!loaded || serverPresent || clientPresent) return;"));
        assertTrue(text.contains("ComplexMob.ENTITY_DATA_HASH.size()"));
        assertTrue(text.contains("ComplexMob.CLIENT_DATA_HASH.size()"));
        assertTrue(text.contains("ForgeRegistries.ENTITY_TYPES.getKey(type)"));
        assertTrue(text.contains("new ResourceLocation(\"untamedwilds\", registryKey.getPath())"));
        assertTrue(text.contains("EntityDataListenerEvent.ENTITY_DATA_HOLDERS.getData(holderKey) != null"));
        for (String forbidden : new String[]{"registerData(", "registerEntityData(", "getEntityData(",
            "ENTITY_DATA_HASH.put", "CLIENT_DATA_HASH.put", "ENTITY_DATA_HASH.clear", "CLIENT_DATA_HASH.clear",
            "ENTITY_DATA_HASH.compute", "CLIENT_DATA_HASH.compute", "setVariant(", "setSpecies(",
            "getOrCreate", "setStackInSlot(", "getDeclaredMethod(", "getDeclaredField("}) {
            assertFalse(text.contains(forbidden), "observation initializes/repairs native state: " + forbidden);
        }
    }

    @Test void capsDistinctTypeCallerStateEvidenceAndEmitsOnlyBoundedInfo() throws Exception {
        String text = source();
        assertTrue(text.contains("JOURNAL_SPECIES_LIMIT = 16"));
        assertTrue(text.contains("JOURNAL_SPECIES_STACK_LIMIT = 64"));
        assertTrue(text.contains("Math.min(allFrames.length, JOURNAL_SPECIES_STACK_LIMIT)"));
        assertTrue(text.contains("synchronized (journalSpeciesDistinct)"));
        assertTrue(text.contains("journalSpeciesDistinct.contains(state) || journalSpeciesDistinct.size() >= JOURNAL_SPECIES_LIMIT"));
        assertTrue(text.contains("String state = key + \"|\" + loaded"));
        assertTrue(text.contains("thread.getName() + \"|\" + stack"));
        assertTrue(text.contains("LoggerFactory.getLogger(\"journal-fixture/untamed-species\").info("));
        assertTrue(text.contains("holder_present={}"));
        assertTrue(text.contains("stack_truncated={}"));
        assertFalse(text.contains(".warn("));
        assertFalse(text.contains(".error("));
        assertFalse(text.contains(".debug("));
        assertFalse(text.contains(".trace("));
    }
}
