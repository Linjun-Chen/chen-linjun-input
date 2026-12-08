[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [string]$ModelDirectory,
    [ValidateSet('auto', 'zh', 'en')]
    [string]$Language = 'auto',
    [ValidateSet('zh', 'en')]
    [string]$UiLanguage,
    [string]$NumberReviewDirectory,
    [string]$ReviewSpeechModelDirectory,
    [string]$MandarinReviewDirectory,
    [string]$EnglishAccuracyDirectory,
    [ValidatePattern('^(?:[A-Z]|F(?:[1-9]|1[01]))$')]
    [string]$RecordKey = 'R',
    [ValidatePattern('^(?:[A-Z]|F(?:[1-9]|1[01]))$')]
    [string]$InsertKey = 'D',
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'

if ($RecordKey -eq $InsertKey) {
    throw 'Recording and insertion need different keys.'
}

if (-not $ModelDirectory) {
    Add-Type -AssemblyName System.Windows.Forms
    $picker = New-Object System.Windows.Forms.FolderBrowserDialog
    try {
        $picker.Description = 'Select the extracted offline speech model folder (with tokens.txt)'
        if ($picker.ShowDialog() -ne [System.Windows.Forms.DialogResult]::OK) {
            return
        }
        $ModelDirectory = $picker.SelectedPath
    } finally {
        $picker.Dispose()
    }
}

$folder = Get-Item -LiteralPath $ModelDirectory
if (-not $folder.PSIsContainer -or
    -not (Test-Path -LiteralPath (Join-Path $folder.FullName 'tokens.txt') -PathType Leaf)) {
    throw 'Select the extracted model folder containing tokens.txt.'
}

if (Test-Path -LiteralPath (Join-Path $folder.FullName 'model.int8.onnx') -PathType Leaf) {
    $model = 'sensevoice'
} elseif (Test-Path -LiteralPath (Join-Path $folder.FullName 'encoder-epoch-99-avg-1.int8.onnx') -PathType Leaf) {
    $model = 'x-asr'
} elseif (Test-Path -LiteralPath (Join-Path $folder.FullName 'encoder.int8.onnx') -PathType Leaf) {
    $model = 'parakeet-v2'
    if ($PSBoundParameters.ContainsKey('Language') -and $Language -ne 'en') {
        throw 'This English speech pack uses -Language en. Select a SenseVoice model for other languages.'
    }
    $Language = 'en'
} else {
    throw 'Choose an extracted SenseVoice, X-ASR or Parakeet v2 speech pack.'
}

$uv = Get-Command uv -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $uv) {
    throw 'Install uv and add it to PATH before starting dictation.'
}
foreach ($command in 'java', 'javac') {
    if (-not (Get-Command $command -CommandType Application -ErrorAction SilentlyContinue)) {
        throw 'Install JDK 21 and add java and javac to PATH before starting dictation.'
    }
}

$arguments = @('run', '--no-project', '--python', '3.12',
    '--with', 'sherpa-onnx==2.0.3', '--with', 'sounddevice==0.5.5')
if ($Offline) {
    $arguments += '--offline'
}
$arguments += @('python', (Join-Path $PSScriptRoot 'dictation_window.py'),
    '--model-dir', $folder.FullName, '--model', $model, '--language', $Language,
    '--record-shortcut', '--insert-shortcut', '--record-key', $RecordKey, '--insert-key', $InsertKey)
if ($UiLanguage) {
    $arguments += @('--ui-language', $UiLanguage)
}
if ($NumberReviewDirectory) {
    $review = Get-Item -LiteralPath $NumberReviewDirectory
    if (-not $review.PSIsContainer -or
        -not (Test-Path -LiteralPath (Join-Path $review.FullName 'model.int8.onnx') -PathType Leaf) -or
        -not (Test-Path -LiteralPath (Join-Path $review.FullName 'tokens.txt') -PathType Leaf)) {
        throw 'Select the extracted number-review folder containing model.int8.onnx and tokens.txt.'
    }
    $arguments += @('--number-review-dir', $review.FullName)
}
if ($ReviewSpeechModelDirectory) {
    $speech = Get-Item -LiteralPath $ReviewSpeechModelDirectory
    if (-not $speech.PSIsContainer -or
        -not (Test-Path -LiteralPath (Join-Path $speech.FullName 'model.int8.onnx') -PathType Leaf) -or
        -not (Test-Path -LiteralPath (Join-Path $speech.FullName 'tokens.txt') -PathType Leaf)) {
        throw 'Select the extracted SenseVoice folder containing model.int8.onnx and tokens.txt.'
    }
    $arguments += @('--review-speech-model-dir', $speech.FullName)
}
if ($MandarinReviewDirectory) {
    $mandarin = Get-Item -LiteralPath $MandarinReviewDirectory
    if (-not $mandarin.PSIsContainer) {
        throw 'Select the extracted Fun-ASR-Nano Mandarin review folder.'
    }
    $arguments += @('--mandarin-review-dir', $mandarin.FullName)
}
if ($EnglishAccuracyDirectory) {
    $english = Get-Item -LiteralPath $EnglishAccuracyDirectory
    if (-not $english.PSIsContainer) {
        throw 'Select the extracted Parakeet v2 English speech pack folder.'
    }
    $arguments += @('--english-accuracy-dir', $english.FullName)
}

& $uv.Source @arguments
if ($LASTEXITCODE -ne 0) {
    throw "Dictation exited with code $LASTEXITCODE."
}
