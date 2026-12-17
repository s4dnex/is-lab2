import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    java
    alias(libs.plugins.spring.boot)
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(platform(SpringBootPlugin.BOM_COORDINATES))

    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.security)
    implementation(libs.spring.security.oauth2.jose)
    implementation(libs.eclipse.link)
    implementation(libs.postgresql)
    implementation(libs.zxing.core)
    implementation(libs.zxing.javase)
    implementation(libs.spring.boot.starter.actuator)

    compileOnly(libs.lombok)
    annotationProcessor(platform(SpringBootPlugin.BOM_COORDINATES))
    annotationProcessor(libs.lombok)

    testImplementation(libs.spring.boot.starter.test)
    testRuntimeOnly(libs.junit.platform.launcher)
}

configurations.all {
    exclude(group = "org.springframework.boot", module = "spring-boot-hibernate")
    exclude(group = "org.hibernate.orm")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(libs.versions.java.get())
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-parameters")
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    enabled = false
}

val frontendBuild = layout.projectDirectory.dir("../frontend/.output/public")

tasks.processResources {
    from(frontendBuild) {
        into("static")
    }
}

tasks.register<JavaExec>("generateImportSamples") {
    group = "application"
    description = "Writes sample import files (PNG with a QR code, and the JSON beside it) to ../jmeter/files"
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "sadnex.is.util.ImportSamples"
    args(
        layout.projectDirectory
            .dir("../jmeter/files")
            .asFile.absolutePath,
    )
}
