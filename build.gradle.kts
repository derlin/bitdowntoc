import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.js.dsl.ExperimentalDistributionDsl
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnResolution
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootEnvSpec

plugins {
    kotlin("multiplatform") version "2.5.0"
    id("com.gorylenko.gradle-git-properties") version "4.0.2"
    id("org.gradlewebtools.minify") version "2.1.1"
    `maven-publish`
}

group = "ch.derlin"
version = "2.3.3-SNAPSHOT" // x-release-please-version

repositories {
    mavenCentral()
}

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_1_8
        }
        testRuns["test"].executionTask.configure {
            useJUnitPlatform()
        }

        // https://stackoverflow.com/a/61433514
        tasks.named<org.gradle.jvm.tasks.Jar>("jvmJar") {
            duplicatesStrategy = DuplicatesStrategy.WARN
            manifest {
                attributes["Main-Class"] = "ch.derlin.bitdowntoc.MainKt"
            }
            from(configurations.named("jvmRuntimeClasspath").map { cp ->
                cp.map { if (it.isDirectory) it else zipTree(it) }
            })
        }
    }
    js {
        outputModuleName = "bitdowntoc" // name of the generated .js file
        browser {
            binaries.executable()
            @OptIn(ExperimentalDistributionDsl::class)
            distribution {
                outputDirectory = file("$projectDir/build/web")
            }
        }
    }

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test-common"))
            implementation(kotlin("test-annotations-common"))
        }
        jvmMain {
            dependencies {
                implementation("com.github.ajalt.clikt:clikt:5.2.1")
            }
            resources.srcDir(project.layout.buildDirectory.dir("version"))
        }
        jvmTest.dependencies {
            implementation(kotlin("test-junit5"))
            implementation("org.junit.jupiter:junit-jupiter-api:5.14.5")
            runtimeOnly("org.junit.jupiter:junit-jupiter-engine:5.14.5")
            runtimeOnly("org.junit.platform:junit-platform-launcher:1.14.5")
            implementation("com.willowtreeapps.assertk:assertk-jvm:0.28.1")
        }
        jsMain {
            // build/css populated via minification, see minification task
            resources.srcDir("$projectDir/build/css")
        }
        jsTest.dependencies {
            implementation(kotlin("test-js"))
        }
    }
}

// The JS test tools pin vulnerable versions of these packages. None of them ends up in the web bundle.
plugins.withType<YarnPlugin> {
    the<YarnRootEnvSpec>().resolutions.addAll(
        mapOf(
            "**/mocha/diff" to "8.0.3",
            "**/mocha/glob" to "14.0.6",
            "**/mocha/minimatch" to "11.0.31",
            "**/mocha/serialize-javascript" to "7.1.3",
            "**/karma-webpack/minimatch" to "11.0.31",
        ).map { (path, version) -> YarnResolution(path).apply { include(version) } }
    )
}

// Minify the CSS
// For it to work: (a) move the CSS file outside of resources (so it isn't copied to the prod bundle),
// (b) add the minification output task to the jsMain.resources.srcSets, (c) ensure the build/css output
// is generated *before* JS process resources.
minification {
    css {
        srcDir = project.file("$projectDir/src/jsMain/css")
        dstDir = project.file("$projectDir/build/css")
    }
}
tasks.named("jsProcessResources") {
    dependsOn += "cssMinify"
}


gitProperties {
    // It is currently not possible to read properties files from JS, so only do this in JVM
    gitPropertiesResourceDir.set(project.layout.buildDirectory.dir("version"))
    keys = listOf(
        "git.build.version",
        "git.branch",
        "git.commit.id",
        "git.commit.message.short",
        "git.commit.time",
        "git.dirty"
    )
}
tasks.named("jvmProcessResources").configure { dependsOn("generateGitProperties") }

tasks.register("bitdowntoc") {
    dependsOn("generateGitProperties", "jvmJar", "jsBrowserDistribution")
}

publishing {
    publications {
        create<MavenPublication>("default") {
            //from(components["java"])
        }
    }

    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/derlin/bitdowntoc")
            credentials {
                username = System.getenv("GITHUB_ACTOR")
                password = System.getenv("GITHUB_TOKEN")
            }
        }
    }
}
