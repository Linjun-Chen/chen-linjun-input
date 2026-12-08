#!/usr/bin/env python3
"""Assemble the pinned Trime source and standalone Android app overlay."""

import argparse
import hashlib
from itertools import chain
import json
from pathlib import Path, PurePosixPath
import re
import shutil
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile

from build_initials import install_glossary_initials, install_initials
from build_next_word_pack import MODEL as ENGLISH_MODEL


HERE = Path(__file__).resolve().parent
BRIDGE = HERE.parent
TRIME_ROOT = "trime-3.3.13/"
ICE_REVISION = "927e1cf1d3eeb9bf4be85e3f684dba4dd485b6f6"
ICE_ROOT = "iDvel-rime-ice-927e1cf/"
ICE_EXT = "cn_dicts/ext.dict.yaml"
ICE_READING_CORRECTIONS = {("一矢中的", "yi shi zhong de", "100"): "yi shi zhong di"}
UPSTREAM = {
    "source": "607e1096225afc2c6b0bc1a8850956428a6cf0a3b4880ddda6a96553abfabd3a",
    "apk": "e7535ea421a25962eb2ea37c46ff867838e69d33ba6d935876ab84d108de5020",
    "profile": "c5bd49bcbe05d5970d259d9bdcae7a53a5b4105509792577ddcde8fc4ebb7a90",
    "rime-ice": "351281b7872de35a2dd3ad006b1ac943d788b8d961eafa0d1009143aa194e7ab",
    "aar": "7744a3a8f08f017d59c2d8ed8d9b700345561f5abe9f4e06dc6eaef3a0b977b4",
    "english-runtime": "82048d1f462218adae4ba76477089ab0ba76093d84f733540066db1a8ba6b827",
    "model.int8.onnx": "c71f0ce00bec95b07744e116345e33d8cbbe08cef896382cf907bf4b51a2cd51",
    "silero_vad.onnx": "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6",
    "tokens.txt": "f449eb28dc567533d7fa59be34e2abca8784f771850c78a47fb731a31429a1dc",
    "foxlet": "5dbb384907d69c2aba129fd15dba30dda94ede0fa556dc6a167d041ee479ec0e",
    "foxlet-license": "4e644ae6e353b88300ae0a39fa30fcca755d6352147a1160f3ccb3c8aca1fceb",
    "mozilla-license": "1f256ecad192880510e84ad60474eab7589218784b9a50bc7ceee34c2b91f1d5",
}
TRANSLATION_MODELS = json.loads((HERE / "translation-models.json").read_text(encoding="utf-8"))["models"]
MIXED_SPEECH_FILES = {
    "encoder-epoch-99-avg-1.int8.onnx": {
        "size": 161015713,
        "sha256": "7f6aa62056efd8af9da13e0faa81cd3f284d2fb2e3b63de56fd2dfd3450910dc",
    },
    "decoder-epoch-99-avg-1.onnx": {
        "size": 11309084,
        "sha256": "72f47405d3c1033bebccbef82f90071e7b4ba3e71b9c986f2b74244b25723aed",
    },
    "joiner-epoch-99-avg-1.int8.onnx": {
        "size": 2581422,
        "sha256": "aedb7fa697b2ab43f20499826fff7c997eea7d67db77be97769aeeeb726e63b3",
    },
    "tokens.txt": {
        "size": 58806,
        "sha256": "b818a60878b9aae978cbb8ad594acbd403d76d1af2e31ef4197c84e2dbdba27c",
    },
}
PRECISION_ENGLISH_FILES = {
    "encoder.int8.onnx": {
        "size": 652282309,
        "sha256": "92a10bd9c23936ea0566c29f963bc57c2a5df4261b6a8921c39abea66557ca8b",
    },
    "decoder.int8.onnx": {
        "size": 7257753,
        "sha256": "4d097bae3bac5c96018d5293ba39f1b657296102b142affda40378f38b020f41",
    },
    "joiner.int8.onnx": {
        "size": 1739080,
        "sha256": "77a29f3e5ac7d37074e0af465391b80f314015d5b97f0f90c6c7767f1d56f428",
    },
    "tokens.txt": {
        "size": 9384,
        "sha256": "ec182b70dd42113aff6c5372c75cac58c952443eb22322f57bbd7f53977d497d",
    },
}
NUMBER_REVIEW_FILES = {
    "model.int8.onnx": {
        "size": 367074356,
        "sha256": "e291b9c468b651e2697caa09bc684326c3addc6a019e78eb537cfd1a8248ca07",
    },
    "tokens.txt": {
        "size": 13366,
        "sha256": "6fed8c6c248516f38e7faa19404b57413e8ce259f1cbc1fa4aebc86eac32fdfd",
    },
}
ENGLISH_MODEL_FILES = {
    "model.int8.onnx": ENGLISH_MODEL,
    "english-tokens.bin": {
        "size": 419424,
        "sha256": "dec1a39995798d2648b6c797f96d9ac63b83f5ddaca453af8a9aed4969658723",
    },
}
GRAMMAR_NAME = "wanxiang-lts-zh-hans.gram"
GRAMMAR_MODEL = {
    "size": 407160876,
    "sha256": "d4f64356231764ff27b79c9b0db79cd9d665013464cf5544e2fbd9a71e0f1c5a",
}

APP_ACTIVITY = "com.osfans.trime.unified.UnifiedSettingsActivity"
KOTLIN = "app/src/main/java/com/osfans/trime/"
RES = "app/src/main/res/"


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def verify(path, expected):
    if digest(path) != expected:
        raise ValueError(f"SHA-256 不匹配　{path.name}")


