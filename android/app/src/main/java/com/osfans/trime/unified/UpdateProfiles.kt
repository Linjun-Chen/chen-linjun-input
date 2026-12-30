// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/**
 * Import profiles contain only constant package metadata and file filters.
 * No login, URL parameter from another app, installed state or personal data.
 * Profiles mirror downloads/obtainium-*.json in the public repository.
 */
internal object UpdateProfiles {
    fun forPackage(packageName: String): String? = when (packageName) {
        "local.rime.unified" -> """{"id":"local.rime.unified","url":"https://github.com/Linjun-Chen/chen-linjun-input","author":"Linjun-Chen","name":"Chen Linjun Input","additionalSettings":"{\"includePrereleases\":false,\"includeDrafts\":false,\"trackOnly\":false,\"apkFilterRegEx\":\"^chen-linjun-input-arm64\\\\.apk$\",\"autoApkFilterByArch\":false,\"invertAPKFilter\":false,\"versionExtractionRegEx\":\"[0-9]+\\\\.[0-9]+\\\\.[0-9]+-beta\\\\.[0-9]+$\"}","allowIdChange":false}"""
        "local.rime.unified.qa" -> """{"id":"local.rime.unified.qa","url":"https://github.com/Linjun-Chen/chen-linjun-input","author":"Linjun-Chen","name":"Chen Linjun Input Test","additionalSettings":"{\"includePrereleases\":false,\"includeDrafts\":false,\"trackOnly\":false,\"apkFilterRegEx\":\"^chen-linjun-input-test-arm64\\\\.apk$\",\"autoApkFilterByArch\":false,\"invertAPKFilter\":false,\"versionExtractionRegEx\":\"[0-9]+\\\\.[0-9]+\\\\.[0-9]+-beta\\\\.[0-9]+$\"}","allowIdChange":false}"""
        else -> null
    }
}
