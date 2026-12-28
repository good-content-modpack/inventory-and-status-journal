import groovy.json.JsonSlurper
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipFile
import java.util.jar.Manifest as JarManifest
import org.objectweb.asm.*

plugins {
    id("net.minecraftforge.gradle") version "6.0.54"
    id("org.spongepowered.mixin") version "0.7.38"
}
mixin { add(sourceSets.main.get(), "status_journal.refmap.json"); config("status_journal.mixins.json") }
group = "com.goodcontent"
version = "0.1.0"
base { archivesName.set("inventory-and-status-journal") }
java { toolchain.languageVersion.set(JavaLanguageVersion.of(17)) }
// Isolated stock-Forge production-JAR review support; never included in the main JAR.
val journalReviewProtocol = "src/journalReviewProtocol/java" // Pure file protocol, not a production source set.
val journalReview by sourceSets.creating {
    java.srcDir(journalReviewProtocol)
    compileClasspath += sourceSets.main.get().output
}
sourceSets.test.get().java.srcDir(journalReviewProtocol)
configurations[journalReview.implementationConfigurationName].extendsFrom(configurations.implementation.get())
configurations[journalReview.compileOnlyConfigurationName].extendsFrom(configurations.compileOnly.get())
minecraft {
    mappings("official", "1.20.1")
}
repositories { mavenCentral(); maven("https://cursemaven.com") }
val emiNative by configurations.creating { isTransitive = false }
val curiosNative by configurations.creating { isTransitive = false }
fun ownedJar(repository: String, artifact: String) = providers.environmentVariable("BC_CUSTOM_MOD_JAR_DIR")
    .map { file(it).resolve(artifact) }
    .orElse(layout.projectDirectory.file("../$repository/build/libs/$artifact").asFile)
    .map { jar ->
        require(jar.isFile) { "Missing custom-mod dependency $jar" }
        jar
    }
