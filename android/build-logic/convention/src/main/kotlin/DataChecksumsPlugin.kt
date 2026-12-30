// SPDX-FileCopyrightText: 2015 - 2024 Rime community
//
// SPDX-License-Identifier: GPL-3.0-or-later

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Build the same deterministic profile index for local, QA and release packages. */
class DataChecksumsPlugin : Plugin<Project> {
    companion object {
        const val TASK = "generateDataChecksums"
    }

    override fun apply(target: Project) {
        val assets = target.assetsDir
        val index = target.tasks.register<DataChecksumsTask>(TASK) {
            rime.set(assets.resolve("rime"))
            shared.set(assets.resolve("shared"))
            manifest.set(assets.resolve("checksums.json"))
            size.set(assets.resolve("ime-selftest-profile-size.txt"))
        }
        target.tasks.configureEach {
            if (name == "preBuild" || (name.startsWith("merge") && name.endsWith("Assets"))) {
                dependsOn(index)
            }
        }
    }

    abstract class DataChecksumsTask : DefaultTask() {
        @get:PathSensitive(PathSensitivity.RELATIVE)
        @get:InputDirectory
        abstract val rime: DirectoryProperty

        @get:PathSensitive(PathSensitivity.RELATIVE)
        @get:InputDirectory
        abstract val shared: DirectoryProperty

        @get:OutputFile
        abstract val manifest: RegularFileProperty

        @get:OutputFile
        abstract val size: RegularFileProperty

        private fun ByteArray.hex() = joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }

        // Match the existing sorted, ASCII-escaped JSON digest, including separator spaces.
        private fun quote(value: String): String = buildString {
            for (c in Json.encodeToString(value)) {
                if (c.code < 127) append(c) else append("\\u" + c.code.toString(16).padStart(4, '0'))
            }
        }

        private fun replace(file: File, text: String) {
            if (file.isFile && file.readText() == text) return
            val part = Files.createTempFile(temporaryDir.toPath(), "index", ".tmp")
            try {
                part.toFile().writeText(text)
                Files.move(part, file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } finally {
                Files.deleteIfExists(part)
            }
        }

        @TaskAction
        fun generate() {
            val files = sortedMapOf<String, String>()
            val buffer = ByteArray(128 * 1024)
            val digest = MessageDigest.getInstance("SHA-256")
            var bytes = 0L
            // A complete scan on change also drops empty directories after a rename or deletion.
            // The inputs exclude the generated files, licenses and optional model packages.
            for (source in listOf(rime, shared)) {
                val root = source.get().asFile
                for (item in root.walkTopDown().onFail { _, e -> throw e }) {
                    check(!Files.isSymbolicLink(item.toPath())) { "Profile symlink: $item" }
                    if (item.isDirectory) continue
                    check(item.isFile)
                    item.inputStream().use { input ->
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            digest.update(buffer, 0, n)
                            bytes += n
                        }
                    }
                    val path = item.relativeTo(root.parentFile).invariantSeparatorsPath
                    files[path] = digest.digest().hex()
                    var parent = path.substringBeforeLast('/', "")
                    while (parent.isNotEmpty() && !files.containsKey(parent)) {
                        files[parent] = ""
                        parent = parent.substringBeforeLast('/', "")
                    }
                }
            }
            check(files["rime"] == "" && files["shared"] == "") { "Empty bundled profile" }
            val body = files.entries.joinToString(", ", "{", "}") { quote(it.key) + ": \"" + it.value + "\"" }
            val hash = digest.digest(body.toByteArray()).hex()
            replace(manifest.get().asFile, "{\"files\": $body, \"sha256\": \"$hash\"}\n")
            replace(size.get().asFile, "$bytes\n")
        }
    }
}
