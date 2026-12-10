//import com.github.gradle.node.npm.task.NpmTask
import com.github.spotbugs.snom.Confidence
import com.github.spotbugs.snom.Effort
import java.security.SecureRandom
import java.util.Base64
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    java
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
    pmd                                               // Java Static Analysis
    id("com.github.spotbugs") version "6.5.15"        // Java Static Analysis
    checkstyle                                        // Java Static Analysis
    id("com.github.node-gradle.node") version "7.1.0" // Typescript/Javascript Static Analysis
    jacoco                                              // Java test coverage
}

group = "org.example"
version = "0.0.1-SNAPSHOT"
description = "backend"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }

}

sourceSets {
    main {
        java.srcDirs(
            "backend/src/main/java",
        )
        resources.srcDirs("backend/src/main/resources")
    }

    test {
        java.srcDirs("backend/src/test/java")
        resources.srcDirs("backend/src/test/resources")
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-restclient")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    runtimeOnly("org.postgresql:postgresql")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("io.rest-assured:rest-assured:6.3.0")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    runtimeOnly("com.h2database:h2")
    implementation("org.springframework.boot:spring-boot-starter-actuator")

    spotbugs("com.github.spotbugs:spotbugs:4.10.5")
    spotbugsPlugins("com.h3xstream.findsecbugs:findsecbugs-plugin:1.14.0")
    compileOnly("com.github.spotbugs:spotbugs-annotations:4.10.5")
}

tasks.withType<Test> {
    useJUnitPlatform()
}

jacoco {
    toolVersion = "0.8.13"
}

// Full production-code report, including comments.
tasks.jacocoTestReport {
    dependsOn(tasks.test)

    reports {
        xml.required.set(true)
        html.required.set(true)
        html.outputLocation.set(
            layout.buildDirectory.dir("reports/jacoco/full/html")
        )
    }
}

// Full production-code coverage: warn below 70%, without failing.
val jacocoFullCoverageWarning =
    tasks.register<JacocoCoverageVerification>("jacocoFullCoverageWarning") {
        group = "verification"
        description = "Checks full coverage and warns below 70%."

        dependsOn(tasks.jacocoTestReport)
        executionData(tasks.test.get())
        sourceSets(sourceSets.main.get())

        violationRules {
            isFailOnViolation = false

            rule {
                element = "BUNDLE"

                limit {
                    counter = "LINE"
                    value = "COVEREDRATIO"
                    minimum = "0.70".toBigDecimal()
                }
            }
        }
    }

val serviceCoverageClasses = sourceSets.main.map { main ->
    main.output.classesDirs.asFileTree.matching {
        exclude("org/example/backend/comments/**")
    }
}

// Report for service coverage excluding comments.
val jacocoServiceTestReport =
    tasks.register<JacocoReport>("jacocoServiceTestReport") {
        group = "verification"
        description = "Reports service coverage excluding comments."

        dependsOn(tasks.test)
        executionData(tasks.test.get())
        sourceDirectories.setFrom(sourceSets.main.get().allJava.srcDirs)
        classDirectories.setFrom(serviceCoverageClasses)

        reports {
            xml.required.set(true)
            html.required.set(true)
            html.outputLocation.set(
                layout.buildDirectory.dir("reports/jacoco/services/html")
            )
        }
    }

// Enforced gate: remaining services must reach 70% combined coverage.
tasks.jacocoTestCoverageVerification {
    dependsOn(jacocoServiceTestReport)

    classDirectories.setFrom(serviceCoverageClasses)

    violationRules {
        isFailOnViolation = true

        rule {
            element = "BUNDLE"

            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = "0.70".toBigDecimal()
            }
        }
    }
}
sourceSets {
    main {
        java.setSrcDirs(listOf("backend/src/main/java"))
        resources.setSrcDirs(listOf("backend/src/main/resources"))
    }

    test {
        java.setSrcDirs(listOf("backend/src/test/java"))
        resources.setSrcDirs(listOf("backend/src/test/resources"))
    }
}

pmd {
    ruleSetFiles = files("config/pmd/ruleset.xml")
    isIgnoreFailures = false
}

spotbugs {
    ignoreFailures = false
    showStackTraces = true
    showProgress = true
    effort = Effort.DEFAULT
    reportLevel = Confidence.DEFAULT
    visitors = listOf("FindSqlInjection", "SwitchFallthrough")
    omitVisitors = listOf("FindNonShortCircuit")
    chooseVisitors = listOf("-FindNonShortCircuit", "+TestASM")
    reportsDir = file("$buildDir/spotbugs")
//    includeFilter = file("config/spotbugs/include.xml")
//    excludeFilter = file("config/spotbugs/exclude.xml")
//    baselineFile = file("config/spotbugs/baseline.xml")
//    onlyAnalyze = listOf("com.foobar.MyClass", "com.foobar.mypkg.*")
    maxHeapSize = "1g"
    extraArgs = listOf("-nested:false")
    jvmArgs = listOf("-Duser.language=ja")
}
// Sets the main Gradle task to create a report
tasks.spotbugsMain {
    reports.create("html") {
        required = true
        outputLocation = file("$buildDir/reports/spotbugs.html")
        setStylesheet("fancy-hist.xsl")
    }
}

