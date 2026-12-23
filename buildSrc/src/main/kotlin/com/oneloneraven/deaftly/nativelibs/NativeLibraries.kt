package com.oneloneraven.deaftly.nativelibs

import org.gradle.api.Project
import org.gradle.kotlin.dsl.register

private val NCNN_ABIS = listOf("arm64-v8a", "armeabi-v7a", "x86_64")

// Downloads the native libraries before CMake needs them, and returns the arguments that tell CMake where they are.
fun Project.registerNativeLibraries(): List<String> {
    val ncnn = rootProject.layout.projectDirectory.dir("third_party/ncnn/dist")
    val speech = rootProject.layout.projectDirectory.dir("third_party/sherpa-ncnn/src")

    val fetchNcnn =
        tasks.register<FetchArchiveTask>("fetchNcnn") {
            url.set("https://github.com/Tencent/ncnn/releases/download/20261020/ncnn-20261020-android.zip")
            sha256.set("62a9edb493ceb42a5c9cbf2d3a79b3f44bff06c625134ffb64d183dcc42c25fc")
            includes.set(NCNN_ABIS.map { "*/$it/**" })
            outputDir.set(ncnn)
        }

    val fetchSherpaNcnn =
        tasks.register<FetchArchiveTask>("fetchSherpaNcnn") {
            url.set("https://github.com/k2-fsa/sherpa-ncnn/archive/refs/tags/v2.1.15.tar.gz")
            sha256.set("f4bb8bdd3cea20049cff97aa90dec1cee048b7fdac9a92464ca64df7efe5f27b")
            includes.set(listOf("*/sherpa-ncnn/csrc/**", "*/LICENSE"))
            outputDir.set(speech.dir("sherpa-ncnn"))
        }

    val fetchKaldiNativeFbank =
        tasks.register<FetchArchiveTask>("fetchKaldiNativeFbank") {
            url.set("https://github.com/csukuangfj/kaldi-native-fbank/archive/refs/tags/v1.21.5.tar.gz")
            sha256.set("499966d4cdeb05060df2b26a0c171f92a6a2a119e7747b69e621e62c7fad0e9c")
            includes.set(listOf("*/kaldi-native-fbank/csrc/**", "*/LICENSE"))
            outputDir.set(speech.dir("kaldi-native-fbank"))
        }

    val fetchKissFft =
        tasks.register<FetchArchiveTask>("fetchKissFft") {
            url.set("https://github.com/mborgerding/kissfft/archive/febd4caeed32e33ad8b2e0bb5ea77542c40f18ec.zip")
            sha256.set("497103e664168ebe39580b757adbe616f6cf85a16572af581ca7bc42d0ab13fd")
            includes.set(listOf("*/*.c", "*/*.h", "*/COPYING"))
            outputDir.set(speech.dir("kissfft"))
        }

    tasks
        .matching { it.name.startsWith("configureCMake") || it.name.startsWith("generateJsonModel") }
        .configureEach { dependsOn(fetchNcnn, fetchSherpaNcnn, fetchKaldiNativeFbank, fetchKissFft) }

    return listOf(
        "-DNCNN_DIST=${ncnn.asFile.absolutePath}",
        "-DSHERPA_NCNN_SRC=${speech.dir("sherpa-ncnn").asFile.absolutePath}",
        "-DKALDI_FBANK_SRC=${speech.dir("kaldi-native-fbank").asFile.absolutePath}",
        "-DKISSFFT_SRC=${speech.dir("kissfft").asFile.absolutePath}",
        "-DANDROID_STL=c++_static",
    )
}
