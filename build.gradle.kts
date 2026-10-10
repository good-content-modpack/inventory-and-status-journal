import java.util.zip.ZipFile
import org.objectweb.asm.*

plugins {
    id("net.minecraftforge.gradle") version "6.0.54"
    id("org.spongepowered.mixin") version "0.7.38"
}
mixin { add(sourceSets.main.get(), "better_journal_inventory.refmap.json"); config("better_journal_inventory.mixins.json") }
group = "com.bettercontent"
version = "0.1.0"
base { archivesName.set("better-journal-inventory") }
java { toolchain.languageVersion.set(JavaLanguageVersion.of(17)) }
minecraft {
    mappings("official", "1.20.1")
    accessTransformer(file("src/main/resources/META-INF/accesstransformer.cfg"))
}
repositories { mavenCentral(); maven("https://cursemaven.com") }
fun ownedJar(repository: String, artifact: String): java.io.File {
    val staged=providers.environmentVariable("BC_CUSTOM_MOD_JAR_DIR").orNull
    val jar=if(staged==null)file("../$repository/build/libs/$artifact")else file(staged).resolve(artifact)
    require(jar.isFile){"Missing custom-mod dependency $jar"};return jar
}
dependencies {
    minecraft("net.minecraftforge:forge:1.20.1-47.4.22")
    compileOnly(fg.deobf("curse.maven:curios-api-309927:6418456"))
    compileOnly(fg.deobf("curse.maven:sophisticated-backpacks-422301:7916619"))
    compileOnly(fg.deobf("curse.maven:sophisticated-core-618298:7916595"))
    compileOnly(fg.deobf("curse.maven:diet-443570:4813904"))
    compileOnly(fg.deobf("curse.maven:emi-580555:8081375"))
    compileOnly(fg.deobf("curse.maven:polymorph-388800:6450982"))
    compileOnly(fg.deobf("curse.maven:fancymenu-367706:7256735"))
    compileOnly(files(
        ownedJar("better-rpg-progression","better-rpg-progression-1.0.1.jar"),
        ownedJar("better-survival-physiology","better-survival-physiology-0.1.1.jar"),
        ownedJar("better-deaths-door","better-deaths-door-1.0.0.jar"),
        ownedJar("better-compat-fixes","better-compat-fixes-0.1.9.jar"),
        ownedJar("better-gameplay-notices","better-gameplay-notices-1.0.0.jar")))
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
    testImplementation(fg.deobf("curse.maven:emi-580555:8081375")) // public recipe-metadata delegation test only
    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
tasks.named<Jar>("jar"){finalizedBy("reobfJar")}
val verifyNativeBoundary by tasks.registering {
    dependsOn(tasks.named("reobfJar"))
    doLast {
        val nativeTargets=mapOf(
            "NativeBackpackContextAccess" to "net/p3pp3rf1y/sophisticatedbackpacks/common/gui/BackpackContext\$Item",
            "NativeCombinedCoreMenuMixin" to "net/p3pp3rf1y/sophisticatedcore/common/gui/StorageContainerMenuBase",
            "NativeCombinedBackpackMenuMixin" to "net/p3pp3rf1y/sophisticatedbackpacks/common/gui/BackpackContainer",
            "NativeEquippedOpenGuardMixin" to "net/p3pp3rf1y/sophisticatedbackpacks/network/BackpackOpenMessage",
            "NativeCombinedScreenMixin" to "net/p3pp3rf1y/sophisticatedcore/client/gui/StorageScreenBase",
            "NativeRecipeBookVisibilityAccess" to "net/minecraft/client/gui/screens/recipebook/RecipeBookComponent",
            "PersonalCraftingEmiMixin" to "net/p3pp3rf1y/sophisticatedcore/compat/recipeviewers/emi/EmiGridMenuInfo",
            "PersonalCraftingGridMetadataMixin" to "net/p3pp3rf1y/sophisticatedcore/compat/recipeviewers/emi/EmiGridMenuInfo",
            "PersonalCraftingTabsMixin" to "net/p3pp3rf1y/sophisticatedcore/client/gui/UpgradeSettingsTabControl",
            "PersonalCraftingSourceMetadataMixin" to "net/p3pp3rf1y/sophisticatedcore/compat/recipeviewers/common/CraftingContainerRecipeTransferHandlerServer",
            "PersonalCraftingTransferMetadataMixin" to "net/p3pp3rf1y/sophisticatedcore/compat/recipeviewers/emi/EmiTransferRecipeMessage")
        val stringTargets=mapOf(
            "NativeCuriosRecipeBookMixin" to setOf("top.theillusivec4.curios.client.gui.CuriosScreen", "top.theillusivec4.curios.client.gui.CuriosScreenV2"),
            "NativeCuriosPolymorphMixin" to setOf("top.theillusivec4.curios.common.inventory.container.CuriosContainer", "top.theillusivec4.curios.common.inventory.container.CuriosContainerV2"))
        val allowed=setOf("JournalContainerRenderMixin","JournalGuiTextureMixin","JournalPanelRenderMixin","JournalDirtBackgroundMixin","JournalListBackgroundMixin","CreateWorldTabBarMixin","CreateWorldTabButtonMixin","JournalButtonTextMixin","EditBoxStyleAccessor")+nativeTargets.keys+stringTargets.keys
        ZipFile(layout.buildDirectory.file("reobfJar/output.jar").get().asFile).use { jar ->
            val classes=jar.entries().asSequence().filter{it.name.endsWith(".class")}.toList()
            require(classes.none{it.name.contains("journaltestsupport")||it.name.contains("nativeinventorytestsupport")||it.name.contains("runtimetestsupport")||it.name.substringAfterLast('/').startsWith("Storage")||it.name.substringAfterLast('/').startsWith("Portable")||it.name.contains("JournalMenu")||it.name.contains("JournalInventoryScreen")||it.name.contains("Surplus")||it.name.contains("BagFace")||it.name.contains("ForeignCrafting")}){"Retired inventory machinery or test fixture leaked into production"}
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
val stageRuntimeJar by tasks.registering(Copy::class){
    dependsOn(tasks.named("reobfJar"));from(layout.buildDirectory.file("reobfJar/output.jar"));into(layout.buildDirectory.dir("libs"));rename{"better-journal-inventory-0.1.0.jar"}
}
tasks.named<Test>("test"){useJUnitPlatform(); dependsOn(tasks.named("reobfJar"))}
tasks.register("verifyFast"){dependsOn(tasks.named("compileJava"),tasks.named("processResources"))}
tasks.register("verifyFull"){dependsOn(tasks.named("verifyFast"),tasks.named("test"),verifyNativeBoundary)}
tasks.withType<JavaCompile>().configureEach{options.release.set(17)}
