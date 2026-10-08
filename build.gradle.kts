import java.util.zip.ZipFile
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
sourceSets.test.get().compileClasspath += testSupport.output
sourceSets.test.get().runtimeClasspath += testSupport.output
val testSupportJar by tasks.registering(Jar::class) {
    archiveFileName.set("better-journal-test-support.jar")
    from(testSupport.output)
    // MixinGradle decorates every Jar task; the fixture helper must not redeclare production mixins.
    doFirst { manifest.attributes.remove("MixinConfigs") }
}
reobf {
    create("testSupportJar") {
        // FART needs the custom menu/screen hierarchy to map inherited Minecraft calls.
        // Without main output these compile but fail in a real SRG runtime with NoSuchMethodError.
        libraries.from(sourceSets.main.get().output, sourceSets.main.get().compileClasspath)
    }
}
testSupportJar { finalizedBy("reobfTestSupportJar") }
val verifyTestSupportIsolation by tasks.registering {
    dependsOn(tasks.named("jar"), testSupportJar, tasks.named("reobfTestSupportJar"))
    doLast {
        val production = zipTree(tasks.named<Jar>("jar").get().archiveFile.get())
        require(production.matching { include("com/bettercontent/journaltestsupport/**", "**/JournalParityProbe*", "journal-contract-manifest.json") }.isEmpty) {
            "Test-only journal machinery leaked into the production JAR"
        }
        val helper = zipTree(testSupportJar.get().archiveFile.get())
        require(!testSupportJar.get().manifest.attributes.containsKey("MixinConfigs")) { "Support JAR redeclares production mixins" }
        ZipFile(testSupportJar.get().archiveFile.get().asFile).use { jar ->
            require(jar.getEntry("pack.mcmeta") != null) { "Fixture support lacks resource-pack metadata and will block client startup" }
            val classes = jar.entries().asSequence().filter { it.name.endsWith(".class") }.toList()
            require(classes.all { it.name.startsWith("com/bettercontent/journaltestsupport/") }) { "Support JAR has classes outside its exclusive fixture package" }
            val inherited = setOf("getSlot", "clicked", "getCarried", "setCarried", "broadcastChanges", "broadcastFullState", "slotsChanged", "getMenu")
            classes.forEach { entry ->
                jar.getInputStream(entry).use { input ->
                    ClassReader(input).accept(object : ClassVisitor(Opcodes.ASM9) {
                        override fun visitMethod(access: Int, name: String?, descriptor: String?, signature: String?, exceptions: Array<out String>?): MethodVisitor = object : MethodVisitor(Opcodes.ASM9) {
                            override fun visitMethodInsn(opcode: Int, owner: String, name: String, descriptor: String, isInterface: Boolean) {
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
tasks.named<Jar>("jar") { finalizedBy("reobfJar") }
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
