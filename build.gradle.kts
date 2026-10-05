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

tasks.named<Jar>("jar") { finalizedBy("reobfJar") }
val stageRuntimeJar by tasks.registering(Copy::class) {
    dependsOn(tasks.named("reobfJar"))
    from(layout.buildDirectory.file("reobfJar/output.jar"))
    into(layout.buildDirectory.dir("libs"))
    rename { "better-journal-inventory-0.1.0.jar" }
}
tasks.register("verifyFast") { dependsOn(tasks.named("compileJava"), tasks.named("processResources")) }
tasks.named<Test>("test") { useJUnitPlatform() }
tasks.register("verifyFull") { dependsOn(tasks.named("verifyFast"), tasks.named("test"), tasks.named("reobfJar")) }
tasks.withType<JavaCompile>().configureEach { options.release.set(17) }
