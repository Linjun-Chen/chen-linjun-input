param(
    [Parameter(Mandatory)]
    [string]$Apk
)

$ErrorActionPreference = 'Stop'
$sdk = $env:ANDROID_HOME
if (!$sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (!$sdk) { throw 'Set ANDROID_HOME to the Android SDK.' }
$toolName = if ([IO.Path]::DirectorySeparatorChar -eq '\') { 'apkanalyzer.bat' } else { 'apkanalyzer' }
$tool = Join-Path $sdk "cmdline-tools/latest/bin/$toolName"
$apkPath = (Resolve-Path -LiteralPath $Apk).Path

# These private fields are read by name in Sherpa's native library.
$required = [ordered]@{
    OfflineRecognizerConfig = @('maxActivePaths:I', 'hotwordsScore:F', 'blankPenalty:F')
    OfflineModelConfig = @('transducer:Lcom/k2fsa/sherpa/onnx/OfflineTransducerModelConfig;', 'senseVoice:Lcom/k2fsa/sherpa/onnx/OfflineSenseVoiceModelConfig;', 'numThreads:I', 'debug:Z')
    FeatureConfig = @('sampleRate:I', 'featureDim:I', 'dither:F')
    VadModelConfig = @('sileroVadModelConfig:Lcom/k2fsa/sherpa/onnx/SileroVadModelConfig;', 'tenVadModelConfig:Lcom/k2fsa/sherpa/onnx/TenVadModelConfig;', 'sampleRate:I', 'numThreads:I', 'provider:Ljava/lang/String;', 'debug:Z')
    SileroVadModelConfig = @('minSilenceDuration:F', 'minSpeechDuration:F', 'maxSpeechDuration:F', 'windowSize:I')
    TenVadModelConfig = @('minSilenceDuration:F', 'minSpeechDuration:F', 'maxSpeechDuration:F', 'windowSize:I')
}

$missing = @()
foreach ($entry in $required.GetEnumerator()) {
    $class = "com.k2fsa.sherpa.onnx.$($entry.Key)"
    $code = & $tool dex code --class $class $apkPath
    if ($LASTEXITCODE -ne 0) { throw "Could not inspect ${class} in $apkPath." }
    $fields = $code | ForEach-Object {
        if ($_ -match '^\s*\.field\s+.*?([\w$]+:\S+)') { $Matches[1] }
    }
    foreach ($field in $entry.Value) {
        if ($fields -cnotcontains $field) { $missing += "${class}.$field" }
    }
}
if ($missing.Count -gt 0) {
    throw "The release APK is missing Sherpa JNI fields:`n$($missing -join [Environment]::NewLine)"
}
Write-Output "Sherpa JNI fields verified in $apkPath."
