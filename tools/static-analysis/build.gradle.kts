import io.gitlab.arturbosch.detekt.Detekt

// detekt 1.23.6 dipilih karena dikompilasi dengan Kotlin 1.9.23 / Gradle 8.7 /
// JDK 17 — pasangan paling dekat dengan proyek ini (Kotlin 1.9.24, AGP 8.5.0,
// JDK 17). Versi 1.23.7+ dikompilasi dengan Kotlin 2.x, tidak dipakai.
plugins {
    java
    id("io.gitlab.arturbosch.detekt") version "1.23.6"
}

// Folder ini berada di <root>/tools/static-analysis, jadi root repositori = ../..
val repoRoot: File = rootDir.resolve("../..").canonicalFile

detekt {
    // Timpa bawaan detekt, bukan menggantikannya (lihat config/detekt/detekt.yml).
    buildUponDefaultConfig = true
    config.setFrom(repoRoot.resolve("config/detekt/detekt.yml"))
    source.setFrom(repoRoot.resolve("app/src/main/java"))

    // NON-BLOCKING: temuan dilaporkan, tidak pernah menggagalkan task/build.
    ignoreFailures = true
}

tasks.withType<Detekt>().configureEach {
    reports {
        html.required.set(true)
        xml.required.set(true)
        txt.required.set(true)
        sarif.required.set(true)
    }
}

// ---- Gerbang validasi (detekt bertipe, SpotBugs, ArchUnit). Dipakai .github/scripts/analisis.sh ----

val spotbugsCli = configurations.create("spotbugsCli")

fun classpathAplikasi(): List<String> =
    providers.gradleProperty("fileClasspath").orNull
        ?.let { file(it).readLines().filter(String::isNotBlank) }
        ?: emptyList()

dependencies {
    "spotbugsCli"("com.github.spotbugs:spotbugs:4.8.6")
    testImplementation("com.tngtech.archunit:archunit:1.3.0")
    testImplementation("junit:junit:4.13.2")
    // ArchUnit memerlukan classpath aplikasi untuk mengenali hierarki kelas (mis. ListenableWorker).
    testRuntimeOnly(files(classpathAplikasi()))
}

tasks.register<Detekt>("detektTipe") {
    buildUponDefaultConfig = true
    ignoreFailures = true
    jvmTarget = "17"
    config.setFrom(repoRoot.resolve("config/detekt/detekt.yml"))
    setSource(files(repoRoot.resolve("app/src/main/java")))
    include("**/*.kt")
    classpath.setFrom(classpathAplikasi())
    reports.sarif.outputLocation.set(layout.buildDirectory.file("reports/detekt/detektTipe.sarif"))
}

tasks.register<JavaExec>("spotbugs") {
    classpath = spotbugsCli
    mainClass.set("edu.umd.cs.findbugs.FindBugs2")
    val laporan = layout.buildDirectory.file("reports/spotbugs/spotbugs.sarif").get().asFile
    val daftarClasspath = providers.gradleProperty("fileClasspath").orNull
    val dirKelas = providers.gradleProperty("dirKelas").orNull
    doFirst { laporan.parentFile.mkdirs() }
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "-effort:max", "-exclude", repoRoot.resolve("config/spotbugs/exclude.xml").absolutePath, "-sarif", "-output", laporan.absolutePath,
            "-auxclasspathFromFile", requireNotNull(daftarClasspath),
            requireNotNull(dirKelas),
        )
    })
}

tasks.test {
    useJUnit()
    providers.gradleProperty("dirKelas").orNull?.let { systemProperty("dirKelas", it) }
    providers.gradleProperty("dirKelas").orNull?.let { inputs.dir(it) }
}
