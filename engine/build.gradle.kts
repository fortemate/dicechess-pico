plugins {
    scala
    `java-library`
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(17)) }

dependencies {
    implementation(libs.scala.library)
    implementation(libs.dicechess.engine)
}

tasks.withType<ScalaCompile>().configureEach {
    scalaCompileOptions.additionalParameters = listOf("-release:17", "-language:strictEquality", "-Yexplicit-nulls")
}

configurations.configureEach {
    if (name == "compileClasspath" || name == "runtimeClasspath") {
        resolutionStrategy.activateDependencyLocking()
    }
}