dependencies {
    minecraft("net.minecraftforge:forge:1.20.1-47.4.22")
    add(journalReview.compileOnlyConfigurationName, fg.deobf("curse.maven:sophisticated-backpacks-422301:10219307"))
    add(journalReview.compileOnlyConfigurationName, fg.deobf("curse.maven:sophisticated-core-618298:10158083"))
    compileOnly(fg.deobf("curse.maven:curios-api-309927:6418456"))
    add(curiosNative.name, "curse.maven:curios-api-309927:6418456")
    compileOnly(fg.deobf("curse.maven:diet-443570:4813904"))
    compileOnly(fg.deobf("curse.maven:emi-580555:8081375"))
    add(emiNative.name, "curse.maven:emi-580555:8081375")
    compileOnly(fg.deobf("curse.maven:polymorph-388800:6450982"))
    compileOnly(fg.deobf("curse.maven:fancymenu-367706:10203511"))
    compileOnly(files(
        ownedJar("per-life-rpg-stats","per-life-rpg-stats-1.0.1.jar"),
        ownedJar("diet-nutrition-and-metabolism","diet-nutrition-and-metabolism-0.1.1.jar"),
        ownedJar("auto-fading-survival-hud","auto-fading-survival-hud-1.0.0.jar"),
        ownedJar("deaths-door-injuries-and-treatment","deaths-door-injuries-and-treatment-1.0.0.jar"),
        ownedJar("cross-mod-fixes-and-tweaks","cross-mod-fixes-and-tweaks-0.1.9.jar"),
        ownedJar("hud-notification-library","hud-notification-library-1.0.1.jar")))
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
    testRuntimeOnly(files(ownedJar("hud-notification-library", "hud-notification-library-1.0.1.jar")))
    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.ow2.asm:asm-tree:9.7.1")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
val generatedRefmap = layout.buildDirectory.file("tmp/compileJava/compileJava-refmap.json")
tasks.named<JavaCompile>("compileJava") {
    // Track aggregate AP sidecars so provider-only changes/output loss cannot reuse incomplete classes.
    outputs.file(generatedRefmap)
    outputs.file(layout.buildDirectory.file("tmp/compileJava/compileJava-mappings.tsrg"))
    options.isIncremental = false
}
tasks.named<Jar>("jar") {
    destinationDirectory.set(layout.buildDirectory.dir("intermediate-jars"))
    dependsOn(tasks.named("compileJava"))
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(generatedRefmap) { rename { "status_journal.refmap.json" } }
    finalizedBy("reobfJar")
}
val verifyNativeBoundary by tasks.registering {
    dependsOn(tasks.named("reobfJar"))
    doLast {
        val targets = mapOf(
            "NativeRecipeBookVisibilityAccess" to setOf("net/minecraft/client/gui/screens/recipebook/RecipeBookComponent"),
            "NativeCuriosRecipeBookMixin" to setOf("top/theillusivec4/curios/client/gui/CuriosScreen", "top/theillusivec4/curios/client/gui/CuriosScreenV2"),
            "NativeCuriosPolymorphMixin" to setOf("top/theillusivec4/curios/common/inventory/container/CuriosContainer", "top/theillusivec4/curios/common/inventory/container/CuriosContainerV2"),
            "JournalContainerRenderMixin" to setOf("net/minecraft/client/renderer/GameRenderer"),
            "JournalGuiTextureMixin" to setOf("net/minecraft/client/gui/GuiGraphics"),
            "JournalPanelRenderMixin" to setOf("net/minecraft/client/gui/screens/inventory/AbstractContainerScreen"),
            "JournalDirtBackgroundMixin" to setOf("net/minecraft/client/gui/screens/Screen"),
            "JournalListBackgroundMixin" to setOf("net/minecraft/client/gui/components/AbstractSelectionList"),
            "CreateWorldTabBarMixin" to setOf("net/minecraft/client/gui/components/tabs/TabNavigationBar"),
            "CreateWorldTabButtonMixin" to setOf("net/minecraft/client/gui/components/TabButton"),
            "JournalButtonTextMixin" to setOf("net/minecraft/client/gui/components/AbstractButton"),
            "PauseScreenModeAccessor" to setOf("net/minecraft/client/gui/screens/PauseScreen"),
            "EditBoxStyleAccessor" to setOf("net/minecraft/client/gui/components/EditBox")
        )
        val allowed = targets.keys
        ZipFile(layout.buildDirectory.file("reobfJar/output.jar").get().asFile).use { jar ->
            val classes=jar.entries().asSequence().filter{it.name.endsWith(".class")}.toList()
            val retiredCombined=setOf("CombinedInventoryLayout", "CombinedMenuAccess", "InitialPersonalCraftingSelection", "NativeCombinedInventory", "NativeCombinedMenuHost", "NativeCombinedScope", "NativeInventoryPresentationAccess", "NativeSavedTabVisibility", "PersonalCraftingComponent", "PersonalCraftingMetadata", "PersonalRecipeGrid")
            require(classes.none { it.name.substringAfterLast('/').substringBefore('$').removeSuffix(".class") in retiredCombined || it.name.contains("/mixin/NativeCombined") || it.name.contains("/mixin/PersonalCrafting") || it.name.contains("/mixin/NativeBackpackContextAccess") || it.name.contains("/mixin/NativeEquippedOpenGuardMixin") }) { "Retired combined backpack integration shipped" }
            require(jar.getEntry("META-INF/accesstransformer.cfg") == null) { "Retired slot-coordinate access transformer shipped" }
            require(classes.none{it.name.contains("journalreview")||it.name.contains("journaltestsupport")||it.name.contains("nativeinventorytestsupport")||it.name.contains("runtimetestsupport")||it.name.substringAfterLast('/').startsWith("Storage")||it.name.substringAfterLast('/').startsWith("Portable")||it.name.contains("JournalMenu")||it.name.contains("JournalInventoryScreen")||it.name.contains("Surplus")||it.name.contains("BagFace")||it.name.contains("ForeignCrafting")}){"Retired inventory machinery or test fixture leaked into production"}
            val seen = mutableSetOf<String>()
            classes.filter { it.name.contains("/mixin/") }.forEach { entry ->
                val leaf = entry.name.substringAfterLast('/').removeSuffix(".class")
                val mixinName = leaf.substringBefore('$')
                require(mixinName in allowed) { "Unexpected runtime mixin ${entry.name}" }
                jar.getInputStream(entry).use { input ->
                    ClassReader(input).accept(object : ClassVisitor(Opcodes.ASM9) {
                        val actual = mutableListOf<String>()
                        var annotations = 0
                        override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? {
                            if (descriptor != "Lorg/spongepowered/asm/mixin/Mixin;") return null
                            annotations++
                            return object : AnnotationVisitor(Opcodes.ASM9) {
                                override fun visitArray(name: String?): AnnotationVisitor? = when (name) {
                                    "value", "targets" -> object : AnnotationVisitor(Opcodes.ASM9) {
                                        override fun visit(name: String?, value: Any?) {
                                            actual += when (value) {
                                                is org.objectweb.asm.Type -> value.internalName
                                                is String -> value.replace('.', '/')
                                                else -> error("Malformed @Mixin target in $mixinName")
                                            }
                                        }
                                    }
                                    else -> null
                                }
                            }
                        }
                        override fun visitEnd() {
                            if (leaf != mixinName) {
                                require(annotations == 0) { "Unexpected mixin annotation in nested helper $leaf" }
                                return
                            }
                            val expected = targets.getValue(mixinName)
                            require(annotations == 1 && actual.size == expected.size && actual.toSet() == expected) {
                                "Incorrect @Mixin targets for $mixinName: $actual (expected $expected)"
                            }
                            seen.add(mixinName)
                        }
                    }, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
                }
            }
            require(seen == allowed) { "Missing required production mixin classes: ${allowed - seen}" }
            require(jar.entries().asSequence().none { it.name.contains("contract-manifest") || it.name.contains("native-inventory-manifest") }){"Retired contract manifest shipped"}
        }
    }
}
val verifyRuntimeRefmap by tasks.registering {
    group = "verification"
    description = "Validates every registered production mixin's remapped Minecraft references."
    dependsOn(tasks.named("reobfJar"))
    val runtimeJar = layout.buildDirectory.file("reobfJar/output.jar")
    inputs.files(runtimeJar, generatedRefmap)
    doLast {
        // Alias contracts inspected from this pinned toolchain's generated AP output, not a shipped refmap.
        val expected = mapOf(
            "EditBoxStyleAccessor" to mapOf("bordered" to "f_94096_:Z", "textColor" to "f_94103_:I"),
            "JournalGuiTextureMixin" to mapOf(
                "renderTooltipInternal" to "Lnet/minecraft/client/gui/GuiGraphics;m_280497_(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;)V",
                "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFFFFFF)V" to "Lnet/minecraft/client/gui/GuiGraphics;m_280479_(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFFFFFF)V",
                "blit(Lnet/minecraft/resources/ResourceLocation;IIIIIIIFFII)V" to "Lnet/minecraft/client/gui/GuiGraphics;m_280312_(Lnet/minecraft/resources/ResourceLocation;IIIIIIIFFII)V",
                "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V" to "Lnet/minecraft/client/gui/GuiGraphics;m_280444_(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V"),
            "JournalPanelRenderMixin" to mapOf("render" to "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
                "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V" to "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;m_280003_(Lnet/minecraft/client/gui/GuiGraphics;II)V"),
            "NativeCuriosRecipeBookMixin" to mapOf(
                "init" to "m_7856_()V", "containerTick" to "m_181908_()V", "render" to "m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
                "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;tick()V" to "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;m_100386_()V",
                "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;toggleVisibility()V" to "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;m_100384_()V",
                "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;init(IILnet/minecraft/client/Minecraft;ZLnet/minecraft/world/inventory/RecipeBookMenu;)V" to "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;m_100309_(IILnet/minecraft/client/Minecraft;ZLnet/minecraft/world/inventory/RecipeBookMenu;)V"),
            "JournalListBackgroundMixin" to mapOf("render" to "Lnet/minecraft/client/gui/components/AbstractSelectionList;m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
                "Lnet/minecraft/client/gui/GuiGraphics;setColor(FFFF)V" to "Lnet/minecraft/client/gui/GuiGraphics;m_280246_(FFFF)V"),
            "JournalContainerRenderMixin" to mapOf("render" to "Lnet/minecraft/client/renderer/GameRenderer;m_109093_(FJZ)V"),
            "JournalButtonTextMixin" to mapOf("renderString" to "Lnet/minecraft/client/gui/components/AbstractButton;m_280139_(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;I)V"),
            "PauseScreenModeAccessor" to mapOf("showPauseMenu" to "f_96306_:Z"),
            "NativeCuriosPolymorphMixin" to mapOf(
                "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;" to "Lnet/minecraft/world/item/crafting/RecipeManager;m_44015_(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;"),
            "NativeRecipeBookVisibilityAccess" to mapOf("visible" to "f_170041_:Z", "xOffset" to "f_100276_:I", "width" to "f_100277_:I"),
            "CreateWorldTabButtonMixin" to mapOf("renderWidget" to "Lnet/minecraft/client/gui/components/TabButton;m_87963_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"),
            "CreateWorldTabBarMixin" to mapOf("render" to "Lnet/minecraft/client/gui/components/tabs/TabNavigationBar;m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"),
            "JournalDirtBackgroundMixin" to mapOf("renderDirtBackground" to "Lnet/minecraft/client/gui/screens/Screen;m_280039_(Lnet/minecraft/client/gui/GuiGraphics;)V",
                "Lnet/minecraft/client/gui/GuiGraphics;setColor(FFFF)V" to "Lnet/minecraft/client/gui/GuiGraphics;m_280246_(FFFF)V")
        )
        val namespace = "com.goodcontent.statusjournal.mixin"
        ZipFile(runtimeJar.get().asFile).use { zip ->
            fun json(name: String): Map<*, *> {
                val entry = zip.getEntry(name) ?: throw GradleException("Runtime JAR is missing $name")
                return zip.getInputStream(entry).reader().use { JsonSlurper().parse(it) } as Map<*, *>
            }
            val config = json("status_journal.mixins.json")
            check(config["required"] == true && config["package"] == namespace
                    && config["refmap"] == "status_journal.refmap.json") { "Invalid runtime mixin/refmap metadata" }
            val common = setOf("NativeCuriosPolymorphMixin")
            fun requireSide(side: String, names: Set<String>): List<*> {
                val actual = if (config.containsKey(side)) config[side] as? List<*> ?: error("Malformed mixin side $side") else emptyList<Any>()
                check(actual.size == names.size && actual.toSet() == names) { "Wrong $side mixin set: $actual (expected $names)" }
                return actual
            }
            val registered = requireSide("mixins", common) + requireSide("client", expected.keys - common) + requireSide("server", emptySet())
            check(registered.size == registered.toSet().size && registered.toSet() == expected.keys) {
                "Registered mixins must all be covered by the runtime refmap contract: $registered"
            }
            val manifest = zip.getEntry("META-INF/MANIFEST.MF") ?: throw GradleException("Runtime manifest is missing")
            val configs = zip.getInputStream(manifest).use { JarManifest(it) }.mainAttributes.getValue("MixinConfigs")
            check(configs?.split(',')?.map(String::trim)?.contains("status_journal.mixins.json") == true)
            val mapEntry = zip.getEntry("status_journal.refmap.json") ?: error("Missing Journal runtime refmap")
            check(zip.entries().asSequence().count { it.name == mapEntry.name } == 1 &&
                    zip.getInputStream(mapEntry).use { it.readBytes() }.contentEquals(generatedRefmap.get().asFile.readBytes())) {
                "Runtime Journal refmap differs from the authoritative processor output"
            }
            val refmap = json("status_journal.refmap.json")
            val data = refmap["data"] as? Map<*, *> ?: throw GradleException("Runtime refmap has no environments")
            val prefix = namespace.replace('.', '/') + "/"
            check(refmap["mappings"] == data["searge"]) { "Default and production searge mappings must agree" }
            for (table in listOf(refmap["mappings"], data["searge"])) {
                val types = table as? Map<*, *> ?: throw GradleException("Runtime refmap lacks default/searge mappings")
                check(types.keys == expected.keys.map { prefix + it }.toSet()) { "Runtime refmap coverage is incomplete/stale" }
                expected.forEach { (name, selectors) ->
                    check(zip.getEntry(prefix + name + ".class") != null) { "Registered runtime mixin $name is missing" }
                    val mappings = types[prefix + name] as? Map<*, *> ?: throw GradleException("Missing $name mappings")
                    check(mappings.keys == selectors.keys) { "Incomplete/stale $name reference selectors: $mappings" }
                    selectors.forEach { (selector, exactReference) ->
                        val mapped = mappings[selector] as? String ?: throw GradleException("Missing $name.$selector")
                        check(mapped == exactReference) { "Incorrect production reference for $name.$selector: $mapped (expected $exactReference)" }
                    }
                }
            }
        }
    }
}
fun Task.stageArchive(source: Provider<RegularFile>, destination: Provider<RegularFile>) {
    inputs.file(source)
    outputs.file(destination)
    doLast {
        val target = destination.get().asFile.toPath()
        Files.createDirectories(target.parent)
        val temporary = Files.createTempFile(target.parent, ".journal-runtime-", ".part")
        try {
            Files.copy(source.get().asFile.toPath(), temporary, StandardCopyOption.REPLACE_EXISTING)
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally { Files.deleteIfExists(temporary) }
    }
}
val intermediateJar = tasks.named<Jar>("jar")
val stageRuntimeJar by tasks.registering {
    dependsOn(verifyRuntimeRefmap, verifyNativeBoundary)
    stageArchive(layout.buildDirectory.file("reobfJar/output.jar"),
        layout.buildDirectory.dir("libs").flatMap { dir -> intermediateJar.get().archiveFileName.map { dir.file(it) } })
}
val packLifecycleInput = providers.gradleProperty("packLifecycleSource").map { file(it) }
tasks.named<Test>("test") {
    useJUnitPlatform { excludeTags("pack-runtime-contract") }; dependsOn(tasks.named("reobfJar"))
    inputs.files(emiNative, curiosNative)
    inputs.files(layout.buildDirectory.file("reobfJar/output.jar"), layout.projectDirectory.file("build.gradle.kts"))
    doFirst {
        systemProperty("journal.emi.native", emiNative.singleFile.absolutePath)
        systemProperty("journal.curios.native", curiosNative.singleFile.absolutePath)
    }
}
val verifyPackLifecycleContract by tasks.registering(Test::class) {
    description = "Runs the opt-in source contract against an explicitly identified pack checkout."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("pack-runtime-contract") }
    inputs.files(packLifecycleInput)
    doFirst {
        val source = packLifecycleInput.orNull ?: error("Supply -PpackLifecycleSource=/absolute/path/to/SessionLifecycle.kt")
        check(source.isFile) { "Missing maintained pack lifecycle source: $source" }
        systemProperty("journal.pack.lifecycleSource", source.absolutePath)
    }
}
val journalReviewSupportJar by tasks.registering(Jar::class) {
    dependsOn(tasks.named(journalReview.classesTaskName))
    archiveFileName.set("journal-review-support.jar")
    destinationDirectory.set(layout.buildDirectory.dir("review-support-dev"))
    from(journalReview.output)
}
reobf { create("journalReviewSupportJar") }
tasks.register("stageJournalReviewSupport") {
    dependsOn(tasks.named("reobfJournalReviewSupportJar"))
    stageArchive(layout.buildDirectory.file("reobfJournalReviewSupportJar/output.jar"),
        layout.buildDirectory.file("review-support/journal-review-support.jar"))
}
tasks.register("verifyFast"){dependsOn(tasks.named("compileJava"),tasks.named("processResources"))}
tasks.register("verifyFull"){
    dependsOn(tasks.named("verifyFast"), tasks.named("test"), verifyNativeBoundary, verifyRuntimeRefmap)
    if (packLifecycleInput.isPresent) dependsOn(verifyPackLifecycleContract)
}
tasks.withType<JavaCompile>().configureEach{options.release.set(17)}
