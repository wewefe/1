import java.util.Properties
import org.gradle.api.file.RelativePath
import com.android.build.gradle.internal.api.BaseVariantOutputImpl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget


plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    kotlin("kapt")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.plugin.compose")
//    id("androidx.compose")
//    id("androidx.room")
}
val sdkDependencies = rootProject.extra["deps"] as Map<*, *>
val wpmzDependency = sdkDependencies["wpmzSdk"] as String
val aircraftDependency = sdkDependencies["aircraft"] as String
val aircraftProvidedDependency = sdkDependencies["aircraftProvided"] as String
val networkDependency = sdkDependencies["networkImp"] as String
val localProperties = Properties().apply {
    val file = project.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun localProp(name: String): String? =
    localProperties.getProperty(name)?.takeIf { it.isNotBlank() }

val signingPropertyNames = listOf(
    "KEYSTORE_FILE",
    "KEYSTORE_PASSWORD",
    "KEY_ALIAS",
    "KEY_PASSWORD"
)
val hasLocalSigningConfig = signingPropertyNames.all { localProp(it) != null }

val djiAircraftNativeLibs by configurations.creating
val djiAircraftNativeAarTrees = providers.provider {
    djiAircraftNativeLibs.files.map(::zipTree)
}

android {
    namespace = "com.kingfisheruav.uavbase"
    compileSdk = 34

    signingConfigs {
        if (hasLocalSigningConfig) {
            listOf("envDebug", "envTest", "envProduct").forEach { configName ->
                create(configName) {
                    storeFile = rootProject.file(requireNotNull(localProp("KEYSTORE_FILE")))
                    storePassword = requireNotNull(localProp("KEYSTORE_PASSWORD"))
                    keyAlias = requireNotNull(localProp("KEY_ALIAS"))
                    keyPassword = requireNotNull(localProp("KEY_PASSWORD"))
                }
            }
        }
    }
    applicationVariants.all {
        outputs.all {
            val ver = defaultConfig.versionName
            val minSdk = defaultConfig.minSdk
            val abi = filters.find { it.filterType == "ABI" }?.identifier ?: "all"
            (this as BaseVariantOutputImpl).outputFileName =
                "${project.name}-$ver-$abi-sdk$minSdk.apk"
        }
    }

    defaultConfig {
        // A rollback build can use the legacy photo path while retaining the v30 database.
        val photoReceipts = providers.gradleProperty("photoGenerationReceipts").orElse("true").get().toBooleanStrict()
        // Read at runtime so incremental Kotlin builds cannot retain an inlined flag from the other package.
        buildConfigField("boolean", "PHOTO_GENERATION_RECEIPTS", "Boolean.parseBoolean(\"$photoReceipts\")")
        buildConfigField("boolean", "METHANE_LOCAL_RECOVERY",
            providers.gradleProperty("methaneLocalRecovery").orNull?.toBooleanStrict()?.toString() ?: "true")
        applicationId = "com.kingfisheruav.uavbase"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "2.0.5"
        buildConfigField("boolean", "PREVIEW_AUTO_RECOVERY",
            providers.gradleProperty("previewAutoRecovery").orElse("true").get().toBooleanStrict().toString())
        buildConfigField("String", "PREVIEW_SDK_ARTIFACT", "\"$aircraftDependency\"")
        buildConfigField("String", "WPMZ_VERSION", "\"${wpmzDependency.substringAfterLast(':')}\"")
        testInstrumentationRunner = if (providers.gradleProperty("photoDatabaseTests").orNull == "true")
            "com.kingfisheruav.uavbase.repository.PhotoReceiptTestRunner" else "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
                                                                                                                                                                                                                                                                                            ndk {
//            abiFilters.addAll(mutableListOf("armeabi", "armeabi-v7a", "arm64-v8a"))
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }

    }

    buildTypes {
        debug{
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName(
                if (hasLocalSigningConfig) "envDebug" else "debug"
            )
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            applicationIdSuffix = ".v3"
        }
        create("envDebug") {
            initWith(getByName("debug"))
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName(
                if (hasLocalSigningConfig) "envDebug" else "debug"
            )
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            applicationIdSuffix = ".v3"
//            applicationIdSuffix = ".debug"
//            versionNameSuffix = "-debug"
        }
        create("envTest") {
            initWith(getByName("release"))
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasLocalSigningConfig) {
                signingConfig = signingConfigs.getByName("envTest")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            applicationIdSuffix = ".v3"
//            applicationIdSuffix = ".test"
//            versionNameSuffix = "-test"
        }
        create("envProduct") {
            initWith(getByName("release"))
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasLocalSigningConfig) {
                signingConfig = signingConfigs.getByName("envProduct")
            }
            applicationIdSuffix = ".v3"
            signingConfig = signingConfigs.getByName("debug")
//            applicationIdSuffix = ".product"
//            versionNameSuffix = "-product"
        }

    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets {
        getByName("debug") {
            res.srcDir("src/envDebug/res")
        }
        getByName("main") {
            jniLibs.srcDir(layout.buildDirectory.dir("generated/dji-aircraft-native-libs"))
        }
    }
//    composeOptions {
//        kotlinCompilerExtensionVersion = "1.4.3"
//    }

    packaging {
        jniLibs{
            useLegacyPackaging = true
        }
        jniLibs.pickFirsts.add("lib/arm64-v8a/libc++_shared.so")
        jniLibs.pickFirsts.add("lib/armeabi-v7a/libc++_shared.so")
        jniLibs.keepDebugSymbols.add("*/*/libconstants.so")
        jniLibs.keepDebugSymbols.add("*/*/libdji_innertools.so")
        jniLibs.keepDebugSymbols.add("*/*/libdjibase.so")
        jniLibs.keepDebugSymbols.add("*/*/libDJICSDKCommon.so")
        jniLibs.keepDebugSymbols.add("*/*/libDJIFlySafeCore-CSDK.so")
        jniLibs.keepDebugSymbols.add("*/*/libdjifs_jni-CSDK.so")
        jniLibs.keepDebugSymbols.add("*/*/libDJIRegister.so")
        jniLibs.keepDebugSymbols.add("*/*/libdjisdk_jni.so")
        jniLibs.keepDebugSymbols.add("*/*/libDJIUpgradeCore.so")
        jniLibs.keepDebugSymbols.add("*/*/libDJIUpgradeJNI.so")
        jniLibs.keepDebugSymbols.add("*/*/libDJIWaypointV2Core-CSDK.so")
        jniLibs.keepDebugSymbols.add("*/*/libdjiwpv2-CSDK.so")
        jniLibs.keepDebugSymbols.add("*/*/libFlightRecordEngine.so")
        jniLibs.keepDebugSymbols.add("*/*/libvideo-framing.so")
        jniLibs.keepDebugSymbols.add("*/*/libwaes.so")
        jniLibs.keepDebugSymbols.add("*/*/libagora-rtsa-sdk.so")
        jniLibs.keepDebugSymbols.add("*/*/libc++.so")
        jniLibs.keepDebugSymbols.add("*/*/libc++_shared.so")
        jniLibs.keepDebugSymbols.add("*/*/libmrtc_28181.so")
        jniLibs.keepDebugSymbols.add("*/*/libmrtc_agora.so")
        jniLibs.keepDebugSymbols.add("*/*/libmrtc_core.so")
        jniLibs.keepDebugSymbols.add("*/*/libmrtc_core_jni.so")
        jniLibs.keepDebugSymbols.add("*/*/libmrtc_data.so")
        jniLibs.keepDebugSymbols.add("*/*/libmrtc_log.so")
        jniLibs.keepDebugSymbols.add("*/*/libmrtc_onvif.so")
        jniLibs.keepDebugSymbols.add("*/*/libmrtc_rtmp.so")
        jniLibs.keepDebugSymbols.add("*/*/libmrtc_rtsp.so")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

val extractDjiAircraftLibcxx by tasks.registering(Sync::class) {
    // MSDK 5.21's libcorpsdk_jni.so requires C++ runtime symbols from the
    // libc++_shared.so bundled in the same aircraft AAR.
    from(djiAircraftNativeAarTrees) {
        include("jni/arm64-v8a/libc++_shared.so")
        include("jni/armeabi-v7a/libc++_shared.so")
        eachFile {
            relativePath = RelativePath(true, *relativePath.segments.drop(1).toTypedArray())
        }
        includeEmptyDirs = false
    }
    into(layout.buildDirectory.dir("generated/dji-aircraft-native-libs"))
}

tasks.matching { task ->
    task.name.startsWith("merge") && task.name.endsWith("JniLibFolders")
}.configureEach {
    dependsOn(extractDjiAircraftLibcxx)
}

//room {
//    schemaLocation = "${buildDir}/schemas"
//}

dependencies {
    djiAircraftNativeLibs("$aircraftDependency@aar")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:1.1.5")
    implementation("org.jetbrains.kotlin:kotlin-reflect:1.9.22")
    implementation("io.minio:minio:8.5.17")
    implementation("com.fasterxml:aalto-xml:1.3.2")

    implementation("com.tencent.bugly:crashreport:4.1.9.3")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    "envDebugImplementation"("androidx.compose.ui:ui-tooling")
    "envDebugImplementation"("androidx.compose.ui:ui-test-manifest")

//    implementation("androidx.compose.material:material:1.5.4")
    implementation("com.google.android.material:material:1.0.0")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.6.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.6.2")
    implementation("androidx.activity:activity-compose:1.8.2")
    //noinspection GradleCompatible,GradleCompatible

    implementation("org.apache.poi:poi:5.3.0")
    implementation("org.apache.poi:poi-ooxml:5.3.0")

//    implementation("org.apache.poi:poi:5.2.5")
//    implementation("org.apache.poi:poi-ooxml:5.2.5")




    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.06.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")


    implementation(aircraftDependency)
    compileOnly(aircraftProvidedDependency)
    runtimeOnly(networkDependency)
    // DJI aircraft AAR 的部分诊断模块运行时仍引用 RxJava2。
    runtimeOnly("io.reactivex.rxjava2:rxjava:2.2.11")
    implementation(wpmzDependency)
    implementation("org.aspectj:aspectjrt:1.9.6")
    implementation("net.zetetic:sqlcipher-android:4.11.0")
    implementation("com.iqiyi.xcrash:xcrash-android-lib:3.1.0")
    testImplementation(aircraftProvidedDependency)
    // The SDK's provided enums are compile-time stubs. Run the camera-index suite against DJI on Android.
    androidTestCompileOnly(aircraftProvidedDependency)

    implementation("androidx.navigation:navigation-compose:2.7.6")
    implementation("androidx.compose.runtime:runtime-livedata:1.5.4")

    implementation(project(":android-sdk-v5-uxsdk"))


    runtimeOnly("androidx.compose.ui:ui-viewbinding:1.5.4")

    implementation("androidx.work:work-runtime:2.9.0") {
        exclude(module = "room-runtime")
        exclude(module = "room-compiler")
        exclude(module = "room-ktx")
    }
//    runtimeOnly("androidx.constraintlayout:constraintlayout-compose:1.1.0-alpha13")
//    implementation("androidx.appcompat:appcompat:1.3.1")

    implementation("androidx.appcompat:appcompat:1.6.1")

    // 网络请求
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
// https://mvnrepository.com/artifact/com.squareup.retrofit2/converter-gson
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    // 开发环境使用：生产环境可以注释： 打印网络请求日志
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.google.dagger:hilt-android:2.50")
    kapt("com.google.dagger:hilt-android-compiler:2.50")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-rxjava3:2.6.1")
    // https://mvnrepository.com/artifact/androidx.hilt/hilt-navigation-compose
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0-alpha01")
//    implementation("androidx.hilt:hilt-navigation-compose:1.0.0")


    kapt("androidx.room:room-compiler:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")

////    // https://mvnrepository.com/artifact/org.eclipse.paho/org.eclipse.paho.client.mqttv3
//    implementation("org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5")
//// https://mvnrepository.com/artifact/org.eclipse.paho/org.eclipse.paho.android.service
//    implementation("org.eclipse.paho:org.eclipse.paho.android.service:1.1.1")

    implementation("androidx.legacy:legacy-support-v4:1.0.0")
    implementation("com.github.hannesa2:paho.mqtt.android:3.6.1")


    implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")

    implementation("org.dom4j:dom4j:2.1.4")

    implementation("com.github.skydoves:colorpicker-compose:1.1.2")

    // https://mvnrepository.com/artifact/io.coil-kt/coil-compose-base
//    implementation("io.coil-kt:coil-compose-base:2.6.0")

    // 内存泄露检测
//    implementation("com.squareup.leakcanary:leakcanary-android:2.8.1")
    // dokit工具
    //核心模块
//
//    "envDebugImplementation"("io.github.didi.dokit:dokitx:3.7.11") {
//        exclude(group = "androidx.room")
//    }

    // https://mvnrepository.com/artifact/androidx.media3/media3-exoplayer
//    implementation("androidx.media3:media3-exoplayer:1.3.1")
//    implementation("androidx.media3:media3-ui:1.3.1")
//
////文件同步模块
//
//    debugImplementation("io.github.didi.dokit:dokitx-ft:3.7.11")
//
////一机多控模块
//
//    debugImplementation("io.github.didi.dokit:dokitx-mc:3.7.11")
//
////weex模块
//
//    debugImplementation("io.github.didi.dokit:dokitx-weex:3.7.11")
//
////no-op 模块
//
//    "envTestImplementation"("io.github.didi.dokit:dokitx-no-op:3.7.11") {
//        exclude(group = "androidx.room")
//    }
//    "envProductImplementation"("io.github.didi.dokit:dokitx-no-op:3.7.11") {
//        exclude(group = "androidx.room")
//    }
    testImplementation("io.mockk:mockk:1.13.10")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.0")
    testImplementation("androidx.arch.core:core-testing:2.2.0")
    testImplementation("junit:junit:4.13.2")

    implementation("com.alivc.pusher:AlivcLivePusher:7.8.0")
}
kapt {
    correctErrorTypes = true
}
