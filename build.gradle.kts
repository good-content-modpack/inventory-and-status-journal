import java.util.zip.ZipFile
import org.objectweb.asm.*

plugins {
    id("net.minecraftforge.gradle") version "6.0.54"
    id("org.spongepowered.mixin") version "0.7.38"
}
mixin {
    add(sourceSets.main.get(), "better_journal_inventory.refmap.json")
    config("better_journal_inventory.mixins.json")
}
group = "com.bettercontent"
version = "0.1.0"
base { archivesName.set("better-journal-inventory") }
java { toolchain.languageVersion.set(JavaLanguageVersion.of(17)) }
minecraft { mappings("official", "1.20.1") }
repositories { mavenCentral(); maven("https://cursemaven.com") }
fun ownedJar(repository: String, artifact: String): java.io.File {
    val staged=providers.environmentVariable("BC_CUSTOM_MOD_JAR_DIR").orNull
    val jar=if(staged==null)file("../$repository/build/libs/$artifact")else file(staged).resolve(artifact)
    require(jar.isFile){"Missing custom-mod dependency $jar"};return jar
}
dependencies {
    minecraft("net.minecraftforge:forge:1.20.1-47.4.22")
    compileOnly(fg.deobf("curse.maven:curios-api-309927:6418456"))
    compileOnly(fg.deobf("curse.maven:diet-443570:4813904"))
    compileOnly(fg.deobf("curse.maven:emi-580555:8081375"))
    compileOnly(fg.deobf("curse.maven:fancymenu-367706:7256735"))
    compileOnly(files(
        ownedJar("better-rpg-progression","better-rpg-progression-1.0.1.jar"),
        ownedJar("better-survival-physiology","better-survival-physiology-0.1.1.jar"),
        ownedJar("better-deaths-door","better-deaths-door-1.0.0.jar"),
        ownedJar("better-compat-fixes","better-compat-fixes-0.1.9.jar"),
        ownedJar("better-gameplay-notices","better-gameplay-notices-1.0.0.jar")))
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
// Native-only disposable support, with no production classes or inventory hooks.
val testSupport = sourceSets.create("testSupport") {
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    runtimeClasspath += output + compileClasspath
}
configurations[testSupport.implementationConfigurationName].extendsFrom(configurations.implementation.get())
configurations[testSupport.compileOnlyConfigurationName].extendsFrom(configurations.compileOnly.get())
configurations[testSupport.annotationProcessorConfigurationName].extendsFrom(configurations.annotationProcessor.get())
dependencies {
    add(testSupport.compileOnlyConfigurationName, fg.deobf("curse.maven:sophisticated-backpacks-422301:7916619"))
    add(testSupport.compileOnlyConfigurationName, fg.deobf("curse.maven:sophisticated-core-618298:7916595"))
    add(testSupport.compileOnlyConfigurationName, fg.deobf("curse.maven:curios-309927:6418456"))
    add(testSupport.compileOnlyConfigurationName, fg.deobf("curse.maven:untamed-wilds-au-naturel-1399279:7441092"))
}
mixin { add(testSupport, "better_native_inventory_test_support.diagnostics.refmap.json") }
val testSupportJar by tasks.registering(Jar::class) {
    archiveFileName.set("better-native-inventory-test-support.jar")
    from(testSupport.output)
    exclude("better_journal_inventory.mixins.json", "better_journal_inventory.refmap.json")
    doFirst { manifest.attributes["MixinConfigs"] = "better_native_inventory_test_support.diagnostics.mixins.json" }
}
reobf { create("testSupportJar") { libraries.from(sourceSets.main.get().output, sourceSets.main.get().compileClasspath, testSupport.compileClasspath) } }
testSupportJar { finalizedBy("reobfTestSupportJar") }
val verifyTestSupportIsolation by tasks.registering {
    dependsOn(tasks.named("reobfJar"), tasks.named("reobfTestSupportJar"))
    doLast {
        ZipFile(layout.buildDirectory.file("reobfJar/output.jar").get().asFile).use { jar ->
            require(jar.entries().asSequence().none { it.name.contains("nativeinventorytestsupport") || it.name.contains("native-inventory-manifest") || it.name.contains("better_native_inventory_test_support") }) { "Native fixture leaked into production" }
        }
        ZipFile(testSupportJar.get().archiveFile.get().asFile).use { jar ->
            require(jar.getEntry("native-inventory-manifest.json") != null && jar.getEntry("pack.mcmeta") != null) { "Native fixture metadata missing" }
            require(jar.getEntry("better_journal_inventory.refmap.json") == null && jar.getEntry("better_journal_inventory.mixins.json") == null) { "Production mixins leaked into native fixture" }
            val config=jar.getInputStream(requireNotNull(jar.getEntry("better_native_inventory_test_support.diagnostics.mixins.json"))).reader().use { com.google.gson.JsonParser.parseReader(it).asJsonObject }
            require(config.getAsJsonArray("mixins").map { it.asString } == listOf("NonfiniteRotationMixin","UntamedSpeciesObservationMixin","NativeClientPacketMixin")) { "Unexpected native fixture observers" }
            val refmap=jar.getInputStream(requireNotNull(jar.getEntry("better_native_inventory_test_support.diagnostics.refmap.json"))).reader().use { com.google.gson.JsonParser.parseReader(it).asJsonObject }
            for(mapping in listOf(refmap.getAsJsonObject("mappings"),refmap.getAsJsonObject("data").getAsJsonObject("searge"))) {
                val rotation=mapping.getAsJsonObject("com/bettercontent/nativeinventorytestsupport/diagnostics/NonfiniteRotationMixin")
                require(rotation.get("setYRot(F)V").asString == "Lnet/minecraft/world/entity/Entity;m_146922_(F)V" && rotation.get("setXRot(F)V").asString == "Lnet/minecraft/world/entity/Entity;m_146926_(F)V") { "Native rotation observers are unmapped" }
                val packets=mapping.getAsJsonObject("com/bettercontent/nativeinventorytestsupport/diagnostics/NativeClientPacketMixin")
                for((name,srg) in mapOf("handleContainerClick" to "m_5914_","handleUseItem" to "m_5760_","handlePlaceRecipe" to "m_7191_")) require(packets.get(name).asString.contains(";$srg(")) { "Native inbound observer $name is unmapped" }
            }
            for(name in listOf("NonfiniteRotationMixin","UntamedSpeciesObservationMixin","NativeClientPacketMixin")) jar.getInputStream(requireNotNull(jar.getEntry("com/bettercontent/nativeinventorytestsupport/diagnostics/$name.class"))).use { input ->
                ClassReader(input).accept(object:ClassVisitor(Opcodes.ASM9){
                    override fun visitMethod(access:Int,method:String?,descriptor:String?,signature:String?,exceptions:Array<out String>?):MethodVisitor=object:MethodVisitor(Opcodes.ASM9){
                        override fun visitAnnotation(descriptor:String,visible:Boolean):AnnotationVisitor? = if(descriptor=="Lorg/spongepowered/asm/mixin/injection/Inject;")object:AnnotationVisitor(Opcodes.ASM9){override fun visit(key:String?,value:Any?){require(!(key=="cancellable"&&value==true)){"Native observer can cancel gameplay"}}}else null
                        override fun visitMethodInsn(opcode:Int,owner:String,method:String,descriptor:String,isInterface:Boolean){require(method !in setOf("cancel","setReturnValue","setYRot","setXRot","m_146922_","m_146926_")){"Observer mutates native outcome/rotation"}}
                    }
                },ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
            }
            require(jar.entries().asSequence().filter { it.name.endsWith(".class") }.all { it.name.startsWith("com/bettercontent/nativeinventorytestsupport/") }) { "Non-fixture class in native support" }
        }
    }
}
tasks.named<Jar>("jar"){
    exclude("better_native_inventory_test_support.diagnostics.*")
    finalizedBy("reobfJar")
}
val verifyNativeBoundary by tasks.registering {
    dependsOn(tasks.named("reobfJar"))
    doLast {
        val allowed=setOf("JournalContainerRenderMixin","JournalGuiTextureMixin","JournalPanelRenderMixin","JournalDirtBackgroundMixin","JournalListBackgroundMixin","CreateWorldTabBarMixin","CreateWorldTabButtonMixin","JournalButtonTextMixin","EditBoxStyleAccessor")
        ZipFile(layout.buildDirectory.file("reobfJar/output.jar").get().asFile).use { jar ->
            val classes=jar.entries().asSequence().filter{it.name.endsWith(".class")}.toList()
            require(classes.none{it.name.contains("journaltestsupport")||it.name.contains("nativeinventorytestsupport")||it.name.substringAfterLast('/').startsWith("Storage")||it.name.substringAfterLast('/').startsWith("Portable")||it.name.contains("JournalMenu")||it.name.contains("JournalInventoryScreen")||it.name.contains("Surplus")||it.name.contains("BagFace")||it.name.contains("ForeignCrafting")}){"Retired inventory machinery or fixture leaked into production"}
            classes.filter{it.name.contains("/mixin/")}.forEach { entry ->
                require(entry.name.substringAfterLast('/').substringBefore('$').removeSuffix(".class") in allowed){"Unexpected runtime mixin ${entry.name}"}
                jar.getInputStream(entry).use { input ->
                    ClassReader(input).accept(object:ClassVisitor(Opcodes.ASM9){
                        override fun visitAnnotation(descriptor:String,visible:Boolean):AnnotationVisitor? {
                            if(descriptor!="Lorg/spongepowered/asm/mixin/Mixin;")return null
                            return object:AnnotationVisitor(Opcodes.ASM9){
                                override fun visitArray(name:String?):AnnotationVisitor? = if(name=="value")object:AnnotationVisitor(Opcodes.ASM9){
                                    override fun visit(name:String?,value:Any?){val target=(value as org.objectweb.asm.Type).internalName;require(!target.startsWith("net/minecraft/world/")&&!target.startsWith("net/minecraft/network/")&&!target.startsWith("net/p3pp3rf1y/")){"Gameplay/storage/network mixin target $target"}}
                                }else null
                            }
                        }
                    },ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
                }
            }
            require(jar.getEntry("journal-contract-manifest.json")==null){"Retired contract manifest shipped"}
        }
    }
}
val stageRuntimeJar by tasks.registering(Copy::class){
    dependsOn(tasks.named("reobfJar"), tasks.named("reobfTestSupportJar"));from(layout.buildDirectory.file("reobfJar/output.jar"));into(layout.buildDirectory.dir("libs"));rename{"better-journal-inventory-0.1.0.jar"}
}
tasks.named<Test>("test"){useJUnitPlatform()}
tasks.register("verifyFast"){dependsOn(tasks.named("compileJava"),tasks.named("processResources"))}
tasks.register("verifyFull"){dependsOn(tasks.named("verifyFast"),tasks.named("test"),verifyNativeBoundary,verifyTestSupportIsolation)}
tasks.withType<JavaCompile>().configureEach{options.release.set(17)}
