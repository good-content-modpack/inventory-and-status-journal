import groovy.json.JsonSlurper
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
fun ownedJar(repository: String, artifact: String): java.io.File {
    val staged=providers.environmentVariable("BC_CUSTOM_MOD_JAR_DIR").orNull
    val jar=if(staged==null)file("../$repository/build/libs/$artifact")else file(staged).resolve(artifact)
    require(jar.isFile){"Missing custom-mod dependency $jar"};return jar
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
    dependsOn(tasks.named("compileJava"))
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(generatedRefmap) { rename { "status_journal.refmap.json" } }
    finalizedBy("reobfJar")
}
val verifyNativeBoundary by tasks.registering {
    dependsOn(tasks.named("reobfJar"))
    doLast {
        val nativeTargets=mapOf(
            "NativeRecipeBookVisibilityAccess" to "net/minecraft/client/gui/screens/recipebook/RecipeBookComponent")
        val stringTargets=mapOf(
            "NativeCuriosRecipeBookMixin" to setOf("top.theillusivec4.curios.client.gui.CuriosScreen", "top.theillusivec4.curios.client.gui.CuriosScreenV2"),
            "NativeCuriosPolymorphMixin" to setOf("top.theillusivec4.curios.common.inventory.container.CuriosContainer", "top.theillusivec4.curios.common.inventory.container.CuriosContainerV2"))
        val allowed=setOf("JournalContainerRenderMixin","JournalGuiTextureMixin","JournalPanelRenderMixin","JournalDirtBackgroundMixin","JournalListBackgroundMixin","CreateWorldTabBarMixin","CreateWorldTabButtonMixin","JournalButtonTextMixin","PauseScreenModeAccessor","EditBoxStyleAccessor")+nativeTargets.keys+stringTargets.keys
        ZipFile(layout.buildDirectory.file("reobfJar/output.jar").get().asFile).use { jar ->
            val classes=jar.entries().asSequence().filter{it.name.endsWith(".class")}.toList()
            val retiredCombined=setOf("CombinedInventoryLayout", "CombinedMenuAccess", "InitialPersonalCraftingSelection", "NativeCombinedInventory", "NativeCombinedMenuHost", "NativeCombinedScope", "NativeInventoryPresentationAccess", "NativeSavedTabVisibility", "PersonalCraftingComponent", "PersonalCraftingMetadata", "PersonalRecipeGrid")
            require(classes.none { it.name.substringAfterLast('/').substringBefore('$').removeSuffix(".class") in retiredCombined || it.name.contains("/mixin/NativeCombined") || it.name.contains("/mixin/PersonalCrafting") || it.name.contains("/mixin/NativeBackpackContextAccess") || it.name.contains("/mixin/NativeEquippedOpenGuardMixin") }) { "Retired combined backpack integration shipped" }
            require(jar.getEntry("META-INF/accesstransformer.cfg") == null) { "Retired slot-coordinate access transformer shipped" }
            require(classes.none{it.name.contains("journalreview")||it.name.contains("journaltestsupport")||it.name.contains("nativeinventorytestsupport")||it.name.contains("runtimetestsupport")||it.name.substringAfterLast('/').startsWith("Storage")||it.name.substringAfterLast('/').startsWith("Portable")||it.name.contains("JournalMenu")||it.name.contains("JournalInventoryScreen")||it.name.contains("Surplus")||it.name.contains("BagFace")||it.name.contains("ForeignCrafting")}){"Retired inventory machinery or test fixture leaked into production"}
            classes.filter{it.name.contains("/mixin/")}.forEach { entry ->
                val mixinName=entry.name.substringAfterLast('/').substringBefore('$').removeSuffix(".class")
                require(mixinName in allowed){"Unexpected runtime mixin ${entry.name}"}
                jar.getInputStream(entry).use { input ->
                    ClassReader(input).accept(object:ClassVisitor(Opcodes.ASM9){
                        override fun visitAnnotation(descriptor:String,visible:Boolean):AnnotationVisitor? {
                            if(descriptor!="Lorg/spongepowered/asm/mixin/Mixin;")return null
                            return object:AnnotationVisitor(Opcodes.ASM9){
                                override fun visitArray(name:String?):AnnotationVisitor? = if(name=="value")object:AnnotationVisitor(Opcodes.ASM9){
                                    override fun visit(name:String?,value:Any?){val target=(value as org.objectweb.asm.Type).internalName;require(if(mixinName in nativeTargets) target==nativeTargets[mixinName] else if(mixinName in stringTargets) target.replace('/','.') in stringTargets.getValue(mixinName) else !target.startsWith("net/minecraft/world/")&&!target.startsWith("net/minecraft/network/")&&!target.startsWith("net/p3pp3rf1y/")){"Unapproved gameplay/storage/network mixin target $target in $mixinName"}}
                                }else if(name=="targets")object:AnnotationVisitor(Opcodes.ASM9){
                                    override fun visit(name:String?,value:Any?){require(value in (stringTargets[mixinName]?:emptySet<String>())){"Unapproved string mixin target $value in $mixinName"}}
                                }else null
                            }
                        }
                    },ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
                }
            }
            require(jar.entries().asSequence().none { it.name.contains("contract-manifest") || it.name.contains("native-inventory-manifest") }){"Retired contract manifest shipped"}
        }
    }
}
val verifyRuntimeRefmap by tasks.registering {
    group = "verification"
    description = "Validates every registered production mixin's remapped Minecraft references."
    dependsOn(tasks.named("reobfJar"))
    val runtimeJar = layout.buildDirectory.file("reobfJar/output.jar")
    inputs.file(runtimeJar)
    doLast {
        // Alias contracts inspected from this pinned toolchain's generated AP output, not a shipped refmap.
        val expected = mapOf(
            "EditBoxStyleAccessor" to mapOf("bordered" to "f_94096_", "textColor" to "f_94103_"),
            "JournalGuiTextureMixin" to mapOf(
                "renderTooltipInternal" to "m_280497_",
                "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFFFFFF)V" to "m_280479_",
                "blit(Lnet/minecraft/resources/ResourceLocation;IIIIIIIFFII)V" to "m_280312_",
                "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V" to "m_280444_"),
            "JournalPanelRenderMixin" to mapOf("render" to "m_88315_",
                "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V" to "m_280003_"),
            "NativeCuriosRecipeBookMixin" to mapOf(
                "init" to "m_7856_", "containerTick" to "m_181908_", "render" to "m_88315_",
                "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;toggleVisibility()V" to "m_100384_",
                "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;init(IILnet/minecraft/client/Minecraft;ZLnet/minecraft/world/inventory/RecipeBookMenu;)V" to "m_100309_"),
            "JournalListBackgroundMixin" to mapOf("render" to "m_88315_",
                "Lnet/minecraft/client/gui/GuiGraphics;setColor(FFFF)V" to "m_280246_"),
            "JournalContainerRenderMixin" to mapOf("render" to "m_109093_"),
            "JournalButtonTextMixin" to mapOf("renderString" to "m_280139_"),
            "PauseScreenModeAccessor" to mapOf("showPauseMenu" to "f_96306_"),
            "NativeCuriosPolymorphMixin" to mapOf(
                "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;" to "m_44015_"),
            "NativeRecipeBookVisibilityAccess" to mapOf("setVisible" to "m_100369_", "xOffset" to "f_100276_", "width" to "f_100277_"),
            "CreateWorldTabButtonMixin" to mapOf("renderWidget" to "m_87963_"),
            "CreateWorldTabBarMixin" to mapOf("render" to "m_88315_"),
            "JournalDirtBackgroundMixin" to mapOf("renderDirtBackground" to "m_280039_",
                "Lnet/minecraft/client/gui/GuiGraphics;setColor(FFFF)V" to "m_280246_")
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
            val registered = listOf("mixins", "client", "server").flatMap { (config[it] as? List<*>) ?: emptyList<Any>() }
            check(registered.size == registered.toSet().size && registered.toSet() == expected.keys) {
                "Registered mixins must all be covered by the runtime refmap contract: $registered"
            }
            val manifest = zip.getEntry("META-INF/MANIFEST.MF") ?: throw GradleException("Runtime manifest is missing")
            val configs = zip.getInputStream(manifest).use { JarManifest(it) }.mainAttributes.getValue("MixinConfigs")
            check(configs?.split(',')?.map(String::trim)?.contains("status_journal.mixins.json") == true)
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
                    selectors.forEach { (selector, alias) ->
                        val mapped = mappings[selector] as? String ?: throw GradleException("Missing $name.$selector")
                        val reference = if (mapped.startsWith("L")) mapped.substringAfter(';') else mapped
                        val member = reference.substringBefore('(').substringBefore(':')
                        check(member == alias) { "Incorrect production alias for $name.$selector: $mapped" }
                        if ('(' in selector) check(mapped.substringAfter('(') == selector.substringAfter('(')) {
                            "Incorrect production descriptor for $name.$selector: $mapped"
                        }
                    }
                }
            }
        }
    }
}
val stageRuntimeJar by tasks.registering(Copy::class){
    dependsOn(verifyRuntimeRefmap);from(layout.buildDirectory.file("reobfJar/output.jar"));into(layout.buildDirectory.dir("libs"));rename{"inventory-and-status-journal-0.1.0.jar"}
}
tasks.named<Test>("test") {
    useJUnitPlatform(); dependsOn(tasks.named("reobfJar"))
    inputs.files(emiNative, curiosNative)
    doFirst {
        systemProperty("journal.emi.native", emiNative.singleFile.absolutePath)
        systemProperty("journal.curios.native", curiosNative.singleFile.absolutePath)
    }
}
val journalReviewSupportJar by tasks.registering(Jar::class) {
    dependsOn(tasks.named(journalReview.classesTaskName))
    archiveFileName.set("journal-review-support.jar")
    destinationDirectory.set(layout.buildDirectory.dir("review-support"))
    from(journalReview.output)
}
reobf { create("journalReviewSupportJar") }
tasks.register<Copy>("stageJournalReviewSupport") {
    dependsOn(tasks.named("reobfJournalReviewSupportJar"))
    from(layout.buildDirectory.file("reobfJournalReviewSupportJar/output.jar"))
    into(layout.buildDirectory.dir("review-support"))
    rename { "journal-review-support.jar" }
}
tasks.register("verifyFast"){dependsOn(tasks.named("compileJava"),tasks.named("processResources"))}
tasks.register("verifyFull"){dependsOn(tasks.named("verifyFast"),tasks.named("test"),verifyNativeBoundary,verifyRuntimeRefmap)}
tasks.withType<JavaCompile>().configureEach{options.release.set(17)}
