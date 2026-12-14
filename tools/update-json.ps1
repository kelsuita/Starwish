param(
    [string]$Tag = "",
    [string]$ApkDir = "",
    [string]$Output = "",
    [string]$Commit = ""
)

# Generates the update.json asset that ships next to the release APKs. The app reads it to learn
# the monotonic versionCode and APK checksums, so a release whose assets are replaced with a newer
# build is still detected as an update even when the tag and versionName stay the same.
#
# Usage (after `gradlew :app:assembleRelease` and creating the tag):
#   powershell -ExecutionPolicy Bypass -File tools\update-json.ps1 -Tag v2.7.7.6
# Then upload the printed file to the GitHub and Gitee releases as an extra asset.

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
if ([string]::IsNullOrWhiteSpace($ApkDir)) { $ApkDir = Join-Path $projectRoot 'app\build\outputs\apk\release' }
if ([string]::IsNullOrWhiteSpace($Output)) { $Output = Join-Path $projectRoot 'app\build\outputs\update.json' }

$gradlePath = Join-Path $projectRoot 'app\build.gradle.kts'
$gradle = Get-Content -Path $gradlePath -Raw -Encoding UTF8
$versionCodeMatch = [regex]::Match($gradle, 'versionCode\s*=\s*(\d+)')
$versionNameMatch = [regex]::Match($gradle, 'versionName\s*=\s*"([^"]+)"')
if (!$versionCodeMatch.Success -or !$versionNameMatch.Success) {
    throw 'Could not read versionCode/versionName from app/build.gradle.kts.'
}
$versionCode = [int]$versionCodeMatch.Groups[1].Value
$versionName = $versionNameMatch.Groups[1].Value

if ([string]::IsNullOrWhiteSpace($Tag)) {
    $Tag = (& git -C $projectRoot describe --tags --exact-match HEAD 2>$null)
    if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($Tag)) {
        throw 'HEAD has no exact tag; pass -Tag <name>.'
    }
    $Tag = $Tag.Trim()
}
if ([string]::IsNullOrWhiteSpace($Commit)) {
    $Commit = (& git -C $projectRoot rev-parse --short "$Tag^{commit}" 2>$null)
    if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($Commit)) {
        $Commit = (& git -C $projectRoot rev-parse --short HEAD).Trim()
    } else {
        $Commit = $Commit.Trim()
    }
}

$abiForFile = [ordered]@{
    'app-arm64-v8a-release.apk'   = 'arm64-v8a'
    'app-armeabi-v7a-release.apk' = 'armeabi-v7a'
    'app-x86-release.apk'         = 'x86'
    'app-x86_64-release.apk'      = 'x86_64'
    'app-universal-release.apk'   = 'universal'
}
$apks = New-Object System.Collections.Generic.List[object]
foreach ($entry in $abiForFile.GetEnumerator()) {
    $path = Join-Path $ApkDir $entry.Key
    if (!(Test-Path $path)) { throw "Missing release APK: $path" }
    $file = Get-Item $path
    $apks.Add([ordered]@{
        name   = $entry.Key
        abi    = $entry.Value
        size   = $file.Length
        sha256 = (Get-FileHash -Path $path -Algorithm SHA256).Hash.ToLowerInvariant()
    })
}

$manifest = [ordered]@{
    format      = 'starswish-update'
    version     = 1
    versionCode = $versionCode
    versionName = $versionName
    tagName     = $Tag
    buildCommit = $Commit
    apks        = $apks
}
$json = ($manifest | ConvertTo-Json -Depth 6) + "`n"
$parent = Split-Path $Output -Parent
if (!(Test-Path $parent)) { New-Item -ItemType Directory -Force -Path $parent | Out-Null }
[System.IO.File]::WriteAllText($Output, $json, (New-Object System.Text.UTF8Encoding($false)))
Write-Output $Output
