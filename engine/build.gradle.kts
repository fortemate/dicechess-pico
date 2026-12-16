plugins {
    scala
    `java-library`
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(17)) }

val rules = rootProject.file("upstream/dicechess-engine")
require(rules.resolve("shared-rules").isDirectory) {
    "Run git submodule update --init first"
}
sourceSets.main {
    scala.srcDirs(
        rules.resolve("shared-rules/src/main/scala"),
        rules.resolve("shared/src/main/scala"),
        rules.resolve("jvm/src/main/scala/dicechess/engine/jvmapi"),
        rules.resolve("jvm/src/main/scala/dicechess/engine/search")
    )
    // Use the JVM bot ID normalization without pulling in the desktop ONNX backends.
    scala.exclude("OnnxEvalSearch.scala", "OnnxExpectimaxSearch.scala")
}

dependencies { implementation("org.scala-lang:scala3-library_3:3.10.1") }

tasks.withType<ScalaCompile>().configureEach {
    scalaCompileOptions.additionalParameters = listOf("-release:17", "-language:strictEquality", "-Yexplicit-nulls")
}