checkstyle {
    toolVersion = "10.24.0"

    // Pulls built-in java checkstyle config
    configFile = file("config/checkstyle/google_checks.xml")
}
// Sets the main Gradle task to create a report
tasks.withType<Checkstyle>().configureEach {
    reports {
        xml.required = true
        html.required = true
        html.stylesheet = resources.text.fromFile("config/xsl/checkstyle-simple.xsl")
    }
}

val openapiLint = tasks.register<Exec>("openapiLint") {
    description = "Lints the OpenAPI contract with Redocly."
    group = "verification"

    val npxCommand = if (System.getProperty("os.name").lowercase().contains("windows")) {
        "npx.cmd"
    } else {
        "npx"
    }

    inputs.file("docs/openapi.yaml")
    commandLine(npxCommand, "--yes", "@redocly/cli", "lint", "docs/openapi.yaml")
}

tasks.named("check") {
    dependsOn(jacocoFullCoverageWarning)
    dependsOn(tasks.jacocoTestCoverageVerification)
    dependsOn(tasks.pmdMain)
    dependsOn(tasks.spotbugsMain)
    dependsOn(tasks.checkstyleMain)
    dependsOn(openapiLint)
}

val e2eComposeFiles = listOf(
    "-p", "rate-my-duck-e2e",
    "-f", "compose.yaml",
    "-f", "compose.e2e.yaml",
)

val e2eJwtSecret = System.getenv("JWT_SECRET") ?: run {
    val bytes = ByteArray(32)
    SecureRandom().nextBytes(bytes)
    Base64.getEncoder().encodeToString(bytes)
}

val e2eEnv = tasks.register<Copy>("e2eEnv") {
    description = "Creates the local E2E environment file when it is missing."
    group = "verification"
    from(".env.example")
    into(projectDir)
    rename { ".env" }
    onlyIf { !file(".env").exists() }
}

// Must have docker open
val e2eUp = tasks.register<Exec>("e2eUp") {
    description = "Starts the isolated E2E API and database services."
    group = "verification"
    dependsOn(e2eEnv)
    workingDir(projectDir)
    environment("JWT_SECRET", e2eJwtSecret)
    standardOutput = System.out
    errorOutput = System.err
    commandLine(listOf("docker", "compose") + e2eComposeFiles + listOf("up", "-d", "--build", "--wait"))
}

val e2eDown = tasks.register<Exec>("e2eDown") {
    description = "Stops and removes the isolated E2E services and database volume."
    group = "verification"
    workingDir(projectDir)
    isIgnoreExitValue = true
    commandLine(listOf("docker", "compose") + e2eComposeFiles + listOf("down", "-v"))
}

val npmCommand = if (System.getProperty("os.name").lowercase().contains("windows")) {
    "npm.cmd"
} else {
    "npm"
}

val e2eNpmInstall = tasks.register<Exec>("e2eNpmInstall") {
    description = "Installs the frontend dependencies used by the E2E suite."
    group = "verification"
    dependsOn(e2eEnv)
    onlyIf {
        val nodeModules = file("app/node_modules")
        val playwrightBinary = file("app/node_modules/.bin/playwright")
        val playwrightCommand = file("app/node_modules/.bin/playwright.cmd")
        !nodeModules.exists() || (!playwrightBinary.exists() && !playwrightCommand.exists())
    }
    workingDir(file("app"))
    commandLine(npmCommand, "ci")
}

val e2eBrowserInstall = tasks.register<Exec>("e2eBrowserInstall") {
    description = "Installs the browsers used by the Playwright E2E suite."
    group = "verification"
    dependsOn(e2eUp, e2eNpmInstall)
    workingDir(file("app"))
    commandLine(npmCommand, "exec", "playwright", "--", "install", "chromium", "firefox", "webkit")
}

tasks.register<Exec>("e2e") {
    description = "Starts the E2E stack and runs the Playwright browser tests."
    group = "verification"
    dependsOn(e2eBrowserInstall)
    finalizedBy(e2eDown)
    workingDir(file("app"))
    environment("PLAYWRIGHT_REUSE_SERVER", "false")
    commandLine(npmCommand, "run", "test-playwright")
}

tasks.register<Exec>("e2eUi") {
    description = "Starts the E2E stack and opens Playwright UI mode."
    group = "verification"
    dependsOn(e2eBrowserInstall)
    finalizedBy(e2eDown)
    workingDir(file("app"))
    environment("PLAYWRIGHT_REUSE_SERVER", "false")
    commandLine(npmCommand, "run", "test-playwright-ui")
}


// Trying to do static analysis with node was problematic
// It 10x-ed the amount of time it took to build, the gradle task took around ~5 minutes alone
//node {
//    nodeProjectDir = file("app")
//    version.set("22.13.0")
//    download.set(true)
//}
//
//tasks.register<NpmTask>("npmTest") {
//    dependsOn("npmInstall")
//    args.set(listOf("run", "lint"))
//
//    // Enable Gradle caching by declaring inputs and outputs
//    inputs.dir("app/src")
//    inputs.file("app/package.json")
//    inputs.file("app/package-lock.json")
//    outputs.upToDateWhen { true }
//}
