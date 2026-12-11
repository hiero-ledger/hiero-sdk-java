// SPDX-License-Identifier: Apache-2.0
plugins {
    id("org.springframework.boot") version "3.5.6"
    id("org.hiero.gradle.module.application")
    id("org.hiero.gradle.feature.legacy-classpath")
}

description = "Hiero SDK TCK Server"

version = "0.0.1"

mainModuleInfo {
    requires("com.hedera.hashgraph.sdk")
    requires("ch.qos.logback.classic")
    requires("ch.qos.logback.core")
    requires("com.fasterxml.jackson.annotation")
    requires("com.fasterxml.jackson.core")
    requires("com.fasterxml.jackson.databind")
    requires("com.google.protobuf")
    requires("com.thetransactioncompany.jsonrpc2.base")
    requires("com.thetransactioncompany.jsonrpc2.server")
    requires("net.minidev.json.smart")
    requires("org.apache.tomcat.embed.core")
    requires("org.bouncycastle.provider")
    requires("org.slf4j")
    requires("spring.boot")
    requires("spring.boot.autoconfigure")
    requires("spring.context")
    requires("spring.web")
    requires("spring.webmvc")
    requiresStatic("org.jspecify")

    runtimeOnly("io.grpc.netty.shaded")
    runtimeOnly("spring.boot.starter.web")
}

javaModuleDependencies.moduleNameToGA.put(
    "com.google.protobuf",
    "com.google.protobuf:protobuf-javalite",
)

testModuleInfo {
    requires("io.grpc")
    requires("io.grpc.inprocess")
    requires("io.grpc.stub")
    requires("org.junit.jupiter.api")
    requires("org.mockito")
    requires("org.mockito.junit.jupiter")
}

// 'protobuf' implementation provided through 'sdk' as it differs between 'sdk' and 'sdk-full'
dependencyAnalysis {
    issues { onUsedTransitiveDependencies { exclude("com.google.protobuf:protobuf-javalite") } }
}

// Configure spring boot specific classpath to access module versions
configurations.productionRuntimeClasspath {
    @Suppress("UnstableApiUsage")
    shouldResolveConsistentlyWith(configurations.mainRuntimeClasspath.get())
}

tasks.test {
    val fixtures = providers.gradleProperty("clprFixtureDir")
    systemProperty("clprFixtureDir", fixtures.getOrElse(""))
    fixtures.orNull?.let { inputs.dir(it) }
}
