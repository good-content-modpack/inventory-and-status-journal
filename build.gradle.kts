plugins {
    id("net.minecraftforge.gradle") version "6.0.54"
    id("org.spongepowered.mixin") version "0.7.38"
}

mixin {
    add(sourceSets.main.get(), "better_content_journal_ui.refmap.json")
    config("better_content_journal_ui.mixins.json")
}

group = "com.bettercontent"
version = "0.1.0"
base { archivesName.set("better-content-journal-ui") }
java { toolchain.languageVersion.set(JavaLanguageVersion.of(17)) }

minecraft { mappings("official", "1.20.1") }

repositories { maven("https://cursemaven.com") }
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
    compileOnly(fg.deobf("curse.maven:configurable-ui-custom-inventory-layout-with-web-1661049:8791026"))
    compileOnly(files(
        ownedJar("rpg-stats", "rpg-stats-1.0.1.jar"),
        ownedJar("systemic-salience", "systemic-salience-0.1.1.jar"),
        ownedJar("downed-player-revival", "downed-player-revival-1.0.0.jar"),
        ownedJar("better-content-fixes", "better-content-fixes-0.1.9.jar"),
    ))
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
}

tasks.named<Jar>("jar") { finalizedBy("reobfJar") }
val stageRuntimeJar by tasks.registering(Copy::class) {
    dependsOn(tasks.named("reobfJar"))
    from(layout.buildDirectory.file("reobfJar/output.jar"))
    into(layout.buildDirectory.dir("libs"))
    rename { "better-content-journal-ui-0.1.0.jar" }
}
tasks.register("verifyFast") { dependsOn(tasks.named("compileJava"), tasks.named("processResources")) }
tasks.register("verifyFull") { dependsOn(tasks.named("verifyFast"), tasks.named("reobfJar")) }
tasks.withType<JavaCompile>().configureEach { options.release.set(17) }
