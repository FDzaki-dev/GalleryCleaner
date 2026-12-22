// Menulis classpath debug :app untuk SpotBugs, ArchUnit, dan detekt bertipe tanpa mengubah build utama.
// projectsEvaluated dipakai karena konfigurasi variant Android baru terbentuk setelah evaluasi proyek.
gradle.projectsEvaluated {
    val app = rootProject.project(":app")
    val jenis = Attribute.of("artifactType", String::class.java)
    val berkas = app.configurations.getByName("debugCompileClasspath").incoming
        .artifactView { attributes.attribute(jenis, "android-classes-jar") }.files
    val keluaran = app.layout.buildDirectory.file("laporan/classpath.txt")
    app.tasks.register("tulisClasspath") {
        dependsOn(berkas)
        doLast {
            val tujuan = keluaran.get().asFile
            tujuan.parentFile.mkdirs()
            tujuan.writeText(berkas.joinToString("\n") { it.absolutePath } + "\n")
        }
    }
}
