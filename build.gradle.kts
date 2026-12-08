import org.gradle.api.Task
import org.gradle.api.file.RegularFile
import org.gradle.api.tasks.TaskProvider
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.net.URI

plugins {
    kotlin("jvm") version "2.4.20"
}

group = "eradication"
version = "1.0.0"

repositories {
    mavenCentral()
}

val mindustryVersion: String = providers.gradleProperty("mindustryVersion").getOrElse("160.8")
val dependenciesJar: RegularFile = layout.projectDirectory.file("libs/dependencies.jar")

val downloadDependencies: TaskProvider<Task> = tasks.register("downloadDependencies") {
    description = "Downloads Mindustry v$mindustryVersion dependencies.jar when it is missing."
    outputs.file(dependenciesJar)
    outputs.upToDateWhen { dependenciesJar.asFile.length() > 0L }

    doLast {
        val output = dependenciesJar.asFile

        if(output.exists() && output.length() > 0L) return@doLast

        output.parentFile.mkdirs()

        val url = URI.create(
            "https://github.com/Anuken/Mindustry/releases/download/v$mindustryVersion/dependencies.jar"
        ).toURL()

        logger.lifecycle("Downloading $url")

        val connection = url.openConnection()

        connection.connectTimeout = 30_000
        connection.readTimeout = 60_000

        connection.getInputStream().use { input ->
            output.outputStream().use { outputStream -> input.copyTo(outputStream) }
        }
    }
}

dependencies {
    compileOnly(files(dependenciesJar))
    testImplementation(files(dependenciesJar))
    implementation(kotlin("stdlib"))
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(17)
}

tasks.withType<KotlinCompile>().configureEach {
    dependsOn(downloadDependencies)
}

tasks.processResources {
    from("LICENSE")
    from("THIRD_PARTY_NOTICES.md")
    from("LICENSES") { into("LICENSES") }
}

tasks.jar {
    archiveFileName.set("PrideLasers.jar")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE

    from({
        configurations.runtimeClasspath.get().map { t -> if(t.isDirectory) t else zipTree(t) }
    }){
        exclude("META-INF/MANIFEST.MF")
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
        exclude("module-info.class", "META-INF/versions/**/module-info.class")
    }
}

tasks.test {
    useJUnitPlatform()
}
