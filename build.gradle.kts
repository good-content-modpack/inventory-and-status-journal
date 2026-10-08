import java.util.zip.ZipFile
import java.util.jar.Manifest
import com.google.gson.JsonParser
import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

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

repositories {
    mavenCentral()
    maven("https://cursemaven.com")
}
fun ownedJar(repository: String, artifact: String): java.io.File {
    val staged = providers.environmentVariable("BC_CUSTOM_MOD_JAR_DIR").orNull
    val jar = if (staged == null) file("../$repository/build/libs/$artifact") else file(staged).resolve(artifact)
    require(jar.isFile) { "Missing custom-mod dependency $jar" }
    return jar
}

dependencies {
    minecraft("net.minecraftforge:forge:1.20.1-47.4.22")
    compileOnly(fg.deobf("curse.maven:curios-api-309927:6418456"))
    compileOnly(fg.deobf("curse.maven:sophisticated-backpacks-422301:7916619"))
    compileOnly(fg.deobf("curse.maven:sophisticated-core-618298:7916595"))
    compileOnly(fg.deobf("curse.maven:diet-443570:4813904"))
    compileOnly(fg.deobf("curse.maven:emi-580555:8081375"))
    compileOnly(fg.deobf("curse.maven:fancymenu-367706:7256735"))
    compileOnly(files(
        ownedJar("better-rpg-progression", "better-rpg-progression-1.0.1.jar"),
        ownedJar("better-survival-physiology", "better-survival-physiology-0.1.1.jar"),
        ownedJar("better-deaths-door", "better-deaths-door-1.0.0.jar"),
        ownedJar("better-compat-fixes", "better-compat-fixes-0.1.9.jar"),
        ownedJar("better-gameplay-notices", "better-gameplay-notices-1.0.0.jar"),
    ))
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// Destructive probes and the scripted client bridge are fixture-only, never production content.
val testSupport = sourceSets.create("testSupport") {
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    runtimeClasspath += output + compileClasspath
}
configurations[testSupport.implementationConfigurationName].extendsFrom(configurations.implementation.get())
configurations[testSupport.compileOnlyConfigurationName].extendsFrom(configurations.compileOnly.get())
configurations[testSupport.annotationProcessorConfigurationName].extendsFrom(configurations.annotationProcessor.get())
dependencies {
    add(testSupport.compileOnlyConfigurationName, fg.deobf("curse.maven:untamed-wilds-au-naturel-1399279:7441092"))
}
mixin { add(testSupport, "better_journal_test_support.diagnostics.refmap.json") }
sourceSets.test.get().compileClasspath += testSupport.output
sourceSets.test.get().runtimeClasspath += testSupport.output
val testSupportJar by tasks.registering(Jar::class) {
    archiveFileName.set("better-journal-test-support.jar")
    from(testSupport.output)
    // MixinGradle decorates every Jar task, including with the MAIN refmap: isolate both directions.
    exclude("better_journal_inventory.mixins.json", "better_journal_inventory.refmap.json")
    doFirst { manifest.attributes["MixinConfigs"] = "better_journal_test_support.diagnostics.mixins.json" }
}
reobf {
    create("testSupportJar") {
        // FART needs the custom menu/screen hierarchy to map inherited Minecraft calls.
        // Without main output these compile but fail in a real SRG runtime with NoSuchMethodError.
        libraries.from(sourceSets.main.get().output, sourceSets.main.get().compileClasspath, testSupport.compileClasspath)
    }
}
testSupportJar { finalizedBy("reobfTestSupportJar") }
val verifyTestSupportIsolation by tasks.registering {
    dependsOn(tasks.named("jar"), testSupportJar, tasks.named("reobfTestSupportJar"))
    doLast {
        val production = zipTree(tasks.named<Jar>("jar").get().archiveFile.get())
        require(production.matching { include("com/bettercontent/journaltestsupport/**", "**/JournalParityProbe*", "journal-contract-manifest.json", "better_journal_test_support.diagnostics.*") }.isEmpty) {
            "Test-only journal machinery leaked into the production JAR"
        }
        ZipFile(tasks.named<Jar>("jar").get().archiveFile.get().asFile).use { jar ->
            val manifest = jar.getInputStream(requireNotNull(jar.getEntry("META-INF/MANIFEST.MF"))).use { Manifest(it) }
            require(manifest.mainAttributes.getValue("MixinConfigs") == "better_journal_inventory.mixins.json") { "Production manifest changed or references fixture diagnostics" }
        }
        val helper = zipTree(testSupportJar.get().archiveFile.get())
        require(testSupportJar.get().manifest.attributes["MixinConfigs"] == "better_journal_test_support.diagnostics.mixins.json") { "Support JAR must declare ONLY its isolated fixture diagnostics" }
        ZipFile(testSupportJar.get().archiveFile.get().asFile).use { jar ->
            val runtimeManifest = jar.getInputStream(requireNotNull(jar.getEntry("META-INF/MANIFEST.MF"))).use { Manifest(it) }
            require(runtimeManifest.mainAttributes.getValue("MixinConfigs") == "better_journal_test_support.diagnostics.mixins.json") { "Runtime support manifest is not solely fixture diagnostics" }
            require(jar.getEntry("better_journal_inventory.mixins.json") == null && jar.getEntry("better_journal_inventory.refmap.json") == null) { "Support JAR includes production mixin config/refmap" }
            val config = jar.getInputStream(requireNotNull(jar.getEntry("better_journal_test_support.diagnostics.mixins.json"))).reader().use { JsonParser.parseReader(it).asJsonObject }
            require(config.get("refmap").asString == "better_journal_test_support.diagnostics.refmap.json") { "Fixture config uses wrong refmap" }
            require(config.getAsJsonArray("mixins").map { it.asString } == listOf("NonfiniteRotationMixin", "UntamedSpeciesObservationMixin")) { "Unexpected fixture mixin targets" }
            val refmap = jar.getInputStream(requireNotNull(jar.getEntry("better_journal_test_support.diagnostics.refmap.json"))).reader().use { JsonParser.parseReader(it).asJsonObject }
            val rotationMixin = "com/bettercontent/journaltestsupport/diagnostics/NonfiniteRotationMixin"
            val nativeTargets = mapOf("setYRot(F)V" to "Lnet/minecraft/world/entity/Entity;m_146922_(F)V", "setXRot(F)V" to "Lnet/minecraft/world/entity/Entity;m_146926_(F)V")
            for (mappings in listOf(refmap.getAsJsonObject("mappings"), refmap.getAsJsonObject("data").getAsJsonObject("searge"))) {
                val targets = requireNotNull(mappings.getAsJsonObject(rotationMixin)) { "Missing native fixture rotation refmap" }
                nativeTargets.forEach { (named, runtime) -> require(targets.get(named)?.asString == runtime) { "Unmapped/wrong native fixture target $named: ${targets.get(named)} (expected $runtime)" } }
            }
            val injectionTargets = mutableSetOf<String>()
            jar.getInputStream(requireNotNull(jar.getEntry("$rotationMixin.class"))).use { input ->
                ClassReader(input).accept(object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitMethod(access: Int, name: String?, descriptor: String?, signature: String?, exceptions: Array<out String>?): MethodVisitor = object : MethodVisitor(Opcodes.ASM9) {
                        override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? {
                            if (descriptor != "Lorg/spongepowered/asm/mixin/injection/Inject;") return null
                            return object : AnnotationVisitor(Opcodes.ASM9) {
                                override fun visit(name: String?, value: Any?) {
                                    require(!(name == "remap" && value == false) && !(name == "cancellable" && value == true)) { "Native fixture observer disables remapping or cancels native code" }
                                }
                                override fun visitArray(name: String?): AnnotationVisitor? = if (name == "method") object : AnnotationVisitor(Opcodes.ASM9) {
                                    override fun visit(name: String?, value: Any?) { injectionTargets.add(value as String) }
                                } else null
                            }
                        }
                    }
                }, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
            }
            require(injectionTargets == nativeTargets.keys) { "Missing/unexpected compiled native fixture entry targets: $injectionTargets" }
            val speciesTargets = mutableSetOf<String>()
            val speciesMethods = mutableSetOf<String>()
            var speciesStaticEntry = false
            var speciesOwnMethodUnmapped = false
            jar.getInputStream(requireNotNull(jar.getEntry("com/bettercontent/journaltestsupport/diagnostics/UntamedSpeciesObservationMixin.class"))).use { input ->
                ClassReader(input).accept(object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? =
                        if (descriptor == "Lorg/spongepowered/asm/mixin/Mixin;") object : AnnotationVisitor(Opcodes.ASM9) {
                            override fun visitArray(name: String?): AnnotationVisitor? = if (name == "targets") object : AnnotationVisitor(Opcodes.ASM9) {
                                override fun visit(name: String?, value: Any?) { speciesTargets.add(value as String) }
                            } else null
                        } else null
                    override fun visitMethod(access: Int, name: String?, descriptor: String?, signature: String?, exceptions: Array<out String>?): MethodVisitor {
                        if (name == "journalObserveMissingSpecies") {
                            require(descriptor == "(Lnet/minecraft/world/entity/EntityType;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V" && access and Opcodes.ACC_STATIC != 0) { "Wrong native species observer entry shape" }
                            speciesStaticEntry = true
                        }
                        return object : MethodVisitor(Opcodes.ASM9) {
                            override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? =
                                if (descriptor == "Lorg/spongepowered/asm/mixin/injection/Inject;") object : AnnotationVisitor(Opcodes.ASM9) {
                                    override fun visit(name: String?, value: Any?) {
                                        if (name == "remap" && value == false) speciesOwnMethodUnmapped = true
                                        require(!(name == "cancellable" && value == true)) { "Species observer cancels native lookup" }
                                    }
                                    override fun visitArray(name: String?): AnnotationVisitor? = if (name == "method") object : AnnotationVisitor(Opcodes.ASM9) {
                                        override fun visit(name: String?, value: Any?) { speciesMethods.add(value as String) }
                                    } else null
                                } else null
                        }
                    }
                }, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
            }
            require(speciesTargets == setOf("untamedwilds.util.EntityUtils") && speciesMethods == setOf("getNumberOfSpecies") && speciesStaticEntry && speciesOwnMethodUnmapped) { "Wrong optional native species diagnostic target/mapping" }
            require(jar.getEntry("pack.mcmeta") != null) { "Fixture support lacks resource-pack metadata and will block client startup" }
            val classes = jar.entries().asSequence().filter { it.name.endsWith(".class") }.toList()
            require(classes.all { it.name.startsWith("com/bettercontent/journaltestsupport/") }) { "Support JAR has classes outside its exclusive fixture package" }
            val inherited = setOf("getSlot", "clicked", "getCarried", "setCarried", "broadcastChanges", "broadcastFullState", "slotsChanged", "getMenu")
            classes.forEach { entry ->
                jar.getInputStream(entry).use { input ->
                    ClassReader(input).accept(object : ClassVisitor(Opcodes.ASM9) {
                        override fun visitMethod(access: Int, name: String?, descriptor: String?, signature: String?, exceptions: Array<out String>?): MethodVisitor = object : MethodVisitor(Opcodes.ASM9) {
                            override fun visitMethodInsn(opcode: Int, owner: String, name: String, descriptor: String, isInterface: Boolean) {
                                if (entry.name.startsWith("com/bettercontent/journaltestsupport/diagnostics/") && owner == "net/minecraft/world/entity/Entity") {
                                    require(name !in setOf("getYRot", "getXRot", "getId", "getUUID", "getType", "position", "level")) { "Unmapped native observer getter in ${entry.name}: $owner.$name$descriptor" }
                                    require(name !in setOf("setYRot", "setXRot", "m_146922_", "m_146926_")) { "Fixture observer calls a native rotation setter" }
                                }
                                require(!(owner.startsWith("com/bettercontent/betterjournalinventory/") && name in inherited)) { "Unmapped inherited Minecraft call in ${entry.name}: $owner.$name" }
                            }
                            override fun visitFieldInsn(opcode: Int, owner: String, name: String, descriptor: String) {
                                require(!(owner == "com/bettercontent/betterjournalinventory/JournalMenu" && name == "slots")) { "Unmapped inherited Minecraft field in ${entry.name}: $owner.$name" }
                            }
                        }
                    }, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
                }
            }
        }
        require(helper.matching { include("**/JournalMenu.class", "**/JournalUi.class", "**/mixin/**") }.isEmpty) {
            "Test-support JAR must not replace production implementations"
        }
    }
}
// MixinGradle can include each source set's generated refmap in every Jar. Never ship fixture wiring.
tasks.named<Jar>("jar") {
    exclude("better_journal_test_support.diagnostics.*")
    finalizedBy("reobfJar")
}
val stageRuntimeJar by tasks.registering(Copy::class) {
    dependsOn(tasks.named("reobfJar"), tasks.named("reobfTestSupportJar"))
    from(layout.buildDirectory.file("reobfJar/output.jar"))
    into(layout.buildDirectory.dir("libs"))
    rename { "better-journal-inventory-0.1.0.jar" }
}
val verifyRuntimeMappings by tasks.registering {
    dependsOn(tasks.named("reobfJar"))
    doLast {
        val descriptors = setOf("(ILnet/minecraft/world/item/ItemStack;)Z", "(Lnet/minecraft/world/item/Item;)I", "(Ljava/util/Set;)Z", "(Ljava/util/function/Predicate;)Z")
        val seen = mutableSetOf<String>()
        ZipFile(layout.buildDirectory.file("reobfJar/output.jar").get().asFile).use { jar ->
            val entry = jar.getEntry("com/bettercontent/betterjournalinventory/mixin/InventoryFaceMixin.class")
            jar.getInputStream(entry).use { input ->
                ClassReader(input).accept(object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitMethod(access: Int, name: String?, descriptor: String?, signature: String?, exceptions: Array<out String>?): MethodVisitor? {
                        if (descriptor in descriptors) {
                            require(name != null && name.startsWith("m_") && name.endsWith("_")) { "Unmapped Container default override: $name$descriptor" }
                            seen.add(descriptor!!)
                        }
                        return null
                    }
                }, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
            }
        }
        require(seen == descriptors) { "Missing mapped full-storage Container overrides: ${descriptors - seen}" }
    }
}
tasks.register("verifyFast") { dependsOn(tasks.named("compileJava"), tasks.named("processResources")) }
tasks.named<Test>("test") { useJUnitPlatform() }
tasks.register("verifyFull") { dependsOn(tasks.named("verifyFast"), tasks.named("test"), tasks.named("reobfJar"), verifyTestSupportIsolation, verifyRuntimeMappings, tasks.named("reobfTestSupportJar")) }
tasks.withType<JavaCompile>().configureEach { options.release.set(17) }