def save(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8", newline="\n")


def extract(archive, name, destination):
    path = PurePosixPath(name)
    if path.is_absolute() or ".." in path.parts or "\\" in name or ":" in name:
        raise ValueError(f"Unsafe archive entry: {name}")
    destination.parent.mkdir(parents=True, exist_ok=True)
    with archive.open(name) as source, destination.open("wb") as output:
        shutil.copyfileobj(source, output, 1024 * 1024)


def seed_source(source, output):
    for item in source.infolist():
        if item.is_dir():
            continue
        if not item.filename.startswith(TRIME_ROOT):
            raise ValueError("Unexpected Trime source layout")
        extract(source, item.filename, output / item.filename[len(TRIME_ROOT):])


def replace_pinned(content, relative, replacements):
    for old, new in replacements:
        if content.count(old) != 1:
            raise ValueError(f"Pinned source changed: {relative}, {old!r}")
        content = content.replace(old, new)
    return content


def remove_incorrect_ice_readings(content):
    return replace_pinned(content, ICE_EXT, [
        ("\n" + "\t".join(row) + "\n", "\n") for row in ICE_READING_CORRECTIONS
    ])


def patch(source, output, relative, replacements):
    content = source.read(TRIME_ROOT + relative).decode("utf-8").replace("\r\n", "\n")
    save(output / relative, replace_pinned(content, relative, replacements))


def apply_overlay(source, output):
    patch(source, output, "build-logic/convention/src/main/kotlin/NativeBaseConventionPlugin.kt", [
        ("            ndkVersion = target.ndkVersion\n", ""),
        ('                sourceSets.getByName("main").jniLibs.directories.add("prebuilt")',
         '                sourceSets.getByName("main").jniLibs.directories.add("prebuilt")\n'
         '                packaging.jniLibs.keepDebugSymbols.add("**/*.so")'),
        ("            } else {\n                externalNativeBuild.apply {",
         "            } else {\n                ndkVersion = target.ndkVersion\n                externalNativeBuild.apply {"),
    ])
    patch(source, output, "app/build.gradle.kts", [
        (f'    id("com.osfans.trime.{plugin}")\n', "")
        for plugin in ("data-checksums", "native-cache-hash", "opencc-data")
    ] + [
        ("targetSdk = 37", "targetSdk = 36"),
        ('buildToolsVersion = "37.0.0"', 'buildToolsVersion = "36.1.0"'),
        ('applicationId = "com.osfans.trime"', 'applicationId = "local.rime.unified"'),
        ("minSdk = 21", "minSdk = 26"),
        ("versionCode = 20261101", "versionCode = 10203"),
        ('versionName = "3.3.13"', 'versionName = "1.0.0-beta.203"'),
        ('resValue("string", "trime_app_name", "@string/app_name_release")',
         'resValue("string", "trime_app_name", "@string/unified_app_name")'),
        ('resValue("string", "trime_app_name", "@string/app_name_debug")',
         'resValue("string", "trime_app_name", if (providers.gradleProperty("isolatedPreview").orNull == "true") '
         '"@string/unified_qa_name" else "@string/unified_app_name")'),
        ('            applicationIdSuffix = ".debug"\n',
         '            if (providers.gradleProperty("isolatedPreview").orNull == "true") applicationIdSuffix = ".qa"\n'),
        ('    ksp(project(":codegen"))', '    implementation(files("libs/sherpa-onnx.aar", "libs/foxlet.aar", "libs/onnxruntime-android.aar"))\n    ksp(project(":codegen"))'),
    ])
    patch(source, output, "app/src/main/AndroidManifest.xml", [
        ('    <uses-permission android:name="android.permission.VIBRATE" />',
         '    <uses-permission android:name="android.permission.VIBRATE" />\n'
         '    <uses-permission android:name="android.permission.RECORD_AUDIO" />'),
        ("    <queries>", '    <uses-sdk tools:overrideLibrary="io.github.yinvoker.foxlet" />\n\n'
         '    <queries>\n        <package android:name="com.google.android.apps.docs" />'),
        ('        android:allowBackup="true"', '        android:allowBackup="false"'),
        ('        android:icon="@mipmap/ic_app_icon"', '        android:icon="@drawable/unified_app_icon"'),
        ('        android:roundIcon="@mipmap/ic_app_icon_round"', '        android:roundIcon="@drawable/unified_app_icon"'),
        ('        android:label="@string/trime_app_name"\n        android:roundIcon',
         '        android:label="@string/trime_app_name"\n        android:localeConfig="@xml/unified_locales"\n        android:roundIcon'),
        ('        <!-- Settings activity -->',
         '        <provider android:name=".unified.GifFileProvider" android:authorities="${applicationId}.gifs"\n'
         '            android:exported="false" android:grantUriPermissions="true">\n'
         '            <meta-data android:name="android.support.FILE_PROVIDER_PATHS"\n'
         '                android:resource="@xml/unified_gif_paths" />\n'
         '        </provider>\n\n'
         f'        <activity android:name="{APP_ACTIVITY}"\n'
         '            android:exported="true" android:launchMode="singleTop"\n'
         '            android:windowSoftInputMode="adjustResize" />\n'
         '        <activity android:name=".unified.DiagnosticsActivity" android:exported="false"\n'
         '            android:windowSoftInputMode="adjustResize" />\n'
         '        <activity android:name=".unified.TranslationActivity" android:exported="false"\n'
         '            android:windowSoftInputMode="adjustResize" android:process=":offline_translation" />\n'
         '        <activity android:name=".unified.ImeSelfTestActivity" android:exported="false"\n'
         '            android:configChanges="orientation|screenSize|keyboardHidden"\n'
         '            android:process=":ime_selftest" />\n\n        <!-- Advanced settings -->'),
        ('            android:label="@string/trime_app_name"\n            android:targetActivity=".ui.main.MainActivity"',
         f'            android:label="@string/unified_app_name"\n            android:targetActivity="{APP_ACTIVITY}"'),
    ])
    save(output / (RES + "xml/unified_gif_paths.xml"), '<paths><files-path name="gifs" path="keyboard-gifs/" /></paths>\n')
    for folder in ("xml", "xml-v30"):
        patch(source, output, RES + folder + "/method.xml", [
            ("com.osfans.trime.ui.main.MainActivity", APP_ACTIVITY),
            ("@string/trime_app_slogan", "@string/unified_app_name"),
            ("@string/trime_app_name", "@string/unified_app_name"),
            ("@mipmap/ic_app_icon", "@drawable/unified_app_icon"),
        ])
    patch(source, output, RES + "values/colors.xml", [
        ("#37393C", "#315B96"), ("#2D2F30", "#274777"), ("#009BD1", "#315B96"),
        ("#317086", "#274777"),
    ])
    patch(source, output, RES + "values-night/colors.xml", [
        ('    <color name="colorAccent">#0A7CB2</color>',
         '    <color name="colorPrimary">#1B2432</color>\n'
         '    <color name="colorPrimaryDark">#111721</color>\n'
         '    <color name="colorAccent">#B4CCFB</color>'),
        ("#28566d", "#93B3EC"),
    ])
    for folder, background in (("values", "#E5ECF6"), ("values-night", "#111721")):
        patch(source, output, RES + folder + "/themes.xml", [
            ('        <item name="colorPrimary">@color/colorPrimary</item>',
             f'        <item name="android:windowBackground">{background}</item>\n'
             '        <item name="colorPrimary">@color/colorPrimary</item>'),
        ])
    patch(source, output, KOTLIN + "util/AppUtils.kt", [
        ("    fun launchMainActivity(context: Context) {\n        context.startActivity<MainActivity> {",
         f"    fun launchMainActivity(context: Context) {{\n        context.startActivity<{APP_ACTIVITY}> {{"),
    ])
    patch(source, output, KOTLIN + "data/prefs/AppPrefs.kt", [
        ("DATA_STORAGE_MODE, DataStorageMode.EXTERNAL_SYNC)", "DATA_STORAGE_MODE, DataStorageMode.APP_STORAGE)"),
        ("VIBRATE_ON_KEY_PRESS, false)", "VIBRATE_ON_KEY_PRESS, true)"),
        ("            VIBRATION_DURATION,\n            0,", "            VIBRATION_DURATION,\n            12,"),
        ("LANDSCAPE_MODE, LandscapeMode.NEVER)", "LANDSCAPE_MODE, LandscapeMode.WIDE)"),
        ("            SPLIT_SPACE_PERCENT,\n            100,", "            SPLIT_SPACE_PERCENT,\n            25,"),
        ("POPUP_ON_KEY_PRESS, false)", "POPUP_ON_KEY_PRESS, true)"),
        ("USE_SOFT_CURSOR, true)", "USE_SOFT_CURSOR, false)"),
        ("        val hideInputBar =",
         '''        val heightScale = int(R.string.unified_keyboard_height, "unified_keyboard_height", 100, 85, 130, "%", 15)
        val candidateFontScale = int(R.string.unified_candidate_font, "unified_candidate_font", 100, 85, 140, "%", 5)

        val hideInputBar ='''),
    ])
    patch(source, output, KOTLIN + "data/theme/ThemePrefs.kt", [
        ('SELECTED_THEME,\n            "trime",', 'SELECTED_THEME,\n            "bridge.trime",'),
        ('FOLLOW_SYSTEM_DAY_NIGHT,\n            false,', 'FOLLOW_SYSTEM_DAY_NIGHT,\n            true,'),
    ])
    patch(source, output, KOTLIN + "ui/main/MainActivity.kt", [
        (f"import {dependency}\n", "") for dependency in (
            "androidx.appcompat.app.AlertDialog",
            "com.hjq.permissions.Permission",
            "com.hjq.permissions.XXPermissions",
        )
    ] + [
        ("    private var testInputPanel: TestInputPanel? = null\n",
         "    private var testInputPanel: TestInputPanel? = null\n    private var returnFromShortcut = false\n"),
        ("        val action = intent?.action ?: return\n        when (action) {",
         "        val action = intent?.action ?: return\n        returnFromShortcut = false\n        when (action) {"),
        ("                navController.navigate(route)\n",
         "                navController.navigate(route)\n"
         "                returnFromShortcut = intent.getBooleanExtra(EXTRA_RETURN_TO_SETTINGS, false)\n"),
        ("        navController.addOnDestinationChangedListener { _, dest, _ ->\n",
         "        navController.addOnDestinationChangedListener { _, dest, _ ->\n"
         "            if (returnFromShortcut && dest.hasRoute<NavigationRoute.Main>()) {\n"
         "                finish()\n                return@addOnDestinationChangedListener\n            }\n"),
        ("        processIntent(intent)\n    }\n\n    private fun processIntent",
         "        setIntent(intent)\n        processIntent(intent)\n    }\n\n    private fun processIntent"),
        ('        const val EXTRA_SETTINGS_ROUTE =',
         '        const val EXTRA_SETTINGS_FIELD = "${BuildConfig.APPLICATION_ID}.EXTRA_SETTINGS_FIELD"\n'
         '        const val EXTRA_RETURN_TO_SETTINGS = "${BuildConfig.APPLICATION_ID}.EXTRA_RETURN_TO_SETTINGS"\n'
         '        const val EXTRA_SETTINGS_ROUTE ='),
        ('''            binding.mainToolbar.toolbar.subtitle =
                if (dest.hasRoute<NavigationRoute.Main>()) {
                    getString(R.string.trime_app_slogan)
                } else {
                    ""
                }
''', ""),
        ("        checkNotificationPermission()\n", ""),
        ('''    private fun checkNotificationPermission() {
        if (XXPermissions.isGranted(this, Permission.POST_NOTIFICATIONS)) {
            return
        } else {
            AlertDialog
                .Builder(this)
                .setIconAttribute(android.R.attr.alertDialogIcon)
                .setTitle(R.string.notification_permission_title)
                .setMessage(R.string.notification_permission_message)
                .setPositiveButton(R.string.grant_permission) { _, _ ->
                    XXPermissions
                        .with(this)
                        .permission(Permission.POST_NOTIFICATIONS)
                        .request(null)
                }.setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

''', ""),
    ])
    patch(source, output, KOTLIN + "ime/bar/ui/AlwaysUi.kt", [
        ("import splitties.views.dsl.core.Ui\n", "import splitties.dimensions.dp\nimport splitties.views.dsl.core.Ui\n"),
        ("import android.widget.ViewAnimator\n", "import android.view.View\nimport android.widget.FrameLayout\nimport android.widget.ViewAnimator\n"),
        ("        InlineSuggestion,\n", "        InlineSuggestion,\n        Dictation,\n"),
        ("    private val animator =", '''    private val dictation = FrameLayout(ctx)
    val hasDictation get() = dictation.childCount > 0

    fun setDictationActions(actions: View?) {
        dictation.removeAllViews()
        if (actions != null) dictation.addView(actions, FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private val animator ='''),
        ("            add(inlineSuggestionsUi.root, lParams(matchParent, matchParent))",
         "            add(inlineSuggestionsUi.root, lParams(matchParent, matchParent))\n"
         "            add(dictation, lParams(matchParent, matchParent))"),
        ("    private val animator =", '''    private val voiceButton =
        ToolButton(ctx, R.drawable.unified_voice_mic, scope).apply {
            contentDescription = ctx.getString(R.string.unified_voice_button)
            setOnClickListener { onButtonClick?.invoke("VOICE_ASSIST") }
        }

    private val animator ='''),
        ('''        add(
            animator,
            lParams(matchConstraints, matchParent) {
                after(leftMostButton)
                before(rightMostButton)
                endOfParent()
''', '''        add(
            voiceButton,
            lParams(ctx.dp(48), rightHeight) {
                before(rightMostButton)
                centerVertically()
            },
        )
        add(
            animator,
            lParams(matchConstraints, matchParent) {
                after(leftMostButton)
                before(voiceButton)
'''),
        ("        hideKeyboardButton.refreshColors()\n",
         "        hideKeyboardButton.refreshColors()\n        voiceButton.refreshColors()\n"),
    ])
    patch(source, output, KOTLIN + "ime/bar/ui/ToolButton.kt", [
        ("import com.osfans.trime.ime.keyboard.KeyboardWindow\n",
         "import com.osfans.trime.ime.keyboard.KeyboardWindow\nimport com.osfans.trime.unified.UiLanguage\n"),
        ("            applyIconTint()\n", "            applyIconTint()\n            label.setTextColor(scope.colors.candidateTextColor)\n"),
        ("            label.text = if (useLocalImage || style.isEmpty()) actionLabel else style\n", '''            val caption = if (useLocalImage || style.isEmpty()) actionLabel else style
            label.text = when (caption) {
                "工具" -> UiLanguage.text(context, caption, "Tools")
                "编辑" -> UiLanguage.text(context, caption, "Edit")
                "剪贴板" -> UiLanguage.text(context, caption, "Clipboard")
                "表情" -> UiLanguage.text(context, caption, "Emoji")
                "返回" -> UiLanguage.text(context, caption, "Back")
                else -> caption
            }
'''),
        ("    fun setIcon(@DrawableRes src: Int) {", '''    fun setText(text: String) {
        label.text = text
        label.textSize = 14f
        label.setTextColor(scope.colors.candidateTextColor)
        label.isVisible = true
        image.isVisible = false
        isFocusable = true
    }

    fun setIcon(@DrawableRes src: Int) {'''),
    ])
    patch(source, output, KOTLIN + "ime/bar/ui/TabUi.kt", [
        ("import com.osfans.trime.R\n", "import com.osfans.trime.R\nimport com.osfans.trime.unified.UiLanguage\n"),
        ("    fun setTitle(title: String) {", '''    fun setTitle(title: String) {
        backButton.isVisible = true
        backButton.contentDescription = UiLanguage.text(ctx, "返回键盘", "Back to keyboard")
        titleText.isVisible = true'''),
    ])
    patch(source, output, KOTLIN + "ime/bar/ui/CandidateUi.kt", [
        ("lParams(dp(40)) {", "lParams(dp(44)) {"),
    ])
    patch(source, output, KOTLIN + "ime/candidates/unrolled/UnrolledCandidateLayout.kt", [
        ("isVerticalScrollBarEnabled = false", "isVerticalScrollBarEnabled = true"),
    ])
    patch(source, output, KOTLIN + "ime/symbol/LiquidWindow.kt", [
        ("    override val showTitle = false\n\n", ""),
        ("    fun setDataByIndex(i: Int) {",
         '''    fun openRecentSymbols() {
        val tags = scope.theme.liquidKeyboard.getTagList()
        val store = context.getSharedPreferences("unified_layout", android.content.Context.MODE_PRIVATE)
        val last = store.getString("last_symbol_page", null)
        val index = tags.indexOfFirst { it.label == last }.takeIf { it >= 0 }
            ?: tags.indexOfFirst { it.label == "中文" }.coerceAtLeast(0)
        if (tags.isNotEmpty()) setDataByIndex(index)
    }

    fun setDataByIndex(i: Int) {'''),
        ("        currentDataType = tag.type",
         '''        if (tag.label != "表情") {
            context.getSharedPreferences("unified_layout", android.content.Context.MODE_PRIVATE)
                .edit().putString("last_symbol_page", tag.label).apply()
        }
        currentDataType = tag.type'''),
    ])
    patch(source, output, KOTLIN + "ime/core/TrimeInputMethodService.kt", [
        ("import android.annotation.SuppressLint\n",
         "import android.annotation.SuppressLint\nimport com.osfans.trime.unified.ImeDiagnostics\n"
         "import com.osfans.trime.unified.UiLanguage\n"),
        ("        prefs.keyboard.expandKeypressArea,",
         "        prefs.keyboard.expandKeypressArea,\n        prefs.keyboard.heightScale,\n        prefs.keyboard.candidateFontScale,"),
        ('''        // ensure theme and color managers are initialized after rime is ready
        lifecycleScope.launch {
            rime.runOnReady {
                ThemeManager.init(resources.configuration)
                ThemeManager.addOnChangedListener(onThemeChangeListener)
                ColorManager.addOnChangedListener(onColorChangeListener)
            }
        }
''', ""),
        ("        lastKnownConfig = Configuration(resources.configuration)\n",
         '''        lastKnownConfig = Configuration(resources.configuration)
        lifecycleScope.launch {
            rime.runOnReady {
                ThemeManager.init(resources.configuration)
                ThemeManager.addOnChangedListener(onThemeChangeListener)
                ColorManager.addOnChangedListener(onColorChangeListener)
                // Reuse the service's Rime session and install the actual input views once.
                val scope = themeScope
                if (scope != null && inputView == null &&
                    contentView.findViewById<FrameLayout>(android.R.id.inputArea) != null
                ) {
                    replaceInputViews(scope)
                    keyboardPreinflated = !isInputViewShown
                    if (isInputViewShown && inputDeviceManager.useVirtualKeyboard) {
                        currentInputEditorInfo?.let { inputView?.startInput(it) }
                    }
                }
            }
        }
'''),
        ('        Timber.d("onCreateInputView")\n',
         '''        Timber.d("onCreateInputView")
        val inputArea = contentView.findViewById<FrameLayout>(android.R.id.inputArea)
        if (inputView != null && inputView?.parent === inputArea) return null
'''),
        ("        inputView?.updateEnterKeyLabel(currentInputEditorInfo)",
         "        currentInputEditorInfo?.let { inputView?.updateEnterKeyLabel(it) }"),
        ("    private fun replaceInputView(scope: ThemeScope): InputView {",
         "    private val inlineVoice by lazy {\n"
         "        com.osfans.trime.unified.InlineVoice(this, { inputView?.setDictationActions(it) },\n"
         "            { composingText.isNotEmpty() || rime.run { statusCached.isComposing } })\n"
         "    }\n"
         "    private var keyboardPreinflated = false\n"
         "    private var consumedVoiceBack = false\n\n"
         "    internal var chineseInterface = false\n"
         "        private set\n\n"
         "    fun openUnifiedVoice() {\n"
         "        val keyboard = inputView ?: return\n"
         "        inlineVoice.open(keyboard, keyboard.keyboardView.height)\n"
         "    }\n\n"
         "    fun openSpaceVoice(hold: Boolean): Boolean {\n"
         "        val keyboard = inputView ?: return false\n"
         "        return inlineVoice.openShort(keyboard, keyboard.keyboardView.height, hold)\n"
         "    }\n\n"
         "    fun releaseSpaceVoice(canceled: Boolean) = inlineVoice.releaseSpace(canceled)\n\n"
         "    private fun replaceInputView(scope: ThemeScope): InputView {\n"
         "        keyboardPreinflated = false\n"
         "        inlineVoice.close()\n"
         "        chineseInterface = UiLanguage.usesChinese(this)"),
        ("    override fun onDestroy() {",
         '    override fun onDestroy() {\n        ImeDiagnostics.hide("focus_lost")\n        inlineVoice.dispose()'),
        ("    override fun onUpdateSelection(\n", '''    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) inlineVoice.trimIdleModel()
    }

    override fun onUpdateSelection(
'''),
        ("    override fun onConfigurationChanged(newConfig: Configuration) {",
         "    override fun onConfigurationChanged(newConfig: Configuration) {\n        inlineVoice.close()"),
        ("    override fun onComputeInsets(outInsets: Insets) {",
         "    override fun onComputeInsets(outInsets: Insets) {\n"
         "        val panel = inlineVoice.currentPanel()\n"
         "        if (panel != null && panel.height > 0) {\n"
         "            panel.getLocationInWindow(inputViewLocation)\n"
         "            outInsets.contentTopInsets = inputViewLocation[1]\n"
         "            outInsets.visibleTopInsets = inputViewLocation[1]\n"
         "            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE\n"
         "            return\n"
         "        }"),
        ('    ) {\n        composingText = ""\n        Timber.d("onStartInput:',
         '    ) {\n        ImeDiagnostics.focus(attribute)\n        inlineVoice.close()\n        composingText = ""\n        Timber.d("onStartInput:'),
        ("        inputView = newInputView\n        return newInputView",
         "        inputView = newInputView\n        if (isInputViewShown) watchDiagnosticFrame()\n        return newInputView"),
        ('        Timber.d("onStartInputView: restarting=$restarting")',
         '        ImeDiagnostics.startView(attribute, restarting, keyboardPreinflated)\n'
         '        Timber.d("onStartInputView: restarting=$restarting")'),
        ("            inputView?.startInput(attribute, restarting)\n",
         '''            if (inputView != null && chineseInterface != UiLanguage.usesChinese(this)) {
                themeScope?.let { replaceInputViews(it) }
            }
            inputView?.startInput(attribute, restarting)
            watchDiagnosticFrame()
            inlineVoice.scheduleWarmup()
'''),
        ("    override fun onFinishInputView(finishingInput: Boolean) {",
         '''    private fun watchDiagnosticFrame() {
        if (ImeDiagnostics.enabled) {
            ImeDiagnostics.watchFrame(inputView?.keyboardView) { rime.run { statusCached.schemaId } }
        }
    }

    override fun onFinishInput() {
        ImeDiagnostics.hide("focus_lost")
        super.onFinishInput()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        ImeDiagnostics.hide(if (finishingInput) "focus_lost" else "window_hidden")
        inlineVoice.close()'''),
        ("                    commitText(it.data.text)\n", "                    commitText(it.data.text, it.trace)\n"),
        ('''    fun commitText(text: String) {
        val ic = currentInputConnection ?: return

        // when composing text equals commit content, finish composing text as-is
        if (composingText.isNotEmpty() && composingText == text) {
            ic.finishComposingText()
        } else {
            ic.commitText(text, 1)
        }
''', '''    fun commitText(text: String, trace: ImeDiagnostics.Action? = null) {
        val ic = currentInputConnection ?: return

        // when composing text equals commit content, finish composing text as-is
        val committed = if (composingText.isNotEmpty() && composingText == text) {
            ic.finishComposingText()
        } else {
            ic.commitText(text, 1)
        }
        if (committed && trace != null) ImeDiagnostics.commit(trace, text)
'''),
        ('''            postRimeJob {
                processKey(keyVal, modifiers, isVirtual = false)
''', '''            val trace = if (modifiers.release) null else ImeDiagnostics.action()
            postRimeJob {
                processKey(keyVal, modifiers, isVirtual = false, trace = trace)
'''),
        ("    ): Boolean {\n        if (inputDeviceManager.evaluateOnKeyDown",
         "    ): Boolean {\n"
         "        if (keyCode == KeyEvent.KEYCODE_BACK && inlineVoice.currentPanel() != null) {\n"
         "            consumedVoiceBack = true\n"
         "            inlineVoice.dismissPanel()\n"
         "            return true\n"
         "        }\n"
         "        if (inputDeviceManager.evaluateOnKeyDown"),
        ("    ): Boolean = forwardKeyEvent(event) || super.onKeyUp(keyCode, event)",
         "    ): Boolean {\n"
         "        if (keyCode == KeyEvent.KEYCODE_BACK && consumedVoiceBack) {\n"
         "            consumedVoiceBack = false\n"
         "            return true\n"
         "        }\n"
         "        return forwardKeyEvent(event) || super.onKeyUp(keyCode, event)\n"
         "    }"),
    ])
    patch(source, output, KOTLIN + "ime/keyboard/CommonKeyboardActionListener.kt", [
        ("import android.view.KeyEvent\n",
         "import android.view.KeyEvent\nimport com.osfans.trime.unified.ImeDiagnostics\n"),
        ("                val modifiers = KeyModifiers.fromMetaState(m).modifiers\n",
         "                val modifiers = KeyModifiers.fromMetaState(m).modifiers\n                val trace = ImeDiagnostics.action()\n"),
        ("                    if (processKey(value, modifiers)) {",
         "                    if (processKey(value, modifiers, trace = trace)) {"),
        ("                val index = arg.toIntOrNull() ?: return\n",
         "                val index = arg.toIntOrNull() ?: return\n                val trace = ImeDiagnostics.action()\n"),
        ("                        api.selectCandidate(index, false)\n", "                        api.selectCandidate(index, false, trace)\n"),
        ("KeyEvent.KEYCODE_VOICE_ASSIST -> switchToVoiceInputMethod()", "KeyEvent.KEYCODE_VOICE_ASSIST -> service.openUnifiedVoice()"),
        ("KeyEvent.KEYCODE_EISU -> keyboardWindow.switchKeyboard(action.select)",
         '''KeyEvent.KEYCODE_EISU -> {
                            val type = service.currentInputEditorInfo?.inputType ?: android.text.InputType.TYPE_NULL
                            if (action.select == "number" && type and android.text.InputType.TYPE_MASK_CLASS ==
                                android.text.InputType.TYPE_CLASS_TEXT) showQuickSymbols()
                            else keyboardWindow.switchKeyboard(action.select)
                        }'''),
        ("                    \"menu_keyboard\" -> windowManager.attachWindow(SwitchOptionWindow(di))",
         '''                    "unified_tools" -> windowManager.attachWindow(com.osfans.trime.unified.KeyboardToolsWindow(di))
                    "unified_language" -> toggleUnifiedLanguage()
                    "unified_symbols" -> showQuickSymbols()
                    "unified_edit" -> windowManager.attachWindow(com.osfans.trime.unified.QuickEditWindow(di))
                    "menu_keyboard" -> windowManager.attachWindow(SwitchOptionWindow(di))'''),
        ("            private fun handleLiquidKeyboard(arg: String) {", '''            private fun showQuickSymbols() {
                windowManager.attachWindow(com.osfans.trime.unified.QuickSymbolsWindow(di) {
                    windowManager.attachWindow(LiquidWindow)
                    liquidWindow.openRecentSymbols()
                })
            }

            private fun toggleUnifiedLanguage() {
                service.postRimeJob {
                    if (selectedSchemaId() in setOf("melt_eng", "wanxiang_english")) {
                        val preferred = com.osfans.trime.unified.InputOptions.chineseSchema(service)
                        val schemata = selectedSchemata()
                        val target = schemata.firstOrNull { it.id == preferred }
                            ?: schemata.firstOrNull { it.id == "rime_ice" }
                        if (target != null && selectSchema(target.id)) setRuntimeOption("ascii_mode", false)
                    } else {
                        val ascii = getRuntimeOption("ascii_mode")
                        if (!ascii) {
                            getRawInput().takeIf { it.isNotEmpty() }?.let {
                                service.commitText(it)
                                clearComposition()
                            }
                        }
                        setRuntimeOption("ascii_mode", !ascii)
                    }
                }
            }

            private fun handleLiquidKeyboard(arg: String) {'''),
    ])
    patch(source, output, KOTLIN + "TrimeApplication.kt", [
        ("import androidx.preference.PreferenceManager\n",
         "import androidx.preference.PreferenceManager\nimport androidx.work.Configuration as WorkConfiguration\n"),
        ("class TrimeApplication : Application() {\n",
         "class TrimeApplication : Application(), WorkConfiguration.Provider {\n"
         "    override val workManagerConfiguration: WorkConfiguration\n"
         "        get() = WorkConfiguration.Builder().build()\n\n"),
        ("    override fun onCreate() {\n        super.onCreate()\n",
         "    override fun onCreate() {\n        super.onCreate()\n"
         "        if (com.osfans.trime.unified.ImeDiagnostics.isIsolatedProcess(this)) return\n"),
        ("        instance = this\n", "        instance = this\n        com.osfans.trime.unified.ImeDiagnostics.install(ctx)\n"),
    ])
    patch(source, output, KOTLIN + "worker/BackgroundSyncWork.kt", [
        ("import androidx.work.Configuration\n", ""),
        ("            WorkManager.initialize(context, Configuration.Builder().build())\n", ""),
    ])
    patch(source, output, KOTLIN + "core/data/DataManager.kt", [
        ("                -> appContext.assets.copyFile(it.path)\n",
         "                -> if (it.path != \"rime/suishen_grammar.custom.yaml\" || !externalFilesDir.resolve(it.path).isFile) {\n"
         "                    appContext.assets.copyFile(it.path)\n"
         "                }\n"),
        ("                -> removePath(it.path).getOrThrow()\n",
         "                -> {\n"
         "                    // Keep the previously bundled model available when upgrading.\n"
         f"                    if (it.path != \"rime/{GRAMMAR_NAME}\") removePath(it.path).getOrThrow()\n"
         "                }\n"),
    ])
    apply_diagnostics(source, output)
    apply_settings_shortcuts(source, output)
    apply_privacy(source, output)
    apply_keyboard_access(source, output)
    apply_candidate_pages(source, output)
    apply_candidate_origin(source, output)
    apply_floating_keyboard(source, output)
    apply_english_predictions(output)

    app = output / "app/src/main"
    unified = output / KOTLIN / "unified"
    shutil.copytree(HERE / "src/unified", unified, dirs_exist_ok=True)
    shutil.copytree(HERE / "res", app / "res", dirs_exist_ok=True)
    (app / "assets").mkdir(exist_ok=True)
    english_manifest = json.loads((HERE / "keyboard/english_model.json").read_text(encoding="utf-8"))
    for filename in ("english_next.tsv", "english_spelling.tsv", "english_prefix.tsv"):
        verify(HERE / "keyboard" / filename, english_manifest["assets"][filename])
    continuation_manifest = json.loads((HERE / "keyboard/english_continuation.json").read_text(encoding="utf-8"))
    continuation = HERE / "keyboard/english_continuation.tsv"
    verify(continuation, continuation_manifest["table_sha256"])
    shutil.copy2(continuation, app / "assets" / continuation.name)
    (app / "assets/licenses").mkdir(exist_ok=True)
    shutil.copy2(HERE / "ENGLISH-CONTINUATION.md", app / "assets/licenses/ENGLISH-CONTINUATION.md")
    shutil.copy2(HERE / "TYPOS-MIT.txt", app / "assets/licenses/TYPOS-MIT.txt")
    for corpus in ("ime-selftest.tsv", "ime-holdout.tsv", "ime-holdout-v2.tsv",
                   "ime-inline-mixed.tsv", "voice-v1.tsv"):
        shutil.copy2(HERE / "res-selftest" / corpus, app / "assets" / corpus)
    shutil.copytree(HERE / "res-selftest/voice-audio-v1", app / "assets/voice-audio-v1", dirs_exist_ok=True)
    voice = BRIDGE / "voice"
    for filename in ("VoicePanel.java", "VoiceCapture.java", "VoiceEngine.java", "VoiceRuntime.java", "VoicePhraseHints.java", "SpeechSegments.java",
                     "SpeechCaptureBuffer.java", "QuietSpeechDetector.java"):
        java = (voice / filename).read_text(encoding="utf-8")
        java = java.replace("package local.rime.voice;", "package com.osfans.trime.unified;")
        if filename == "VoicePanel.java":
            java = java.replace("import local.rime.ui.UiStyle;", "import local.rime.ui.UiStyle;\nimport com.osfans.trime.R;")
            java = java.replace("返回同文键盘", "返回键盘").replace("style.dp(compact ? 18 : 36)", "style.dp(compact ? 22 : 33)")
            for icon in ("mic", "stop", "arrow_back"):
                java = java.replace(f"R.drawable.{icon}", f"R.drawable.unified_voice_{icon}")
                shutil.copy2(voice / f"res/drawable/{icon}.xml", app / f"res/drawable/unified_voice_{icon}.xml")
        save(unified / filename, java)
    ui = app / "java/local/rime/ui"
    ui.mkdir(parents=True, exist_ok=True)
    shutil.copy2(BRIDGE / "ui/UiStyle.java", ui)


def apply_english_predictions(output):
    def extend(file, replacements):
        relative = KOTLIN + file
        path = output / relative
        save(path, replace_pinned(path.read_text(encoding="utf-8"), relative, replacements))

    extend("core/Rime.kt", [
        ("        lastAsciiTipsText = asciiTipsText(getRimeStatus())\n        if (trace != null && value == 0x20)",
         "        val before = getRimeStatus()\n"
         "        lastAsciiTipsText = asciiTipsText(before)\n"
         "        val englishSpace = value == 0x20 && modifiers == 0 && before.isComposing &&\n"
         "            before.schemaId == \"melt_eng\" && !before.isAsciiMode\n"
         "        if (trace != null && value == 0x20)"),
        ("emitResponse(trace = trace, pageDelta = pageDelta)",
         "emitResponse(trace = trace, pageDelta = pageDelta, englishSpace = handled && englishSpace)"),
        ("private fun emitResponse(commit: CommitProto? = null, trace: ImeDiagnostics.Action? = null, pageDelta: Int = 0)",
         "private fun emitResponse(commit: CommitProto? = null, trace: ImeDiagnostics.Action? = null,\n"
         "        pageDelta: Int = 0, englishSpace: Boolean = false)"),
        ("        val result = commit ?: response.commit",
         "        val selected = commit ?: response.commit\n"
         "        val text = selected.text\n"
         "        val result = if (englishSpace && !response.status.isComposing &&\n"
         "            text != null && text.lastOrNull()?.isLetterOrDigit() == true) CommitProto(text + \" \") else selected"),
    ])
    extend("ime/core/TrimeInputMethodService.kt", [
        ("        ImeDiagnostics.focus(attribute)\n",
         "        ImeDiagnostics.focus(attribute)\n"
         "        val englishSuggestions = com.osfans.trime.unified.EnglishContinuation.allowedEditor(attribute)\n"
         "        val correction = englishSuggestions && com.osfans.trime.unified.InputOptions.englishCorrection(this)\n"
         "        val completion = englishSuggestions && com.osfans.trime.unified.InputOptions.englishCompletion(this)\n"
         "        val moreSentences = com.osfans.trime.unified.InputOptions.sentenceAlternatives(this)\n"),
        ("            setRuntimeOption(\"_suishen_hide_origin\",",
         "            setRuntimeOption(\"_suishen_disable_english_correction\", !correction)\n"
         "            setRuntimeOption(\"_suishen_disable_english_completion\", !completion)\n"
         "            setRuntimeOption(\"_suishen_disable_sentence_alternatives\", !moreSentences)\n"
         "            setRuntimeOption(\"_suishen_hide_origin\","),
        ("    private fun watchDiagnosticFrame() {",
         "    internal val englishSpaceLabel: Boolean\n"
         "        get() = rime.run { statusCached.isAsciiMode || statusCached.schemaId == \"melt_eng\" }\n\n"
         "    private fun watchDiagnosticFrame() {"),
    ])
    extend("ime/keyboard/KeyView.kt", [
        ("        val label = key.getLabel().let {",
         "        val label = if (isSpace && service.englishSpaceLabel) \"English\" else key.getLabel().let {"),
    ])
    extend("ime/bar/ui/AlwaysUi.kt", [
        ("        Dictation,\n", "        Dictation,\n        EnglishContinuation,\n"),
        ("    private val dictation = FrameLayout(ctx)",
         "    private val continuations = FrameLayout(ctx)\n"
         "    fun setContinuations(view: View) {\n"
         "        continuations.addView(view, continuations.lParams(view.matchParent, view.matchParent))\n"
         "    }\n\n"
         "    private val dictation = FrameLayout(ctx)"),
        ("            add(dictation, lParams(matchParent, matchParent))",
         "            add(dictation, lParams(matchParent, matchParent))\n"
         "            add(continuations, lParams(matchParent, matchParent))"),
    ])
    extend("ime/core/InputView.kt", [
        ("            is RimeMessage.BulkCandidatesMessage -> {",
         "            is RimeMessage.StatusMessage -> broadcaster.onInputStatusUpdate(it.data)\n\n"
         "            is RimeMessage.BulkCandidatesMessage -> {"),
    ])
    extend("ime/bar/InputBarDelegate.kt", [
        ("import com.osfans.trime.core.RimeMessage\n",
         "import com.osfans.trime.core.RimeMessage\nimport com.osfans.trime.core.SchemaItem\n"
         "import com.osfans.trime.core.StatusProto\nimport com.osfans.trime.unified.EnglishContinuation\n"
         "import com.osfans.trime.unified.InputOptions\n"),
        ("    private fun evalAlwaysUiState() {",
         '''    private val english by lazy {
        EnglishContinuation(context, service, scope, ::englishSuggestionsAllowed,
            { barStateMachine.currentState == QuickBarStateMachine.State.Always &&
                alwaysUi.currentState == AlwaysUi.State.EnglishContinuation },
            ::evalAlwaysUiState)
    }

    private fun englishSuggestionsAllowed(): Boolean {
        val status = rime.run { statusCached }
        return status.schemaId == "melt_eng" && !status.isAsciiMode && !status.isComposing &&
            service.isInputViewShown && InputOptions.englishContinuation(context) &&
            EnglishContinuation.allowedContext(service.currentInputEditorInfo)
    }

    private var selectionStart = -1
    private var selectionEnd = -1
    private var composing = false

    override fun onSelectionUpdate(start: Int, end: Int) {
        selectionStart = start
        selectionEnd = end
        english.update(start, end)
    }

    override fun onInputStatusUpdate(value: StatusProto) {
        val finishedWord = composing && !value.isComposing
        composing = value.isComposing
        if (value.isComposing || value.isAsciiMode) {
            english.clear()
        } else if (finishedWord) {
            english.update(selectionStart, selectionEnd)
        }
    }

    private fun resetContinuations() {
        selectionStart = -1
        selectionEnd = -1
        composing = false
        english.clear()
    }

    override fun onRimeSchemaUpdated(schema: SchemaItem) = resetContinuations()

    private fun evalAlwaysUiState() {'''),
        ("                isInlineSuggestionPresent -> AlwaysUi.State.InlineSuggestion",
         "                isInlineSuggestionPresent -> AlwaysUi.State.InlineSuggestion\n"
         "                english.visible -> AlwaysUi.State.EnglishContinuation"),
        ("            hideKeyboardButton.apply {",
         "            setContinuations(english.view)\n            hideKeyboardButton.apply {"),
        ("        alwaysUi.refreshColors()\n", "        alwaysUi.refreshColors()\n        english.refreshColors()\n"),
        ("    override fun onStartInput(info: EditorInfo) {",
         "    override fun onStartInput(info: EditorInfo) {\n        resetContinuations()"),
    ])


def apply_privacy(source, output):
    service = KOTLIN + "ime/core/TrimeInputMethodService.kt"
    current = (output / service).read_text(encoding="utf-8")
    save(output / service, replace_pinned(current, service, [
        ("        ImeDiagnostics.focus(attribute)\n",
         "        com.osfans.trime.unified.PrivacyControls.enter(attribute)\n"
         "        ImeDiagnostics.focus(attribute)\n"),
        ("            setNullInputType(isNullType)\n",
         "            setNullInputType(isNullType)\n"
         '            setRuntimeOption("_suishen_private", com.osfans.trime.unified.PrivacyControls.enabled ||\n'
         "                attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0)\n"
         '            setRuntimeOption("_suishen_hide_origin", !com.osfans.trime.unified.InputOptions.explain(this@TrimeInputMethodService))\n'),
        ("        ImeDiagnostics.hide(\"focus_lost\")\n        super.onFinishInput()",
         "        ImeDiagnostics.hide(\"focus_lost\")\n"
         "        inlineVoice.close()\n"
         "        com.osfans.trime.unified.PrivacyControls.enter(null)\n        super.onFinishInput()"),
        ("        ImeDiagnostics.startView(attribute, restarting, keyboardPreinflated)\n",
         "        com.osfans.trime.unified.PrivacyControls.keyboardActive = true\n"
         "        ImeDiagnostics.startView(attribute, restarting, keyboardPreinflated)\n"),
        ("    override fun onFinishInputView(finishingInput: Boolean) {\n",
         "    override fun onFinishInputView(finishingInput: Boolean) {\n"
         "        com.osfans.trime.unified.PrivacyControls.keyboardActive = false\n"),
        ("        InputFeedbackManager.textCommitSpeak(text)",
         "        if (!com.osfans.trime.unified.PrivacyControls.blocksHistory) InputFeedbackManager.textCommitSpeak(text)"),
    ]))
    patch(source, output, KOTLIN + "data/db/ClipboardHelper.kt", [
        ("import com.osfans.trime.util.WeakHashSet",
         "import com.osfans.trime.unified.PrivacyControls\nimport com.osfans.trime.util.WeakHashSet"),
        ("        val clip = clipboardManager.primaryClip ?: return",
         "        if (PrivacyControls.blocksHistory || !enabledPref.getValue()) return\n"
         "        val clip = clipboardManager.primaryClip ?: return"),
        ("                if (bean.text.isNullOrBlank()) return@withLock",
         "                if (bean.text.isNullOrBlank() || !enabledPref.getValue() ||\n"
         "                    !PrivacyControls.mayRemember(clip.description, bean.text)\n"
         "                ) return@withLock"),
        ("    fun allBeans() = clbDao.allBeans()",
         "    fun allBeans() = clbDao.allBeans()\n\n    fun quickEntries() = clbDao.quickClipboardEntries()"),
        ("        launch { removeOutdated() }",
         "        launch {\n            mutex.withLock {\n                removeOutdated()\n"
         "                updateItemCount()\n            }\n        }"),
        ("    suspend fun pin(id: Int) = clbDao.updatePinned(id, true)\n\n"
         "    suspend fun unpin(id: Int) = clbDao.updatePinned(id, false)",
         "    suspend fun pin(id: Int) = mutex.withLock { clbDao.updatePinned(id, true) }\n\n"
         "    suspend fun unpin(id: Int) = mutex.withLock { clbDao.updatePinned(id, false) }"),
        ("                        updateLastBean(it.copy(time = bean.time))\n"
         "                        clbDao.updateTime(it.id, bean.time)",
         "                        clbDao.updateTime(it.id, bean.time)\n"
         "                        updateLastBean(it.copy(time = bean.time))"),
        ("    suspend fun delete(id: Int) {\n        clbDao.delete(id)\n        updateItemCount()\n    }",
         "    suspend fun delete(id: Int) = mutex.withLock {\n"
         "        clbDao.delete(id)\n"
         "        if (lastBean?.id == id) invalidatePreview()\n"
         "        updateItemCount()\n    }"),
        ("    suspend fun deleteAll(skipUnpinned: Boolean = true) {\n"
         "        if (skipUnpinned) {\n            clbDao.deleteAllUnpinned()\n"
         "        } else {\n            clbDao.deleteAll()\n        }\n        updateItemCount()\n    }",
         "    suspend fun deleteAll(skipUnpinned: Boolean = true) = mutex.withLock {\n"
         "        if (skipUnpinned) clbDao.deleteAllUnpinned() else clbDao.deleteAll()\n"
         "        if (!skipUnpinned || lastBean?.let { clbDao.get(it.id) } == null) invalidatePreview()\n"
         "        updateItemCount()\n    }\n\n"
         "    private fun invalidatePreview() {\n"
         "        lastBean = null\n"
         "        onUpdateListeners.forEach { it.onUpdate(DatabaseBean()) }\n    }"),
        ("                    .sortedBy { it.id }\n                    .getOrNull(unpinned.size - limit)\n"
         "            clbDao.deletedUnpinnedEarlierThan(outdated?.time ?: System.currentTimeMillis())",
         "                    .sortedWith(compareBy<DatabaseBean> { it.time }.thenBy { it.id })\n"
         "                    .take(unpinned.size - limit)\n            clbDao.delete(outdated)"),
    ])
    patch(source, output, KOTLIN + "data/db/DatabaseDao.kt", [
        ("import androidx.room.Update", "import androidx.room.Update\nimport kotlinx.coroutines.flow.Flow"),
        ("    fun allBeans(): PagingSource<Int, DatabaseBean>",
         '''    fun allBeans(): PagingSource<Int, DatabaseBean>

    @Query("""
        SELECT * FROM (
            SELECT * FROM ${DatabaseBean.TABLE_NAME} WHERE pinned=1 ORDER BY time DESC, id DESC LIMIT 6
        ) UNION ALL SELECT * FROM (
            SELECT * FROM ${DatabaseBean.TABLE_NAME} WHERE pinned=0 ORDER BY time DESC, id DESC LIMIT 12
        ) ORDER BY pinned DESC, time DESC, id DESC
    """)
    fun quickClipboardEntries(): Flow<List<DatabaseBean>>'''),
    ])
    patch(source, output, KOTLIN + "ime/clipboard/ClipboardWindow.kt", [
        ("import android.view.View\n", """import android.view.View
import android.view.inputmethod.EditorInfo
import com.osfans.trime.ime.broadcast.InputBroadcastReceiver
import com.osfans.trime.unified.PrivacyControls
import com.osfans.trime.unified.afterComposition
"""),
        ('class ClipboardWindow(di: DI, private val initialTab: Int = 0) : BoardWindow.BarBoardWindow(di) {',
         'class ClipboardWindow(di: DI, private val initialTab: Int = 0) : BoardWindow.BarBoardWindow(di), InputBroadcastReceiver {'),
        ("    override fun onCreateView() = ClipboardLayout", """    override fun onStartInput(info: EditorInfo) {
        windowManager.attachWindow(KeyboardWindow)
    }

    override fun onCreateView() = ClipboardLayout"""),
        ("    override fun onCreateBarView(): View = clipboardLayout.titleUi.root", """    private fun paste(text: String) = service.afterComposition {
        if (!PrivacyControls.blocksHistory) {
            service.commitText(text)
            if (clipboardReturnAfterPaste && windowManager.isAttached(this)) {
                windowManager.attachWindow(KeyboardWindow)
            }
        }
    }

    override fun onCreateBarView(): View = clipboardLayout.titleUi.root"""),
        *[
            ("                service.commitText(text)\n                if (clipboardReturnAfterPaste) {\n"
             "                    windowManager.attachWindow(KeyboardWindow)\n                }\n"
             "            }\n\n            override fun " + next_action,
             "                paste(text)\n            }\n\n            override fun " + next_action)
            for next_action in ("onPin", "onEdit")
        ],
    ])
    patch(source, output, KOTLIN + "ime/bar/InputBarDelegate.kt", [
        ("import com.osfans.trime.R\n", "import com.osfans.trime.R\nimport com.osfans.trime.unified.UiLanguage\n"),
        ("        candidateUi.unrollButton.setIcon(R.drawable.ic_baseline_expand_more_24)",
         '''        candidateUi.unrollButton.setText(UiLanguage.text(context, "更多", "More"))
        candidateUi.unrollButton.contentDescription = UiLanguage.text(context, "更多候选", "More candidates")'''),
        ("        candidateUi.unrollButton.setIcon(R.drawable.ic_baseline_expand_less_24)",
         '''        candidateUi.unrollButton.setText(UiLanguage.text(context, "收起", "Close"))
        candidateUi.unrollButton.contentDescription = UiLanguage.text(context, "收起候选，返回键盘", "Close candidates and return to the keyboard")'''),
        ("import com.osfans.trime.data.db.ClipboardHelper",
         "import com.osfans.trime.unified.PrivacyControls\nimport com.osfans.trime.unified.afterComposition\n"
         "import com.osfans.trime.data.db.ClipboardHelper"),
        ("        if (!clipboardSuggestion) return@OnClipboardUpdateListener\n        service.lifecycleScope.launch {\n            if (it.text.isNullOrEmpty()) {",
         "        service.lifecycleScope.launch {\n"
         "            if (!clipboardSuggestion || PrivacyControls.blocksHistory || it.text.isNullOrEmpty()) {"),
        ("                isClipboardFresh -> AlwaysUi.State.Clipboard",
         "                isClipboardFresh && clipboardSuggestion && !PrivacyControls.blocksHistory -> AlwaysUi.State.Clipboard"),
        ("    private fun evalAlwaysUiState() {", '''    fun setDictationActions(actions: View?) {
        alwaysUi.setDictationActions(actions)
        view.visibility = if (hideQuickBar && actions == null) View.GONE else View.VISIBLE
        evalAlwaysUiState()
    }

    private fun evalAlwaysUiState() {'''),
        ("                isClipboardFresh && clipboardSuggestion && !PrivacyControls.blocksHistory -> AlwaysUi.State.Clipboard",
         "                alwaysUi.hasDictation -> AlwaysUi.State.Dictation\n"
         "                isClipboardFresh && clipboardSuggestion && !PrivacyControls.blocksHistory -> AlwaysUi.State.Clipboard"),
        ("                    content?.let { service.commitText(it) }",
         "                    if (content != null && !PrivacyControls.blocksHistory) service.afterComposition {\n"
         "                        if (!PrivacyControls.blocksHistory) service.commitText(content)\n"
         "                    }"),
        ("                    ClipboardHelper.lastBean?.let {",
         "                    ClipboardHelper.lastBean?.takeUnless { PrivacyControls.blocksHistory }?.let {"),
        ("    override fun onStartInput(info: EditorInfo) {\n        evalAlwaysUiState()",
         "    override fun onStartInput(info: EditorInfo) {\n"
         "        if (PrivacyControls.blocksHistory) dismissClipboardSuggestion()\n        evalAlwaysUiState()"),
    ])
    listener = KOTLIN + "ime/keyboard/CommonKeyboardActionListener.kt"
    save(output / listener, replace_pinned((output / listener).read_text(encoding="utf-8"), listener, [
        ("                    windowManager.attachWindow(ClipboardWindow(di))",
         '                    handleClipboardWindow("0")'),
        ("                windowManager.attachWindow(ClipboardWindow(di, tabIndex))",
         '''                if (tabIndex == 1) {
                    if (!com.osfans.trime.unified.PrivacyControls.blocksHistory) windowManager.attachWindow(ClipboardWindow(di, 1))
                } else {
                    windowManager.attachWindow(com.osfans.trime.unified.QuickClipboardWindow(di) {
                        windowManager.attachWindow(ClipboardWindow(di))
                    })
                }'''),
    ]))


def apply_settings_shortcuts(source, output):
    pref_ui = KOTLIN + "data/prefs/PreferenceDelegateUi.kt"
    expected_titles = source.read(TRIME_ROOT + pref_ui).decode("utf-8").count("        val title: Int,")
    if expected_titles != 7:
        raise ValueError("Unexpected Trime preference title definitions")
    patch(source, output, pref_ui, [
        ("    abstract fun createUi(context: Context): T", "    abstract val title: Int\n    abstract fun createUi(context: Context): T"),
    ])
    save(output / pref_ui, (output / pref_ui).read_text(encoding="utf-8")
         .replace("        val title: Int,", "        override val title: Int,"))
    patch(source, output, KOTLIN + "data/prefs/PreferenceDelegateFragment.kt", [
        ("import android.os.Bundle\n",
         "import android.os.Bundle\nimport android.view.View\nimport com.osfans.trime.data.theme.ThemeManager\n"
         "import com.osfans.trime.ui.main.MainActivity\n"),
        ("                preferenceProvider.createUi(screen)\n",
         '''                val prefs = AppPrefs.defaultInstance()
                val effect = when (preferenceProvider) {
                    prefs.keyboard -> "调整键位、高度、候选字号及按键反馈。"
                    prefs.candidates -> "调整选词列表和预编辑窗口的显示方式。"
                    prefs.clipboard -> "调整本机剪贴板历史及粘贴行为。"
                    prefs.general -> "调整应用行为、界面语言及默认操作。"
                    prefs.advanced -> "调整 Rime 路径、部署和输入引擎选项。"
                    ThemeManager.prefs -> "调整键盘主题和浅色、深色配色。"
                    else -> null
                }
                if (effect != null) screen.addPreference(Preference(requireContext()).apply {
                    order = Int.MIN_VALUE
                    summary = effect
                    isSelectable = false
                })
                preferenceProvider.createUi(screen)
'''),
        ("    fun evaluateVisibility() {", '''    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val field = requireActivity().intent.getStringExtra(MainActivity.EXTRA_SETTINGS_FIELD)
        if (field != null && findPreference<Preference>(field) != null) {
            requireActivity().intent.removeExtra(MainActivity.EXTRA_SETTINGS_FIELD)
            listView.post { if (this.view != null) scrollToPreference(field) }
        }
    }

    fun evaluateVisibility() {'''),
    ])
    patch(source, output, KOTLIN + "ui/main/settings/KeyboardSettingsFragment.kt", [
        ("import com.osfans.trime.data.prefs.AppPrefs\n",
         "import com.osfans.trime.R\nimport com.osfans.trime.data.prefs.AppPrefs\n"),
        ("    override fun onPreferenceUiCreated(screen: PreferenceScreen) {",
         '''    override fun onPreferenceUiCreated(screen: PreferenceScreen) {
        val keyboard = AppPrefs.defaultInstance().keyboard
        for (setting in listOf(keyboard.vibrateOnKeyPress, keyboard.soundOnKeyPress)) {
            screen.findPreference<Preference>(setting.key)?.apply {
                isEnabled = false
                setSummary(R.string.unified_feedback_managed)
            }
        }'''),
    ])
    patch(source, output, KOTLIN + "ime/keyboard/Keyboard.kt", [
        ("        ) { context.dp(it) }\n\n    private val expandKeypressArea",
         "        ) { context.dp(it) }.let { height ->\n"
         "            val scale = AppPrefs.defaultInstance().keyboard.heightScale.getValue().coerceIn(85, 130)\n"
         "            val scaled = (height * scale + 50) / 100\n"
         "            val availableDp = context.resources.configuration.screenHeightDp\n"
         "            if (context.isLandscapeMode() && availableDp in 1..479) {\n"
         "                // Leave space above the keyboard for the current editor on short screens.\n"
         "                scaled.coerceAtMost(context.dp(availableDp * 48 / 100))\n"
         "            } else scaled\n"
         "        }\n\n    private val expandKeypressArea"),
        ("            val isSplit = context.isLandscapeMode() && landscapePercent > 0",
         '''            val isSplit = context.resources.configuration.smallestScreenWidthDp >= 600 &&
                context.resources.configuration.screenWidthDp >= 600 &&
                com.osfans.trime.unified.InputOptions.split(context) &&
                !com.osfans.trime.unified.InputOptions.floating(context) && landscapePercent > 0'''),
        ("                        if (expandKeypressArea) spacers.add(Triple(xPos, gap, row))\n", ""),
    ])
    patch(source, output, KOTLIN + "ime/candidates/CandidateItemUi.kt", [
        ("import com.osfans.trime.core.CandidateProto\n",
         "import com.osfans.trime.core.CandidateProto\nimport com.osfans.trime.data.prefs.AppPrefs\n"),
        ("    private val textSize = theme.style.candidateTextSize",
         "    private val textSize = theme.style.candidateTextSize *\n"
         "        (AppPrefs.defaultInstance().keyboard.candidateFontScale.getValue().coerceIn(85, 140) / 100f)"),
    ])


def apply_keyboard_access(source, output):
    patch(source, output, KOTLIN + "ime/keyboard/KeyboardWindow.kt", [
        ("import android.view.View\n", "import android.view.Gravity\nimport android.view.View\n"
         "import com.osfans.trime.unified.InputOptions\n"),
        ("    private var allowedWidth: Int = 0",
         '''    private var allowedWidth: Int = 0
    private var hand: InputOptions.Hand = effectiveHand()
    private var split = InputOptions.split(context)

    private fun effectiveHand() = if (context.resources.configuration.isLandscape() || InputOptions.floating(context)) InputOptions.Hand.FULL
        else InputOptions.hand(context)

    private fun fitWidth(width: Int) = if (hand == InputOptions.Hand.FULL) width else width * 78 / 100'''),
        ("            return containerWidth", "            return fitWidth(containerWidth)"),
        ("        allowedWidth = width\n        return width", "        allowedWidth = width\n        return fitWidth(width)"),
        ("                add(it, lParams(matchParent, matchParent))",
         '''                val params = when (hand) {
                    InputOptions.Hand.FULL -> lParams(matchParent, matchParent)
                    InputOptions.Hand.LEFT -> FrameLayout.LayoutParams(computeAllowedWidth(), matchParent, Gravity.LEFT)
                    InputOptions.Hand.RIGHT -> FrameLayout.LayoutParams(computeAllowedWidth(), matchParent, Gravity.RIGHT)
                }
                add(it, params)'''),
        ("    override fun onStartInput(info: EditorInfo) {",
         '''    override fun onStartInput(info: EditorInfo) {
        val requested = effectiveHand()
        val splitRequested = InputOptions.split(context)
        if (hand != requested || split != splitRequested) {
            hand = requested
            split = splitRequested
            refreshKeyboards(isAll = true)
        }'''),
    ])
    patch(source, output, KOTLIN + "ime/keyboard/KeyView.kt", [
        ("import android.view.KeyEvent\n",
         "import android.view.KeyEvent\nimport android.view.View\n"
         "import android.view.accessibility.AccessibilityNodeInfo\nimport android.os.Bundle\n"
         "import com.osfans.trime.R\nimport com.osfans.trime.unified.UiLanguage\n"
         "import com.osfans.trime.unified.VoiceOptions\nimport com.osfans.trime.unified.VoiceOptions.SpaceAction\n"),
        ("    private val deletedTextBuffer", '''    private val isSpace get() = key.getCode(KeyBehavior.CLICK) == KeyEvent.KEYCODE_SPACE
    private var holdingSpaceVoice = false

    override fun longPressDelayMs(default: Int): Int =
        if (isSpace && VoiceOptions.spaceAction(context) != SpaceAction.OFF) VoiceOptions.holdDelay(context) else default

    private val deletedTextBuffer'''),
        ("        hasPopup = key.popup.isNotEmpty()\n",
         "        hasPopup = key.popup.isNotEmpty()\n"
         "        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES\n"),
        ('''            if (it == "enter_labels") keyboardView.labelEnter else it
''', '''            when (it) {
                "enter_labels" -> keyboardView.labelEnter
                "中/英" -> if (service.chineseInterface) it else "ZH/EN"
                "退格" -> if (service.chineseInterface) it else "⌫"
                else -> it
            }
'''),
        ("        val symbol = key.symbolLabel\n", '''        val symbol = if (service.chineseInterface) key.symbolLabel else when (val caption = key.symbolLabel) {
            "中文" -> "ZH"
            "英文" -> "EN"
            "符号" -> "Sym"
            "剪切" -> "Cut"
            "复制" -> "Copy"
            "粘贴" -> "Paste"
            "剪贴" -> "Clips"
            "全选" -> "All"
            "菜单" -> "Menu"
            else -> caption
        }
'''),
        ("        onPress = {\n", '''        onPress = {
            if (isSpace) hasLongPress = VoiceOptions.spaceAction(context) != SpaceAction.OFF ||
                key.hasAction(KeyBehavior.LONG_CLICK)
'''),
        ("        onRelease = { behavior, isFromLongPress ->\n", '''        onRelease = release@{ behavior, isFromLongPress ->
            if (holdingSpaceVoice) {
                holdingSpaceVoice = false
                if (keyboard.firstPressedKeyIndex == id) keyboard.firstPressedKeyIndex = -1
                service.releaseSpaceVoice(canceled = false)
                return@release
            }
'''),
        ("        onLongClick = {\n            if (key.popup.isNotEmpty())", '''        onLongClick = longPress@{
            val spaceAction = if (isSpace) VoiceOptions.spaceAction(context) else SpaceAction.OFF
            if (spaceAction != SpaceAction.OFF) {
                setPressedState(false)
                dismissPopupPreview()
                if (keyboard.firstPressedKeyIndex == id) keyboard.firstPressedKeyIndex = -1
                val hold = spaceAction == SpaceAction.HOLD
                val opened = service.openSpaceVoice(hold)
                holdingSpaceVoice = hold && opened
                return@longPress
            }
            if (key.popup.isNotEmpty())'''),
        ("        onCancel = {\n", '''        onCancel = {
            if (holdingSpaceVoice) {
                holdingSpaceVoice = false
                if (keyboard.firstPressedKeyIndex == id) keyboard.firstPressedKeyIndex = -1
                service.releaseSpaceVoice(canceled = true)
            }
'''),
        ("    fun setPressedState(pressed: Boolean) {", '''    private fun accessibleLabel(): String {
        val action = key.getAction(KeyBehavior.CLICK)
        val localized = UiLanguage.contextFor(context)
        return when {
            action?.command == "unified_voice" -> localized.getString(R.string.unified_voice_button)
            action?.command == "unified_language" -> localized.getString(R.string.unified_key_switch)
            action?.code == KeyEvent.KEYCODE_DEL -> localized.getString(R.string.unified_key_backspace)
            action?.code == KeyEvent.KEYCODE_SPACE -> localized.getString(R.string.unified_key_space)
            action?.code == KeyEvent.KEYCODE_ENTER -> keyboardView.labelEnter
            action?.isModifierKey == true -> localized.getString(R.string.unified_key_caps)
            else -> key.getLabel()
        }
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = "android.widget.Button"
        info.text = accessibleLabel()
        info.isClickable = key.getAction(KeyBehavior.CLICK) != null
        val voiceSpace = isSpace && VoiceOptions.spaceAction(context) != SpaceAction.OFF
        info.isLongClickable = voiceSpace || key.hasAction(KeyBehavior.LONG_CLICK) || hasPopup
        if (info.isClickable) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
        if (voiceSpace) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(
                AccessibilityNodeInfo.ACTION_LONG_CLICK,
                UiLanguage.contextFor(context).getString(R.string.unified_short_dictation),
            ))
        } else if (info.isLongClickable) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        if (isEnabled && action == AccessibilityNodeInfo.ACTION_CLICK) {
            val keyAction = key.getAction(KeyBehavior.CLICK) ?: return false
            keyboardActionListener.onPress(keyAction.code)
            processKeyAction(keyAction, KeyBehavior.CLICK)
            sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_CLICKED)
            return true
        }
        if (isEnabled && action == AccessibilityNodeInfo.ACTION_LONG_CLICK) {
            if (isSpace && VoiceOptions.spaceAction(context) != SpaceAction.OFF) {
                return service.openSpaceVoice(hold = false)
            }
            if (key.hasAction(KeyBehavior.LONG_CLICK) || hasPopup) return performLongClick()
        }
        return super.performAccessibilityAction(action, arguments)
    }

    fun setPressedState(pressed: Boolean) {'''),
    ])
    patch(source, output, KOTLIN + "ime/keyboard/GestureFrame.kt", [
        ("    private fun startLongPressJob(", "    protected open fun longPressDelayMs(default: Int): Int = default\n\n    private fun startLongPressJob("),
        ("            delay(longPressTimeout.toLong())", "            delay(longPressDelayMs(longPressTimeout).toLong())"),
    ])


def apply_candidate_origin(source, output):
    patch(source, output, KOTLIN + "core/RimeProto.kt", [
        ("    val label: String,\n)\n\ndata class CompositionProto",
         '''    val label: String,
) {
    val displayComment: String get() = comment.substringBefore('\\u001f')

    val sourceLabel: String?
        get() {
            return when (val source = comment.substringAfter('\\u001f', "")) {
                "sentence" -> "组句模型"
                "dictionary" -> "基础词库"
                "phrase" -> "自定义短语"
                else -> source.removePrefix("user:").toIntOrNull()?.takeIf { source.startsWith("user:") }?.let {
                    if (it > 0) "用户词 · 选过 ${it} 次" else "用户词"
                }
            }
        }
}

data class CompositionProto'''),
    ])
    for relative, prop in (
        ("candidates/CandidateItemUi.kt", "item"),
        ("candidates/compact/CompactCandidateViewAdapter.kt", "item"),
        ("candidates/unrolled/PagingCandidateViewAdapter.kt", "item"),
        ("candidates/popup/LabeledCandidateItemUi.kt", "candidate"),
    ):
        path = KOTLIN + "ime/" + relative
        content = (output / path).read_text(encoding="utf-8")
        old = prop + ".comment"
        new = prop + ".displayComment"
        expected = 2 if prop == "candidate" else 1
        if content.count(new) == expected and old not in content:
            continue
        if content.count(old) != expected:
            raise ValueError(f"Unexpected candidate comment fields: {path}")
        save(output / path, content.replace(old, new))
    patch(source, output, KOTLIN + "ime/core/BaseInputView.kt", [
        ("            InputFeedbackManager.keyPressVibrate(view, longPress = true)\n",
         '''            InputFeedbackManager.keyPressVibrate(view, longPress = true)
            val origin = if (com.osfans.trime.unified.PrivacyControls.blocksHistory ||
                !com.osfans.trime.unified.InputOptions.explain(context)
            ) null else candidateSource(idx, text, global)
            if (!view.isAttachedToWindow || !view.isShown) return@launch
'''),
        ("                    menu.add(R.string.forget_this_word)",
         '''                    if (origin != null) menu.add(origin).isEnabled = false
                    menu.add(R.string.forget_this_word)'''),
        ("    private val navBarBackground", '''    protected open suspend fun candidateSource(idx: Int, text: String, global: Boolean): String? {
        if (!global) return null
        return kotlinx.coroutines.withTimeoutOrNull(750) {
            rime.runOnReady { getCandidates(idx, 1).firstOrNull()?.takeIf { it.text == text }?.sourceLabel }
        }
    }

    private val navBarBackground'''),
    ])
    relative = KOTLIN + "ime/composition/CandidatesView.kt"
    save(output / relative, replace_pinned((output / relative).read_text(encoding="utf-8"), relative, [
        ("    private var bottomInsets = 0\n", '''    private var bottomInsets = 0

    override suspend fun candidateSource(idx: Int, text: String, global: Boolean): String? {
        if (global) return super.candidateSource(idx, text, true)
        return candidates.candidates.getOrNull(idx)?.takeIf { it.text == text }?.sourceLabel
    }
'''),
    ]))


def apply_candidate_pages(source, output):
    root = KOTLIN + "ime/candidates/unrolled/"
    patch(source, output, root + "UnrolledCandidateLayout.kt", [
        ("import androidx.constraintlayout.widget.ConstraintLayout", "import android.widget.LinearLayout"),
        ("import splitties.views.dsl.constraintlayout.centerInParent\n"
         "import splitties.views.dsl.constraintlayout.lParams\n"
         "import splitties.views.dsl.core.add\n", "import com.osfans.trime.unified.CandidatePageControls\n"),
        (") : ConstraintLayout(context) {", ") : LinearLayout(context) {\n"
         "    internal val pages = CandidatePageControls(context, scope)\n"),
        ("        id = R.id.unrolled_candidate_view", "        orientation = VERTICAL\n        id = R.id.unrolled_candidate_view"),
        ('''        add(
            recyclerView,
            lParams {
                centerInParent()
            },
        )''', '''        addView(pages, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(recyclerView, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))'''),
        ("    fun refreshColors() {\n", "    fun refreshColors() {\n        pages.refreshColors()\n"),
    ])
    patch(source, output, root + "PagingCandidateViewAdapter.kt", [
        ("import androidx.paging.PagingDataAdapter\nimport androidx.recyclerview.widget.DiffUtil", "import androidx.recyclerview.widget.RecyclerView"),
        (''') : PagingDataAdapter<CandidateProto, CandidateViewHolder>(diffCallback) {
    companion object {
        private val diffCallback =
            object : DiffUtil.ItemCallback<CandidateProto>() {
                override fun areItemsTheSame(
                    oldItem: CandidateProto,
                    newItem: CandidateProto,
                ): Boolean = oldItem === newItem

                override fun areContentsTheSame(
                    oldItem: CandidateProto,
                    newItem: CandidateProto,
                ): Boolean = oldItem == newItem
            }
    }''', ''') : RecyclerView.Adapter<CandidateViewHolder>() {
    private var items: List<CandidateProto> = emptyList()

    override fun getItemCount() = items.size'''),
        ('''    fun refreshWith(offset: Int, highlightedIndex: Int) {
        this.offset = offset
        this.highlightedIndex = highlightedIndex
        refresh()
    }''', '''    @android.annotation.SuppressLint("NotifyDataSetChanged")
    fun replacePage(items: List<CandidateProto>, offset: Int = 0, highlightedIndex: Int = -1) {
        if (this.items.isEmpty() && items.isEmpty()) return
        this.items = items
        this.offset = offset
        this.highlightedIndex = highlightedIndex
        notifyDataSetChanged()
    }'''),
        ("        val item = getItem(position) ?: return", "        val item = items[position]"),
    ])
    relative = root + "window/BaseUnrolledCandidateWindow.kt"
    current = (output / relative).read_text(encoding="utf-8")
    save(output / relative, replace_pinned(current, relative, [
        ("import androidx.paging.Pager\nimport androidx.paging.PagingConfig\n", ""),
        ("import com.osfans.trime.ime.candidates.unrolled.CandidatesPagingSource\n", "import com.osfans.trime.core.Candidates\n"),
        ("import kotlinx.coroutines.flow.collectLatest\n", ""),
        ("import kotlinx.coroutines.launch\n", "import kotlinx.coroutines.launch\nimport kotlinx.coroutines.yield\n"),
        ('''    private var offsetJob: Job? = null

    private val candidatesPager by lazy {
        Pager(
            config = PagingConfig(
                pageSize = 48,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = {
                CandidatesPagingSource(
                    rime,
                    total = compactCandidate.adapter.total,
                    offset = adapter.offset,
                )
            },
        )
    }

    private var candidatesSubmitJob: Job? = null''', '''    private val pageSize = if (context.resources.configuration.screenHeightDp < 480) 12 else 24
    private var offsetJob: Job? = null
    private var pageJob: Job? = null
    private var stripOffset = -1
    private var page = 0
    private var generation = 0

    private fun showPage(index: Int, navigated: Boolean = false) {
        if (stripOffset < 0 || index < 0) return
        pageJob?.cancel()
        val request = ++generation
        val start = stripOffset + index * pageSize
        val highlighted = compactCandidate.adapter.highlightedIdx
        candidateLayout.pages.update(index + 1, false, false)
        adapter.replacePage(emptyList())
        pageJob = lifecycleCoroutineScope.launch {
            val items = rime.runOnReady { getCandidates(start, pageSize + 1) }
            if (request != generation || !windowManager.isAttached(this@BaseUnrolledCandidateWindow)) return@launch
            if (items.isEmpty()) {
                windowManager.attachWindow(KeyboardWindow)
                return@launch
            }
            page = index
            adapter.replacePage(items.take(pageSize), start, highlighted)
            candidateLayout.resetPosition()
            candidateLayout.pages.update(page + 1, page > 0, items.size > pageSize)
            if (navigated) ImeDiagnostics.candidatePage(page + 1)
        }
    }

    override fun onCandidateListUpdate(data: Candidates.Bulk) {
        stripOffset = -1
        generation++
        pageJob?.cancel()
        adapter.replacePage(emptyList())
        candidateLayout.pages.update(1, false, false)
    }'''),
        ('''        offsetJob =
            lifecycleCoroutineScope.launch {
                compactCandidate.unrolledCandidateOffset.collect {
                    if (it <= 0) {
                        windowManager.attachWindow(KeyboardWindow)
                    } else {
                        candidateLayout.resetPosition()
                        adapter.refreshWith(
                            offset = it,
                            highlightedIndex = compactCandidate.adapter.highlightedIdx,
                        )
                    }
                }
            }
        candidatesSubmitJob =
            lifecycleCoroutineScope.launch {
                candidatesPager.flow.collectLatest {
                    adapter.submitData(it)
                }
            }''', '''        candidateLayout.pages.previous.setOnClickListener { showPage(page - 1, navigated = true) }
        candidateLayout.pages.next.setOnClickListener { showPage(page + 1, navigated = true) }
        offsetJob = lifecycleCoroutineScope.launch {
            // The manager finishes attaching this window after onAttached returns.
            yield()
            compactCandidate.unrolledCandidateOffset.collect { reported ->
                if (!windowManager.isAttached(this@BaseUnrolledCandidateWindow)) return@collect
                val total = compactCandidate.adapter.total
                if (total == 0) {
                    windowManager.attachWindow(KeyboardWindow)
                    return@collect
                }
                // Rime returns -1 when it has more candidates but no exact count.
                val offset = if (total > 0 && reported >= total) 0 else reported
                if (stripOffset != offset) {
                    stripOffset = offset
                    showPage(0)
                }
            }
        }'''),
        ('''                val trace = ImeDiagnostics.action()
                rime.launchOnReady { it.selectCandidate(holder.idx, global = true, trace = trace) }''', '''                if (holder.bindingAdapterPosition == RecyclerView.NO_POSITION) return@setOnClickListener
                val trace = ImeDiagnostics.action()
                val index = holder.idx
                val displayed = generation
                lifecycleCoroutineScope.launch {
                    rime.runOnReady {
                        if (displayed == generation) selectCandidate(index, global = true, trace = trace)
                    }
                }'''),
        ('''                inputView.showCandidateActionMenu(holder.idx, holder.text, view, global = true)
                true''', '''                val available = holder.bindingAdapterPosition != RecyclerView.NO_POSITION
                if (available) inputView.showCandidateActionMenu(holder.idx, holder.text, view, global = true)
                available'''),
        ("import com.osfans.trime.daemon.launchOnReady\n", ""),
        ("(compactCandidate.adapter.total == adapter.offset)",
         "(compactCandidate.adapter.total in 0..compactCandidate.layoutManager.childCount)"),
        ("        candidatesSubmitJob?.cancel()", "        stripOffset = -1\n        generation++\n        pageJob?.cancel()"),
    ]))


def apply_floating_keyboard(source, output):
    patch(source, output, KOTLIN + "ime/core/TouchEventReceiverWindow.kt", [
        ("    private var isWindowShowing = false",
         '''    private var followContentBounds = false

    init {
        // Rime can replay a composition before the input view has a window.
        contentView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (followContentBounds) show()
        }
        contentView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                view.post { if (followContentBounds) show() }
            }

            override fun onViewDetachedFromWindow(view: View) = dismiss()
        })
    }'''),
        ("        isWindowShowing = true\n        if (window.isShowing) {",
         "        if (!contentView.isAttachedToWindow || contentView.windowToken == null) return\n"
         "        if (window.isShowing) {"),
        ("    fun show() {\n        val (x, y)",
         "    fun show() {\n        followContentBounds = true\n"
         "        if (contentView.width == 0 || contentView.height == 0) return\n"
         "        val (x, y)"),
        ('''        if (isWindowShowing) {
            isWindowShowing = false
            window.dismiss()
        }''',
         '''        followContentBounds = false
        if (window.isShowing) window.dismiss()'''),
    ])
    patch(source, output, KOTLIN + "ime/core/InputView.kt", [
        ("    val keyboardView: View", '''    fun setDictationActions(actions: View?) = inputBar.setDictationActions(actions)

    val keyboardView: View'''),
        ("    val keyboardView: View\n",
         '''    val keyboardView: View
    private lateinit var floatingKeyboard: com.osfans.trime.unified.FloatingKeyboard

    fun floatingTouches(): android.graphics.Region? =
        if (::floatingKeyboard.isInitialized) floatingKeyboard.touches() else null

    fun updateFloatingKeyboard() {
        if (::floatingKeyboard.isInitialized) floatingKeyboard.refresh()
    }
'''),
        ("        add(\n            popup.root,",
         '''        floatingKeyboard = com.osfans.trime.unified.FloatingKeyboard(this, preedit.ui.root)

        add(
            popup.root,'''),
        ("        updateEnterKeyLabel(info)\n        broadcaster.onStartInput(info)",
         "        updateEnterKeyLabel(info)\n        updateFloatingKeyboard()\n        broadcaster.onStartInput(info)"),
    ])
    relative = KOTLIN + "ime/core/TrimeInputMethodService.kt"
    save(output / relative, replace_pinned((output / relative).read_text(encoding="utf-8"), relative, [
        ("        if (inputDeviceManager.useVirtualKeyboard) {\n            inputView?.keyboardView?.getLocationInWindow",
         '''        if (inputDeviceManager.useVirtualKeyboard) {
            val floating = inputView?.floatingTouches()
            if (floating != null) {
                val navigation = decorView.findViewById<View>(android.R.id.navigationBarBackground)?.height ?: 0
                outInsets.contentTopInsets = decorView.height - navigation
                outInsets.visibleTopInsets = outInsets.contentTopInsets
                outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
                outInsets.touchableRegion.set(floating)
                return
            }
            inputView?.keyboardView?.getLocationInWindow'''),
    ]))


def apply_diagnostics(source, output):
    import_diagnostics = ("import kotlinx.coroutines.flow.SharedFlow\n",
                          "import com.osfans.trime.unified.ImeDiagnostics\nimport kotlinx.coroutines.flow.SharedFlow\n")
    patch(source, output, KOTLIN + "core/RimeApi.kt", [
        import_diagnostics,
        ("        modifiers: UInt = 0u,\n        isVirtual: Boolean = true,\n",
         "        modifiers: UInt = 0u,\n        isVirtual: Boolean = true,\n        trace: ImeDiagnostics.Action? = null,\n"),
        ("        modifiers: KeyModifiers,\n        isVirtual: Boolean = true,\n",
         "        modifiers: KeyModifiers,\n        isVirtual: Boolean = true,\n        trace: ImeDiagnostics.Action? = null,\n"),
        ("suspend fun selectCandidate(idx: Int, global: Boolean): Boolean",
         "suspend fun selectCandidate(idx: Int, global: Boolean, trace: ImeDiagnostics.Action? = null): Boolean"),
        ("suspend fun changeCandidatePage(backward: Boolean): Boolean",
         "suspend fun changeCandidatePage(backward: Boolean, trace: ImeDiagnostics.Action? = null): Boolean"),
        ("    suspend fun simulateKeySequence(",
         "    suspend fun appendMixedDigit(digit: Char): Boolean\n\n    suspend fun simulateKeySequence("),
        ("    suspend fun updateConfig()", "    suspend fun <T> withIdleUserDictionaries(block: () -> T): T\n\n    suspend fun updateConfig()"),
        ("    suspend fun selectedSchemaId(): String",
         "    suspend fun selectVerifiedSchema(schemaId: String): Boolean\n\n    suspend fun selectedSchemaId(): String"),
    ])
    patch(source, output, KOTLIN + "core/RimeMessage.kt", [
        ("package com.osfans.trime.core\n", "package com.osfans.trime.core\n\nimport com.osfans.trime.unified.ImeDiagnostics\n"),
        ("        override val data: CommitProto,\n",
         "        override val data: CommitProto,\n        val trace: ImeDiagnostics.Action? = null,\n"),
        ("CommitTextMessage(params[0] as CommitProto)",
         "CommitTextMessage(params[0] as CommitProto, params.getOrNull(1) as? ImeDiagnostics.Action)"),
    ])
    rime_path = KOTLIN + "core/Rime.kt"
    rime = source.read(TRIME_ROOT + rime_path).decode("utf-8").replace("\r\n", "\n")
    deploy_body = rime.split("    override suspend fun deploy() = lock.withLock {\n", 1)[1].split("\n    }\n", 1)[0]
    patch(source, output, rime_path, [
        ("package com.osfans.trime.core\n", "package com.osfans.trime.core\n\nimport com.osfans.trime.unified.ImeDiagnostics\n"),
        ("    override suspend fun selectedSchemaId()", '''    override suspend fun selectVerifiedSchema(schemaId: String): Boolean = lock.withLock {
        withRimeContext {
            if (getCurrentRimeSchema() != schemaId) selectRimeSchema(schemaId)
            getCurrentRimeSchema() == schemaId
        }
    }

    override suspend fun selectedSchemaId()'''),
        (deploy_body, '        val diagnostic = ImeDiagnostics.beginDeployment()\n'
         '        var success = false\n'
         '        try {\n'
         + "\n".join(f"    {line}" if line else "" for line in deploy_body.replace("startRime(true)", "startRime(true, diagnostic)").splitlines())
         + "\n            success = true\n        } finally {\n            ImeDiagnostics.endDeployment(diagnostic, success)\n        }"),
        ("    private fun startRime(fullCheck: Boolean) {\n        DataManager.sync()",
         "    private fun startRime(fullCheck: Boolean, diagnostic: ImeDiagnostics.Deployment? = null) {\n"
         "        asciiSwitchTipsJob?.cancel()\n        asciiSwitchTipsJob = null\n"
         "        diagnostic?.advance(ImeDiagnostics.DeployStage.CONFIG)\n        DataManager.sync()"),
        ("        startupRime(\n            sharedDataDir,",
         "        diagnostic?.advance(ImeDiagnostics.DeployStage.COMPILE)\n        startupRime(\n            sharedDataDir,"),
        ('''        modifiers: UInt,
        isVirtual: Boolean,
    ): Boolean = withRimeContext {
        processKeyInner(value, modifiers.toInt(), isVirtual)
''', '''        modifiers: UInt,
        isVirtual: Boolean,
        trace: ImeDiagnostics.Action?,
    ): Boolean = withRimeContext {
        processKeyInner(value, modifiers.toInt(), isVirtual, trace)
'''),
        ('''        modifiers: KeyModifiers,
        isVirtual: Boolean,
    ): Boolean = withRimeContext {
        processKeyInner(value.value, modifiers.toInt(), isVirtual)
''', '''        modifiers: KeyModifiers,
        isVirtual: Boolean,
        trace: ImeDiagnostics.Action?,
    ): Boolean = withRimeContext {
        processKeyInner(value.value, modifiers.toInt(), isVirtual, trace)
'''),
        ("    override suspend fun simulateKeySequence(", '''    override suspend fun appendMixedDigit(digit: Char): Boolean = withRimeContext {
        val status = getRimeStatus()
        if (digit !in '0'..'9' || !status.isComposing || status.isAsciiMode ||
            (status.schemaId != "rime_ice" && status.schemaId != "double_pinyin_flypy")
        ) return@withRimeContext false
        // This event is internal to the two Chinese schemas. A rejected digit is inserted by the panel.
        val modifiers = (KeyModifier.Control or KeyModifier.Mod3).toInt()
        processRimeKey(digit.code, modifiers).also { if (it) emitResponse() }
    }

    override suspend fun simulateKeySequence('''),
        ('        Timber.d("simulateKeySequence: $sequence")\n', ""),
        ("    override suspend fun updateConfig() = withRimeContext {",
         '''    override suspend fun <T> withIdleUserDictionaries(block: () -> T): T = lock.withLock {
        withRimeContext {
            check(!com.osfans.trime.unified.PrivacyControls.keyboardActive) { "请先收起键盘，再操作词频。" }
            // The native session holds LevelDB open after the window is hidden.
            // Rime creates its next session lazily, after the dictionary operation.
            exitRime()
            startRime(false)
            block()
        }
    }

    override suspend fun updateConfig() = withRimeContext {'''),
        ('''    override suspend fun selectCandidate(idx: Int, global: Boolean): Boolean = withRimeContext {
        selectRimeCandidate(idx, global).also { emitResponse() }
''', '''    override suspend fun selectCandidate(idx: Int, global: Boolean, trace: ImeDiagnostics.Action?): Boolean = withRimeContext {
        selectRimeCandidate(idx, global).also { selected ->
            if (selected && trace != null) {
                trace.via = "candidate"
                trace.index = idx.takeIf { global || trace.editor.page == 0 }
            }
            emitResponse(trace = trace)
        }
'''),
        ('''    override suspend fun changeCandidatePage(backward: Boolean): Boolean = withRimeContext {
        changeRimeCandidatePage(backward).also { emitResponse() }
''', '''    override suspend fun changeCandidatePage(backward: Boolean, trace: ImeDiagnostics.Action?): Boolean = withRimeContext {
        changeRimeCandidatePage(backward).also { changed ->
            val delta = if (!changed || trace == null) 0 else if (backward) -1 else 1
            emitResponse(trace = trace, pageDelta = delta)
        }
'''),
        ('''    private fun processKeyInner(value: Int, modifiers: Int, isVirtual: Boolean): Boolean {
        lastAsciiTipsText = asciiTipsText(getRimeStatus())
        val handled = processRimeKey(value, modifiers)
        emitResponse()
''', '''    private fun processKeyInner(value: Int, modifiers: Int, isVirtual: Boolean, trace: ImeDiagnostics.Action?): Boolean {
        lastAsciiTipsText = asciiTipsText(getRimeStatus())
        if (trace != null && value == 0x20) {
            trace.via = "space"
            trace.index = trace.editor.highlighted.takeIf { trace.editor.page == 0 }
        }
        val handled = processRimeKey(value, modifiers)
        if (trace != null) ImeDiagnostics.key(trace, value, modifiers)
        val pageDelta = if (trace == null || !handled) 0 else when (value) {
            0xff55 -> -1
            0xff56 -> 1
            else -> 0
        }
        emitResponse(trace = trace, pageDelta = pageDelta)
'''),
        ('''    private fun emitResponse(commit: CommitProto? = null) {
        val response = getRimeResponse(pagingMode)
        handleRimeMessage(4, arrayOf(commit ?: response.commit))
''', '''    private fun emitResponse(commit: CommitProto? = null, trace: ImeDiagnostics.Action? = null, pageDelta: Int = 0) {
        val response = getRimeResponse(pagingMode)
        if (trace != null) ImeDiagnostics.compose(trace, response, pageDelta)
        val result = commit ?: response.commit
        handleRimeMessage(4, if (trace == null || result.text.isNullOrEmpty()) arrayOf(result) else arrayOf(result, trace))
'''),
        ('            Timber.d("Handling $message")', '            Timber.d("Handling ${message.messageType}")'),
        ("private fun registerRimeMessageHandler(", "internal fun registerRimeMessageHandler("),
        ("private fun unregisterRimeMessageHandler(", "internal fun unregisterRimeMessageHandler("),
        ('''            delay(1000L)
            val ctx = getRimeContext()
            handleRimeMessage(6, arrayOf(ctx.composition))
''', '''            delay(1000L)
            val tipJob = coroutineContext[Job]
            // Even a read can create the native session. Keep it on rime-main.
            dispatcher.enqueueIfRunning {
                if (isReady && asciiSwitchTipsJob === tipJob && compositionCached === tips) {
                    val context = getRimeContext()
                    handleRimeMessage(6, arrayOf(context.composition))
                }
            }
'''),
    ])
    patch(source, output, KOTLIN + "core/RimeDispatcher.kt", [
        ("        return if (isRunning.compareAndSet(true, false)) {",
         "        return if (synchronized(queue) { isRunning.compareAndSet(true, false) }) {"),
        ('''        if (!isRunning.get()) {
            throw IllegalStateException("Dispatcher is not in running state!")
        }
        queue.offer(WrappedRunnable(block))
    }
''', '''        check(enqueueIfRunning(block)) { "Dispatcher is not in running state!" }
    }

    // Optional UI updates can be discarded once shutdown begins.
    fun enqueueIfRunning(block: Runnable): Boolean = synchronized(queue) {
        isRunning.get() && queue.offer(WrappedRunnable(block))
    }
'''),
    ])
    patch(source, output, KOTLIN + "daemon/RimeDaemon.kt", [
        ("    private val rimeImpl by lazy { object : RimeApi by realRime {} }",
         '''    private val rimeImpl by lazy {
        object : RimeApi by realRime {
            override suspend fun <T> withIdleUserDictionaries(block: () -> T): T =
                realRime.withIdleUserDictionaries(block)
        }
    }'''),
        ('                    withContext(Dispatchers.IO) { subprocess("logcat", "--clear") }\n', ""),
    ])
    for file, namespace, position in (
        ("candidates/compact/CompactCandidateDelegate.kt", "candidates.compact", "position"),
        ("candidates/unrolled/window/BaseUnrolledCandidateWindow.kt", "candidates.unrolled.window", "holder.idx"),
    ):
        statement = f"                rime.launchOnReady {{ it.selectCandidate({position}, global = true) }}"
        patch(source, output, KOTLIN + "ime/" + file, [
            (f"package com.osfans.trime.ime.{namespace}\n",
             f"package com.osfans.trime.ime.{namespace}\n\nimport com.osfans.trime.unified.ImeDiagnostics\n"),
            (statement, "                val trace = ImeDiagnostics.action()\n"
             + statement.replace("global = true", "global = true, trace = trace")),
        ])
    patch(source, output, KOTLIN + "ime/composition/CandidatesView.kt", [
        ("package com.osfans.trime.ime.composition\n",
         "package com.osfans.trime.ime.composition\n\nimport com.osfans.trime.unified.ImeDiagnostics\n"),
    ] + [
        (f"            {name} = {{ {parameter}rime.launchOnReady {{ it.{call}) }} }},",
         f"            {name} = {{ {parameter}\n"
         "                val trace = ImeDiagnostics.action()\n"
         f"                rime.launchOnReady {{ it.{call}, trace = trace) }}\n            }},")
        for name, parameter, call in (
            ("onCandidateClick", "index -> ", "selectCandidate(index, global = false"),
            ("onPrevPage", "", "changeCandidatePage(true"),
            ("onNextPage", "", "changeCandidatePage(false"),
        )
    ])


def write_keyboard_theme(assets):
    theme = BRIDGE / "android/assets/theme"
    main = (theme / "bridge.trime.yaml").read_text(encoding="utf-8")
    main = main.replace('config_version: "3.3"', 'config_version: "3.0"')
    main = main.replace("author: Rime Drive Bridge", "author: 随身输入")
    main = main.replace("    dark_scheme: dark\n", "    light_scheme: default\n    dark_scheme: dark\n")
    main = main.replace("    name: 深色\n", "    name: 深色\n    dark_scheme: dark\n")
    for color in ("0xe5ecf6", "0x111721"):
        main = main.replace(f"    root_background: {color}\n",
                            f"    root_background: {color}\n    keyboard_background: {color}\n")
    save(assets / "rime/bridge.trime.yaml", main)
    shutil.copy2(HERE / "keyboard/bridge.custom.yaml", assets / "rime/bridge.custom.yaml")
    base = assets / "shared/tongwenfeng.trime.yaml"
    text = base.read_text(encoding="utf-8")
    language_key = '{click: unified_language, width: 12.5, key_text_size: "16", key_back_color: bgn, key_text_color: tgn}'
    save(base, replace_pinned(text, base.name, [
        ('{click: Keyboard_bqrw, label_symbol: "简洁", long_click: "{hide_key_symbol}{hide_key_hint}", swipe_down: Color_switch, swipe_up: Color_switch, width: 12.5, key_text_size: "18", key_back_color: bgn, key_text_color: tgn}',
         language_key),
        ('{click: Keyboard_bqrw, long_click: Theme_settings, width: 12.5, key_text_size: "18", key_back_color: bgn, key_text_color: tgn}',
         language_key),
        ("{click: '/', long_click: liquid_keyboard_switch ,", "{click: '/', long_click: unified_symbols,"),
        ('{click: Return, label_symbol: "wiki", popup: ["TrimeWiki", "Settings"], composing: Return1,',
         '{click: Return, composing: Return1,'),
    ]))


def write_checksums(assets):
    checksums = {}
    profile_bytes = 0
    for name in ("shared", "rime"):
        for path in (assets / name).rglob("*"):
            if path.name.startswith("."):
                continue
            checksums[path.relative_to(assets).as_posix()] = digest(path) if path.is_file() else ""
            if path.is_file():
                profile_bytes += path.stat().st_size
        checksums[name] = ""
    summary = hashlib.sha256(json.dumps(checksums, sort_keys=True).encode()).hexdigest()
    save(assets / "checksums.json", json.dumps({"sha256": summary, "files": checksums}, sort_keys=True))
    save(assets / "ime-selftest-profile-size.txt", f"{profile_bytes}\n")


def install_english_exact_words(profile):
    dictionary = profile / "melt_eng.dict.yaml"
    table = "suishen_english_exact"
    anchor = "  - en_dicts/en_ext "
    # The first occurrence defines the weight of a word shared by tables.
    content = replace_pinned(dictionary.read_text(encoding="utf-8"), dictionary.name, [
        (anchor, f"  - en_dicts/{table}\n{anchor}"),
    ])
    save(dictionary, content)
    shutil.copyfile(HERE / f"keyboard/{table}.dict.yaml", profile / f"en_dicts/{table}.dict.yaml")


def install_upstream_ice(path, assets):
    profile = assets / "rime"
    license_dir = assets / "licenses/rime-ice"
    with ZipFile(path) as archive:
        for item in archive.infolist():
            name = item.filename
            if item.is_dir():
                continue
            if not name.startswith(ICE_ROOT):
                raise ValueError("Unexpected Rime Ice archive layout")
            relative = name.removeprefix(ICE_ROOT)
            if relative.startswith(("cn_dicts/", "en_dicts/", "lua/", "opencc/")) or (
                "/" not in relative and relative.endswith(".yaml") and relative not in {"weasel.yaml", "squirrel.yaml", "recipe.yaml"}
            ):
                extract(archive, name, profile / relative)
        extract(archive, ICE_ROOT + "LICENSE", license_dir / "LICENSE")
    extension = profile / ICE_EXT
    corrected = remove_incorrect_ice_readings(extension.read_text(encoding="utf-8"))
    # The reviewed readings table supplies ē qí suǒ hào.
    save(extension, replace_pinned(corrected, ICE_EXT, [("\n阿其所好\ta qi suo hao\t100\n", "\n")]))
    install_english_exact_words(profile)
    save(license_dir / "SOURCE.txt",
         f"Rime Ice, revision {ICE_REVISION}\nhttps://github.com/iDvel/rime-ice/tree/{ICE_REVISION}\n"
         "随身输入 selects the two default schemas and configures the English learning database.\n")
    save(profile / "melt_eng.custom.yaml",
         'patch:\n  "schema/name": "英文"\n  "translator/enable_completion": true\n'
         '  "translator/enable_user_dict": true\n  "translator/user_dict": personal_english\n')
    return "melt_eng"


def install_expanded_profile(path, profile):
    excluded = {GRAMMAR_NAME, "custom_phrase.txt", "dicts/personal_english_phrases.dict.yaml", "weasel.yaml", "weasel.custom.yaml"}
    with ZipFile(path) as archive:
        for name in archive.namelist():
            if name.startswith("profile/") and not name.endswith("/"):
                relative = name.removeprefix("profile/")
                if relative not in excluded:
                    extract(archive, name, profile / relative)
    english = profile / "predictive_english.dict.yaml"
    save(english, english.read_text(encoding="utf-8").replace("  - dicts/personal_english_phrases\n", ""))
    return "wanxiang_english"


def install_public_dictionary(assets):
    source = HERE / "dictionaries"
    manifest = json.loads((source / "index.json").read_text(encoding="utf-8"))
    expansion = json.loads((source / "expansion.json").read_text(encoding="utf-8"))
    topics = json.loads((source / "topics.json").read_text(encoding="utf-8"))
    wanxiang = json.loads((source / "wanxiang-reviewed.json").read_text(encoding="utf-8"))
    science = json.loads((source / "science.json").read_text(encoding="utf-8"))
    supplement = json.loads((source / "science-supplement.json").read_text(encoding="utf-8"))
    engineering = json.loads((source / "engineering.json").read_text(encoding="utf-8"))
    reference = json.loads((source / "reference-terms.json").read_text(encoding="utf-8"))
    mechanics = json.loads((source / "mechanics-terms.json").read_text(encoding="utf-8"))
    statistics_media_places = json.loads((source / "statistics-media-places.json").read_text(encoding="utf-8"))
    humanities = json.loads((source / "names-and-humanities.json").read_text(encoding="utf-8"))
    economics_electrical = json.loads((source / "economics-electrical.json").read_text(encoding="utf-8"))
    profile = assets / "rime"
    imports = []
    civil_social = json.loads((source / "civil-social.json").read_text(encoding="utf-8"))
    tables = (civil_social["tables"] + economics_electrical["tables"] + statistics_media_places["tables"]
              + humanities["tables"] + mechanics["tables"]
              + reference["tables"] + engineering["tables"] + supplement["tables"]
              + science["tables"] + manifest["tables"] + expansion["tables"] + topics["tables"] + wanxiang["tables"])
    for table in tables:
        name = table["name"]
        if not re.fullmatch(r"suishen_(?:public_[a-z]+|expansion_[a-z]+_[a-z]+)", name):
            raise ValueError(f"Invalid bundled dictionary name: {name}")
        filename = f"{name}.dict.yaml"
        destination = profile / "cn_dicts" / filename
        if not table.get("enabled", True):
            destination.unlink(missing_ok=True)
            continue
        verify(source / filename, table["sha256"])
        shutil.copyfile(source / filename, destination)
        imports.append(f"  - cn_dicts/{name}\n")
    for reviewed in ("suishen_reviewed_homophones", "suishen_sentence_fragments", "suishen_reviewed_readings"):
        filename = f"{reviewed}.dict.yaml"
        shutil.copyfile(HERE / "keyboard" / filename, profile / "cn_dicts" / filename)
        imports.append(f"  - cn_dicts/{reviewed}\n")
    dictionary = profile / "rime_ice.dict.yaml"
    anchor = "  - cn_dicts/others   # 一些杂项\n"
    save(dictionary, replace_pinned(dictionary.read_text(encoding="utf-8"), dictionary.name,
                                    [(anchor, anchor + "".join(imports))]))
    notices = assets / "licenses/suishen-dictionary"
    notices.mkdir(parents=True, exist_ok=True)
    for name in ("SOURCES.md", "index.json", "expansion.json", "topics.json", "wanxiang-reviewed.json",
                 "science.json", "science-supplement.json", "engineering.json", "reference-terms.json",
                 "mechanics-terms.json", "names-and-humanities.json", "statistics-media-places.json",
                 "economics-electrical.json", "civil-social.json",
                 "THUOCL-MIT.txt", "Wanxiang-CC-BY-4.0.txt", "Cassotis-CC-BY-SA-4.0.txt"):
        shutil.copyfile(source / name, notices / name)
    mixed = expansion.get("include_mixed", True)
    for scheme in ("full", "flypy"):
        filename = f"suishen_expansion_mixed_{scheme}.txt"
        spec = expansion["mixed"][scheme]
        if spec["file"] != filename:
            raise ValueError(f"Invalid mixed dictionary: {spec['file']}")
        destination = profile / filename
        if mixed:
            verify(source / filename, spec["sha256"])
            shutil.copyfile(source / filename, destination)
        else:
            destination.unlink(missing_ok=True)
    return mixed


def expansion_mixed_patch(scheme):
    return f'''  "engine/translators/@after last": table_translator@suishen_expansion_mixed
  suishen_expansion_mixed:
    dictionary: ""
    user_dict: suishen_expansion_mixed_{scheme}
    db_class: stabledb
    enable_completion: false
    enable_sentence: false
    initial_quality: 0.5
'''


def exact_prefix_completions(words):
    """Find one-key completions with a single matching complete code in the catalog."""
    entries = sorted((code, word) for word, code in words.items())
    aliases = {}
    for index, (code, word) in enumerate(entries):
        prefix = code[:-1]
        if len(word) < 3 or len(prefix) < 6:
            continue
        if index and entries[index - 1][0].startswith(prefix):
            continue
        if index + 1 < len(entries) and entries[index + 1][0].startswith(prefix):
            continue
        aliases[prefix] = word
    return aliases


def dictionary_pinyin_codes(source):
    """Yield explicitly spelled dictionary rows without YAML metadata."""
    with source.open(encoding="utf-8-sig") as stream:
        for line in stream:
            if line.strip() == "...":
                break
        else:
            raise ValueError(f"Missing dictionary header terminator: {source.name}")
        for line in stream:
            if line.startswith("#"):
                continue
            fields = line.rstrip("\r\n").split("\t")
            if len(fields) >= 2 and fields[0] and re.fullmatch(r"[a-z]+(?: [a-z]+)*", fields[1]):
                yield fields[0], fields[1].replace(" ", "")


def glossary_prefix_completions(profile, tables, occupied, catalog, preserved):
    words = dict(chain.from_iterable(dictionary_pinyin_codes(table) for table in tables))
    extra = {prefix: word for prefix, word in exact_prefix_completions(words).items()
             if prefix not in occupied and len(prefix) <= 48}
    for prefix, word in preserved.items():
        if extra.get(prefix) != word:
            raise ValueError(f"Invalid preserved glossary prefix: {prefix} {word}")
    lengths = sorted({len(prefix) for prefix in extra})
    stock = [profile / "rime_ice.dict.yaml", profile / "suishen_collocations.dict.yaml",
             *sorted((profile / "cn_dicts").glob("*.dict.yaml"))]
    readings = chain(catalog.items(), chain.from_iterable(dictionary_pinyin_codes(table) for table in stock))
    for word, code in readings:
        for length in lengths:
            if length > len(code):
                break
            prefix = code[:length]
            target = extra.get(prefix)
            # Previously shipped prefixes may share a longer reading, but never a complete code.
            if (target is not None and (target != word or words[target] != code)
                    and (prefix not in preserved or len(code) == length)):
                del extra[prefix]
    return extra


def write_exact_prefix_table(source, output, preserved=None, glossary_tables=(), preserved_glossary=None):
    headers = []
    words = {}
    for line in source.read_text(encoding="utf-8").splitlines():
        if line.startswith("#"):
            headers.append(line)
        elif line:
            word, code, _ = line.split("\t")
            words[word] = code
    aliases = exact_prefix_completions(words)
    headers.append("# Unique one-key completions.")
    if preserved:
        headers.append("# Previously available completions are retained.")
        complete_codes = set(words.values())
        for prefix, word in preserved.items():
            if (len(prefix) < 6 or words.get(word, "")[:-1] != prefix or prefix in complete_codes
                    or (prefix in aliases and aliases[prefix] != word)):
                raise ValueError(f"Invalid preserved exact prefix: {prefix} {word}")
        aliases.update(preserved)
    rows = [f"{word}\t{prefix}\t1" for prefix, word in sorted(aliases.items())]
    if glossary_tables:
        extra = glossary_prefix_completions(output.parent, glossary_tables, aliases, words, preserved_glossary or {})
        headers.append("# Additional completions from the bundled statistics, media and place-name glossaries.")
        rows.extend(f"{word}\t{prefix}\t1" for prefix, word in sorted(extra.items()))
    save(output, "\n".join(headers + rows) + "\n")


def install_exact_dictionary(assets):
    source = HERE / "dictionaries"
    profile = assets / "rime"
    manifest = json.loads((source / "exact-words.json").read_text(encoding="utf-8"))
    glossary = json.loads((source / "statistics-media-places.json").read_text(encoding="utf-8"))
    previous_prefixes = json.loads((source / "preserved-glossary-prefixes.json").read_text(encoding="utf-8"))["tables"]
    enabled_glossaries = [table["name"] for table in glossary["tables"] if table.get("enabled", True)]
    glossary_tables = [profile / "cn_dicts" / f"{name}.dict.yaml" for name in enabled_glossaries]
    preserved_glossary = {prefix: word for name in enabled_glossaries
                          for prefix, word in previous_prefixes.get(name, {}).items()}
    for scheme in ("full", "flypy"):
        filename = f"suishen_exact_words_{scheme}.txt"
        spec = manifest["tables"][scheme]
        if spec["file"] != filename:
            raise ValueError(f"Invalid exact lookup dictionary: {spec['file']}")
        verify(source / filename, spec["sha256"])
        shutil.copyfile(source / filename, profile / filename)
        preserved = manifest.get("preserved_prefixes", {}).get(scheme)
        write_exact_prefix_table(source / filename, profile / f"suishen_exact_prefix_{scheme}.txt", preserved,
                                 glossary_tables if scheme == "full" else (),
                                 preserved_glossary if scheme == "full" else None)
    shutil.copyfile(source / "exact-words.json", assets / "licenses/suishen-dictionary/exact-words.json")
    initials = source / "township-initials.json"
    spec = json.loads(initials.read_text(encoding="utf-8"))
    filename = "suishen_township_initials.txt"
    if spec["file"] != filename:
        raise ValueError(f"Invalid township lookup dictionary: {spec['file']}")
    verify(source / filename, spec["sha256"])
    shutil.copyfile(source / filename, assets / "rime" / filename)
    shutil.copyfile(initials, assets / "licenses/suishen-dictionary" / initials.name)
    shutil.copyfile(HERE / "keyboard/suishen_exact_words.lua", assets / "rime/lua/suishen_exact_words.lua")


TOWNSHIP_INITIALS_SETTINGS = '''  suishen_township_initials:
    dictionary: ""
    user_dict: suishen_township_initials
    db_class: stabledb
    enable_completion: false
    enable_sentence: false
    enable_encoder: false
'''


def add_exact_words(profile, scheme):
    schema = {"full": "rime_ice", "flypy": "double_pinyin_flypy"}[scheme]
    patch = profile / f"{schema}.custom.yaml"
    existing = patch.read_text(encoding="utf-8")
    anchor = "    - lua_filter@*suishen_candidate_origin\n"
    settings = f'''  suishen_exact_catalog:
    dictionary: ""
    user_dict: suishen_exact_words_{scheme}
    db_class: stabledb
    enable_completion: false
    enable_sentence: false
    enable_encoder: false
  suishen_exact_prefix:
    dictionary: ""
    user_dict: suishen_exact_prefix_{scheme}
    db_class: stabledb
    enable_completion: false
    enable_sentence: false
    enable_encoder: false
'''
    if scheme == "full":
        settings += TOWNSHIP_INITIALS_SETTINGS
    save(patch, replace_pinned(existing, patch.name, [
        (anchor, "    - lua_filter@*suishen_exact_words\n" + anchor),
    ]) + settings)


def install_flypy(ice, profile):
    with ZipFile(ice) as archive:
        for name in ("double_pinyin_flypy.schema.yaml", "en_dicts/cn_en_flypy.txt"):
            extract(archive, ICE_ROOT + name, profile / name)
    # Collapse duplicate display text after all candidate transformations, as in full Pinyin.
    save(profile / "double_pinyin_flypy.custom.yaml", '''patch:
  "engine/filters/+":
    - lua_filter@*suishen_sentence_alternatives
    - lua_filter@*suishen_inline_mixed
    - lua_filter@*suishen_candidate_origin
    - lua_filter@*suishen_math_symbols
    - lua_filter@*suishen_privacy
    - uniquifier
  grammar:
    language:
      __include: suishen_grammar.custom:/language
    collocation_max_length: 7
    collocation_min_length: 3
''' + sentence_variants_patch("flypy"))


def sentence_variants_patch(scheme):
    dictionary = ("    packs:\n      - suishen_collocations\n" if scheme == "full" else
                  "    prism: double_pinyin_flypy\n")
    full_pinyin = '''  suishen_exact_pinyin_sentence:
    dictionary: rime_ice
    prism: suishen_pinyin_exact
    packs:
      - suishen_collocations
    enable_user_dict: false
    enable_word_completion: true
    spelling_hints: 64
    always_show_comments: true
    max_sentences: 12
    max_homophones: 20
    sentence_cutoff_threshold: 1.0
''' if scheme == "full" else ""
    return '''  suishen_sentence_variants:
    dictionary: rime_ice
    enable_user_dict: false
    enable_word_completion: true
    max_sentences: 3
    max_homophones: 4
''' + dictionary + '''  suishen_homophone_variants:
    dictionary: rime_ice
    enable_user_dict: false
    enable_word_completion: true
    max_sentences: 12
    max_homophones: 20
    sentence_cutoff_threshold: 1.0
''' + dictionary + full_pinyin


def install_translation(cache, assets, libs):
    aar = cache / "foxlet-v0.5.0.aar"
    verify(aar, UPSTREAM["foxlet"])
    shutil.copy2(aar, libs / "foxlet.aar")
    with ZipFile(aar) as archive:
        with ZipFile(archive.open("classes.jar")) as jar:
            prefix = "io/github/yinvoker/foxlet/licenses/"
            for entry in jar.namelist():
                if entry.startswith(prefix) and not entry.endswith("/"):
                    extract(jar, entry, assets / "licenses/foxlet" / entry.removeprefix(prefix))
    for filename, key, destination in (
        ("LICENSE", "foxlet-license", "foxlet/LICENSE-MIT.txt"),
        ("MPL-2.0.txt", "mozilla-license", "mozilla-translations/MPL-2.0.txt"),
    ):
        verify(cache / filename, UPSTREAM[key])
        target = assets / "licenses" / destination
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(cache / filename, target)
    shutil.copy2(HERE / "translation-models.json", assets / "licenses/mozilla-translations/models.json")
    sources = {}
    for pair in TRANSLATION_MODELS:
        name = f"{pair['from']}-{pair['to']}"
        directory = assets / "translate" / name
        directory.mkdir(parents=True, exist_ok=True)
        for model in pair["files"]:
            source = cache / name / model["name"]
            verify(source, model["sha256"])
            sources[f"{name}/{source.name}"] = source
            # An older generated project may still have the formerly bundled model.
            (directory / source.name).unlink(missing_ok=True)
        save(directory / "index.json", json.dumps(pair["files"], ensure_ascii=True))
    return sources


def install_mixed_table(source, destination):
    header = []
    rows = {}
    for line in source.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            if rows:
                raise ValueError("Put mixed-table comments before the entries")
            header.append(line)
            continue
        text, code, weight = line.split("\t")
        if not text or not re.fullmatch(r"[a-z]+", code) or not re.fullmatch(r"[1-9][0-9]*", weight):
            raise ValueError(f"Invalid mixed-table entry: {line}")
        aliases = {code}
        prefix = re.match(r"[A-Za-z]+(?:[- ][A-Za-z]+)*", text)
        suffix = re.search(r"[A-Za-z]+$", text)
        if prefix:
            letters = re.sub(r"[- ]", "", prefix[0])
            if code.startswith(letters.lower()):
                aliases.update(form + code[len(letters):] for form in (letters, letters.upper()))
        elif suffix and code.endswith(suffix[0].lower()):
            aliases.add(code[:-len(suffix[0])] + suffix[0].upper())
        for alias in sorted(aliases):
            if alias in rows:
                raise ValueError(f"Duplicate mixed-table code: {alias}")
            rows[alias] = f"{text}\t{alias}\t{weight}"
    save(destination, "\n".join([*header, *rows.values()]) + "\n")


def install_reviewed_initials(source, profile):
    entries = {}
    for line in source.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        code, phrase, word = line.split("\t")
        han = rf"[\u4e00-\u9fff]{{{len(code)}}}"
        if (not re.fullmatch(r"[bcdfghjklmnpqrstvwxyz]{5,8}", code) or code in entries
                or phrase == word or not all(re.fullmatch(han, value) for value in (phrase, word))):
            raise ValueError(f"Invalid reviewed initials entry: {line}")
        entries[code] = phrase, word
    if not entries:
        raise ValueError("The reviewed initials table is empty")
    table = ["# Rime table", "# coding: utf-8"]
    module = ["-- Generated from suishen_reviewed_initials.tsv.", "return {"]
    for code, (phrase, word) in sorted(entries.items()):
        table.append(f"{phrase}\t{code}\t1")
        module.append(f'    {code} = {{ phrase = "{phrase}", word = "{word}" }},')
    save(profile / "suishen_reviewed_initials.txt", "\n".join(table) + "\n")
    save(profile / "lua/suishen_reviewed_initials.lua", "\n".join([*module, "}"]) + "\n")


def numeric_mixed_patch(scheme):
    return f'''  "engine/processors/@before 4": lua_processor@*suishen_numeric_mixed*processor
  "engine/segmentors/@before 2": lua_segmentor@*suishen_numeric_mixed*segmentor
  "engine/translators/@before 2": lua_translator@*suishen_numeric_mixed*translator
  suishen_mixed_span:
    dictionary: rime_ice
    prism: {scheme}
    packs:
      - suishen_collocations
    enable_user_dict: false
    enable_completion: false
    enable_word_completion: false
    strict_spelling: true
    contextual_suggestions: false
    spelling_hints: 64
    always_show_comments: true
'''


def write_input_overlays(profile, english, expanded_profile, bundled_mixed):
    keyboard = HERE / "keyboard"
    for filename in ("suishen_collocations.dict.yaml", "suishen_input.custom.yaml",
                     "suishen_pinyin_exact.schema.yaml"):
        shutil.copy2(keyboard / filename, profile / filename)
    install_mixed_table(keyboard / "suishen_mixed.txt", profile / "suishen_mixed.txt")
    install_reviewed_initials(keyboard / "suishen_reviewed_initials.tsv", profile)
    for filename in ("suishen_privacy.lua", "suishen_candidate_origin.lua", "suishen_math_symbols.lua",
                     "suishen_inline_mixed.lua", "suishen_numeric_mixed.lua",
                     "suishen_sentence_alternatives.lua", "suishen_exact_pinyin_sentence.lua",
                     "suishen_complete_sentence_alternatives.lua", "suishen_complete_pinyin_words.lua",
                     "suishen_mixed_pinyin_words.lua",
                     "suishen_initials_sentences.lua",
                     "suishen_english_spelling.lua", "english_spelling.tsv",
                     "english_prefix.tsv"):
        shutil.copy2(keyboard / filename, profile / "lua" / filename)

    chinese_patch = profile / "rime_ice.custom.yaml"
    existing = chinese_patch.read_text(encoding="utf-8") if chinese_patch.is_file() else "patch:\n"
    if expanded_profile:
        existing = replace_pinned(existing, chinese_patch.name, [
            ("    language: wanxiang-lts-zh-hans\n", "    language:\n      __include: suishen_grammar.custom:/language\n"),
        ])
    else:
        existing += '''  grammar:
    language:
      __include: suishen_grammar.custom:/language
    collocation_max_length: 6
    collocation_min_length: 3
    collocation_penalty: -14
    non_collocation_penalty: -6
    weak_collocation_penalty: -100
    rear_penalty: -20
'''
    save(profile / "suishen_grammar.custom.yaml", 'language: ""\n')
    save(chinese_patch, replace_pinned(existing, chinese_patch.name, [
        ("patch:\n", 'patch:\n  __include: suishen_input.custom:/patch\n'
                     '  "schema/dependencies/@after last": suishen_pinyin_exact\n'),
    ]) + '''  "translator/packs":
    - suishen_collocations
  "engine/translators/@before 0": table_translator@suishen_mixed
  "engine/translators/@next": table_translator@suishen_phrases
  "engine/filters/+":
    - lua_filter@*suishen_inline_mixed
    - lua_filter@*suishen_sentence_alternatives
    - lua_filter@*suishen_initials_sentences
    - lua_filter@*suishen_candidate_origin
    - lua_filter@*suishen_math_symbols
    - lua_filter@*suishen_privacy
    - uniquifier
    - lua_filter@*suishen_exact_pinyin_sentence
    - lua_filter@*suishen_complete_sentence_alternatives
    - lua_filter@*suishen_complete_pinyin_words
    - lua_filter@*suishen_mixed_pinyin_words
  suishen_mixed:
    dictionary: ""
    user_dict: suishen_mixed
    db_class: stabledb
    enable_completion: false
    enable_sentence: false
    initial_quality: 5
  suishen_phrases:
    dictionary: ""
    user_dict: suishen_phrases
    db_class: stabledb
    enable_completion: false
    enable_sentence: false
    initial_quality: 100
  suishen_initials_sentences:
    dictionary: rime_ice
    packs:
      - suishen_collocations
    enable_user_dict: false
    enable_completion: false
    enable_word_completion: false
    max_sentences: 8
    max_homophones: 24
    sentence_cutoff_threshold: 0.3
  suishen_initials_recovery:
    dictionary: ""
    user_dict: suishen_reviewed_initials
    db_class: stabledb
    enable_completion: false
    enable_sentence: false
''' + numeric_mixed_patch("rime_ice") + sentence_variants_patch("full") + (expansion_mixed_patch("full") if bundled_mixed else ""))
    install_initials(profile)
    double_patch = profile / "double_pinyin_flypy.custom.yaml"
    save(double_patch, double_patch.read_text(encoding="utf-8") + numeric_mixed_patch("double_pinyin_flypy")
         + (expansion_mixed_patch("flypy") if bundled_mixed else ""))
    english_patch = profile / f"{english}.custom.yaml"
    existing = english_patch.read_text(encoding="utf-8") if english_patch.is_file() else "patch:\n"
    if english == "melt_eng":
        existing = existing.rstrip() + '\n  "engine/translators/@before 0": lua_translator@*suishen_english_spelling*contractions\n'
    english_filter = '    - lua_filter@*suishen_english_spelling\n' if english == "melt_eng" else ""
    save(english_patch, existing.rstrip() + '\n  "engine/filters/+":\n' + english_filter +
         '    - lua_filter@*suishen_candidate_origin\n    - lua_filter@*suishen_privacy\n')


def package_enhancements(args, assets, translation):
    speech = {name: args.model_dir / name for name in ("model.int8.onnx", "tokens.txt")}
    packs = {"speech": speech, "translate": translation}
    with TemporaryDirectory(dir=assets.parent) as scratch:
        if args.profile:
            grammar = Path(scratch) / GRAMMAR_NAME
            with ZipFile(args.profile) as archive:
                extract(archive, f"profile/{GRAMMAR_NAME}", grammar)
            packs["grammar"] = {GRAMMAR_NAME: grammar}
        elif args.grammar_model:
            packs["grammar"] = {GRAMMAR_NAME: args.grammar_model}
        manifest = {
            kind: {name: {"size": path.stat().st_size, "sha256": digest(path)} for name, path in files.items()}
            for kind, files in packs.items()
        }
        optional_models = {
            "english-next": (args.english_model_dir, ENGLISH_MODEL_FILES),
            "mixed-speech": (args.mixed_model_dir, MIXED_SPEECH_FILES),
            "precision-english": (args.precision_english_dir, PRECISION_ENGLISH_FILES),
            "number-review": (args.number_review_model_dir, NUMBER_REVIEW_FILES),
        }
        manifest.update({kind: entries for kind, (_, entries) in optional_models.items()})
        manifest.setdefault("grammar", {GRAMMAR_NAME: GRAMMAR_MODEL})
        save(assets / "enhancements-v1.json", json.dumps(manifest, sort_keys=True))
        if not args.enhancement_dir:
            return
        for kind, (directory, entries) in optional_models.items():
            if directory:
                packs[kind] = {name: directory / name for name in entries}
        args.enhancement_dir.mkdir(parents=True, exist_ok=True)
        notices = {
            "speech": [assets / "SPEECH-NOTICE.md", assets / "licenses/speech/FunASR-Model.txt"],
            "translate": [assets / "licenses/mozilla-translations/MPL-2.0.txt", assets / "licenses/mozilla-translations/models.json"],
            "grammar": [HERE / "ENHANCEMENT-NOTICE.md"],
            "mixed-speech": [HERE / "MIXED-SPEECH-NOTICE.md", BRIDGE / "voice/licenses/Apache-2.0.txt"],
            "precision-english": [HERE / "PRECISION-ENGLISH-NOTICE.md"],
            "number-review": [HERE / "NUMBER-REVIEW-NOTICE.md", BRIDGE / "voice/licenses/Apache-2.0.txt"],
            "english-next": [HERE / "ENGLISH-NEXT-NOTICE.md", BRIDGE / "voice/licenses/Apache-2.0.txt"],
        }
        for kind, files in packs.items():
            write_enhancement_pack(args.enhancement_dir, kind, files, notices[kind])


def write_enhancement_pack(directory, kind, files, notices):
    target = directory / f"suishen-{kind}-v1.zip"
    staged = target.with_suffix(".zip.tmp")
    with ZipFile(staged, "w", compression=ZIP_DEFLATED, compresslevel=5) as archive:
        for name, path in files.items():
            archive.write(path, f"{kind}/{name}")
        for path in notices:
            archive.write(path, f"notices/{path.name}")
    staged.replace(target)


def package_assets(args, output):
    assets = output / "app/src/main/assets"
    native = output / "app/prebuilt"
    with ZipFile(args.trime_apk) as archive:
        for name in archive.namelist():
            if name.startswith("assets/shared/") and not name.endswith("/"):
                extract(archive, name, assets / name.removeprefix("assets/"))
            if name.startswith("lib/arm64-v8a/") and name.endswith(".so"):
                extract(archive, name, native / name.removeprefix("lib/"))
    profile = assets / "rime"
    english = install_expanded_profile(args.profile, profile) if args.profile else install_upstream_ice(args.rime_ice, assets)
    bundled_mixed = False
    if not args.profile:
        # Reset our generated overlay before assembling a subsequent build in this directory.
        save(profile / "rime_ice.custom.yaml", "patch:\n")
        bundled_mixed = install_public_dictionary(assets)
    (profile / GRAMMAR_NAME).unlink(missing_ok=True)
    install_flypy(args.rime_ice, profile)
    write_input_overlays(profile, english, bool(args.profile), bundled_mixed)
    if not args.profile:
        install_exact_dictionary(assets)
        glossary_tables = []
        for manifest in ("civil-social.json", "economics-electrical.json"):
            glossary = json.loads((HERE / "dictionaries" / manifest).read_text(encoding="utf-8"))
            glossary_tables.extend(profile / "cn_dicts" / f"{table['name']}.dict.yaml"
                                   for table in glossary["tables"] if table.get("enabled", True))
        install_glossary_initials(profile, glossary_tables)
        for scheme in ("full", "flypy"):
            add_exact_words(profile, scheme)
    save(profile / "default.custom.yaml", f"patch:\n  __include: suishen_menu.custom:/patch\n  schema_list:\n    - schema: rime_ice\n    - schema: {english}\n")
    save(profile / "suishen_menu.custom.yaml", "patch:\n  menu/page_size: 7\n")
    save(profile / "suishen_phrases.txt", "# Rime table\n# coding: utf-8\n#@/db_name\tsuishen_phrases.txt\n#@/db_type\ttabledb\n")
    save(profile / "custom_phrase.txt", "# Rime table\n# coding: utf-8\n#@/db_name\tcustom_phrase.txt\n#@/db_type\ttabledb\n")
    write_keyboard_theme(assets)
    write_checksums(assets)

    libs = output / "app/libs"
    libs.mkdir(exist_ok=True)
    shutil.copy2(args.voice_aar, libs / "sherpa-onnx.aar")
    copy_arm64_english_runtime(args.english_runtime, libs / "onnxruntime-android.aar")
    shutil.copy2(HERE / "ENGLISH-NEXT-NOTICE.md", assets / "ENGLISH-NEXT-NOTICE.md")
    for name in ("ONNXRUNTIME-LICENSE.txt", "ONNXRUNTIME-THIRD-PARTY.txt"):
        shutil.copy2(HERE / name, assets / "licenses" / name)
    translation = install_translation(args.foxlet_dir, assets, libs)
    speech = assets / "speech"
    for name in ("model.int8.onnx", "tokens.txt", "engine.txt"):
        (speech / name).unlink(missing_ok=True)
    speech.mkdir(exist_ok=True)
    shutil.copy2(args.vad_model, speech / "silero_vad.onnx")
    shutil.copy2(BRIDGE / "voice/NOTICE.md", assets / "SPEECH-NOTICE.md")
    shutil.copytree(BRIDGE / "voice/licenses", assets / "licenses/speech", dirs_exist_ok=True)
    shutil.copy2(output / "LICENSE", assets / "licenses/Trime-GPL-3.0.txt")
    bridge_license = BRIDGE / "LICENSE.MIT"
    if not bridge_license.is_file():
        bridge_license = BRIDGE / "LICENSE"
    shutil.copy2(bridge_license, assets / "licenses/Rime-Drive-Bridge-MIT.txt")
    package_enhancements(args, assets, translation)


def copy_arm64_english_runtime(source, destination):
    # The standalone build uses ARM64. On other ABIs Sherpa ships its own runtime.
    with ZipFile(source) as original, ZipFile(destination, "w") as selected:
        for member in original.infolist():
            if not member.filename.startswith("jni/") or member.filename.startswith("jni/arm64-v8a/"):
                selected.writestr(member, original.read(member))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("trime-source", "trime-apk", "voice-aar", "model-dir", "foxlet-dir", "build-dir", "english-runtime"):
        parser.add_argument(f"--{name}", required=True, type=Path)
    parser.add_argument("--vad-model", required=True, type=Path, help="pinned Silero speech detector model")
    parser.add_argument("--rime-ice", required=True, type=Path, help="pinned upstream Rime Ice archive")
    parser.add_argument("--profile", type=Path, help="pinned expanded profile archive")
    parser.add_argument("--enhancement-dir", type=Path, help="also write the optional offline enhancement ZIPs")
    parser.add_argument("--mixed-model-dir", type=Path, help="include verified X-ASR weights in the optional dictation ZIP")
    parser.add_argument("--precision-english-dir", type=Path, help="include verified Parakeet v2 INT8 weights")
    parser.add_argument("--number-review-model-dir", type=Path, help="include verified Zipformer CTC weights in the optional number review ZIP")
    parser.add_argument("--english-model-dir", type=Path, help="include the verified English context model and index")
    parser.add_argument("--grammar-model", type=Path, help="verified Wanxiang .gram file to package with a public profile build")
    args = parser.parse_args()
    optional_models = (
        (args.mixed_model_dir, MIXED_SPEECH_FILES),
        (args.precision_english_dir, PRECISION_ENGLISH_FILES),
        (args.number_review_model_dir, NUMBER_REVIEW_FILES),
        (args.english_model_dir, ENGLISH_MODEL_FILES),
    )
    if any(directory for directory, _ in optional_models) and not args.enhancement_dir:
        parser.error("Optional model directories require --enhancement-dir")
    if args.grammar_model:
        if not args.enhancement_dir or args.profile:
            parser.error("--grammar-model requires --enhancement-dir and the public profile")
        if args.grammar_model.stat().st_size != GRAMMAR_MODEL["size"]:
            parser.error(f"Size mismatch: {args.grammar_model}")
        verify(args.grammar_model, GRAMMAR_MODEL["sha256"])
    inputs = {
        "source": args.trime_source,
        "apk": args.trime_apk,
        "aar": args.voice_aar,
        "english-runtime": args.english_runtime,
        "rime-ice": args.rime_ice,
        "silero_vad.onnx": args.vad_model,
    }
    profile_name = "profile" if args.profile else "rime-ice"
    if args.profile:
        inputs[profile_name] = args.profile
    for key, path in inputs.items():
        verify(path, UPSTREAM[key])
    for name in ("model.int8.onnx", "tokens.txt"):
        verify(args.model_dir / name, UPSTREAM[name])
    for directory, entries in optional_models:
        if not directory:
            continue
        for name, entry in entries.items():
            path = directory / name
            if path.stat().st_size != entry["size"]:
                raise ValueError(f"Size mismatch: {name}")
            verify(path, entry["sha256"])

    args.build_dir.mkdir(parents=True, exist_ok=True)
    output = args.build_dir / "trime-3.3.13"
    marker = output / ".unified-build"
    build_inputs = UPSTREAM["source"] + "\n" + UPSTREAM[profile_name] + "\n"
    if output.exists():
        prior = marker.read_text(encoding="utf-8") if marker.is_file() else ""
        compatible = prior == build_inputs or (args.profile and prior == UPSTREAM["source"] + "\n")
        if not compatible:
            parser.error("Use a new build directory for these inputs")
    with ZipFile(args.trime_source) as source:
        if not marker.is_file():
            seed_source(source, output)
        apply_overlay(source, output)
    package_assets(args, output)
    save(marker, build_inputs)
    print(output.resolve())


if __name__ == "__main__":
    main()
