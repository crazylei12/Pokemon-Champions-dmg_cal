param(
  [string]$ApkPath = "android-app\app\build\outputs\apk\release\app-arm64-v8a-release.apk",
  [string]$ExpectedAbi = "",
  [string]$ExpectedSignerSha256 = ""
)

$ErrorActionPreference = "Stop"
. (Join-Path $PSScriptRoot "android-env.ps1") -Quiet

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$resolvedApkPath = if ([System.IO.Path]::IsPathRooted($ApkPath)) {
  (Resolve-Path -LiteralPath $ApkPath).Path
} else {
  (Resolve-Path -LiteralPath (Join-Path $repoRoot $ApkPath)).Path
}
$aapt2 = Join-Path $env:ANDROID_HOME "build-tools\36.0.0\aapt2.exe"
$apksigner = Join-Path $env:ANDROID_HOME "build-tools\36.0.0\apksigner.bat"
$packageMetadata = Get-Content -Raw -LiteralPath (Join-Path $repoRoot "package.json") | ConvertFrom-Json
$expectedVersionName = [string]$packageMetadata.version
if ($resolvedApkPath -match "[\\/]debug[\\/]") {
  $expectedVersionName += "-debug"
}
$expectedVersionCode = [string]$packageMetadata.androidVersionCode

function Get-Sha256Hex([string]$Path) {
  $algorithm = [System.Security.Cryptography.SHA256]::Create()
  $stream = [System.IO.File]::OpenRead($Path)
  try {
    return [BitConverter]::ToString($algorithm.ComputeHash($stream)).Replace("-", "")
  } finally {
    $stream.Dispose()
    $algorithm.Dispose()
  }
}

$badging = (& $aapt2 dump badging $resolvedApkPath | Out-String)
if ($LASTEXITCODE -ne 0) {
  throw "aapt2 could not inspect APK package metadata."
}
$packageLine = @($badging -split "`r?`n" | Where-Object { $_ -like "package:*" })
if ($packageLine.Count -ne 1 -or
    $packageLine[0] -notmatch "versionName='$([regex]::Escape($expectedVersionName))'" -or
    $packageLine[0] -notmatch "versionCode='$([regex]::Escape($expectedVersionCode))'") {
  throw "APK version mismatch. Expected $expectedVersionName ($expectedVersionCode); found: $($packageLine -join ', ')"
}

if (-not $ExpectedSignerSha256 -and $resolvedApkPath -match "[\\/]release[\\/]") {
  $fingerprintPath = Join-Path $repoRoot "config\release-signing-certificate.sha256"
  if (-not (Test-Path -LiteralPath $fingerprintPath -PathType Leaf)) {
    throw "Release signer fingerprint file is missing: $fingerprintPath"
  }
  $ExpectedSignerSha256 = (Get-Content -Raw -LiteralPath $fingerprintPath).Trim()
}

if ($ExpectedSignerSha256) {
  $signerOutput = (& $apksigner verify --print-certs $resolvedApkPath | Out-String)
  if ($LASTEXITCODE -ne 0) {
    throw "apksigner rejected the APK signature."
  }
  $signerMatches = [regex]::Matches($signerOutput, "Signer #\d+ certificate SHA-256 digest:\s*([0-9a-fA-F]+)")
  if ($signerMatches.Count -ne 1) {
    throw "Expected exactly one APK signer, found $($signerMatches.Count)."
  }
  $actualSigner = $signerMatches[0].Groups[1].Value.ToUpperInvariant()
  if ($actualSigner -ne $ExpectedSignerSha256.Replace(":", "").ToUpperInvariant()) {
    throw "APK signer mismatch. Expected $ExpectedSignerSha256; found $actualSigner"
  }
}

$permissions = (& $aapt2 dump permissions $resolvedApkPath | Out-String)
if ($LASTEXITCODE -ne 0) {
  throw "aapt2 could not inspect the APK."
}
if (-not $permissions.Contains("android.permission.INTERNET")) {
  throw "The APK is missing INTERNET permission required for user-triggered GitHub update checks."
}
if ($permissions.Contains("android.permission.ACCESS_NETWORK_STATE")) {
  throw "Unexpected network-state permission in APK: android.permission.ACCESS_NETWORK_STATE"
}

if ($ExpectedAbi) {
  $nativeCodeLine = @($badging -split "`r?`n" | Where-Object { $_ -like "native-code:*" })
  if ($nativeCodeLine.Count -ne 1 -or $nativeCodeLine[0] -ne "native-code: '$ExpectedAbi'") {
    throw "APK ABI mismatch. Expected only $ExpectedAbi; found: $($nativeCodeLine -join ', ')"
  }
}

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::OpenRead($resolvedApkPath)
$sha = [System.Security.Cryptography.SHA256]::Create()
try {
  $expectedReleaseVariantPath = Join-Path $repoRoot "config\android-release-variant.txt"
  $expectedReleaseVariant = (Get-Content -Raw -LiteralPath $expectedReleaseVariantPath).Trim()
  if ($expectedReleaseVariant -notin @("standard", "replay")) {
    throw "Invalid configured Android release variant: $expectedReleaseVariant"
  }
  $releaseVariantEntry = $zip.GetEntry("assets/release-variant.txt")
  if ($null -eq $releaseVariantEntry) {
    throw "Missing release variant identity in APK."
  }
  $releaseVariantReader = [System.IO.StreamReader]::new($releaseVariantEntry.Open())
  try {
    $actualReleaseVariant = $releaseVariantReader.ReadToEnd().Trim()
  } finally {
    $releaseVariantReader.Dispose()
  }
  if ($actualReleaseVariant -ne $expectedReleaseVariant) {
    throw "APK release variant mismatch. Expected $expectedReleaseVariant; found $actualReleaseVariant"
  }

  $licenseMappings = [ordered]@{
    "assets/licenses/THIRD_PARTY_NOTICES.md" = "THIRD_PARTY_NOTICES.md"
    "assets/licenses/smogon-damage-calc-MIT.txt" = "third_party/licenses/smogon-damage-calc-MIT.txt"
    "assets/licenses/pkmn-ps-MIT.txt" = "third_party/licenses/pkmn-ps-MIT.txt"
    "assets/licenses/pkmn-mods-MIT.txt" = "third_party/licenses/pkmn-mods-MIT.txt"
    "assets/licenses/pokemon-showdown-MIT.txt" = "third_party/licenses/pokemon-showdown-MIT.txt"
    "assets/licenses/pokeapi-BSD-3-Clause.txt" = "third_party/licenses/pokeapi-BSD-3-Clause.txt"
    "assets/licenses/pokeapi-sprites-CC0-1.0.txt" = "third_party/licenses/pokeapi-sprites-CC0-1.0.txt"
    "assets/licenses/APACHE-2.0.txt" = "third_party/licenses/APACHE-2.0.txt"
    "assets/licenses/ml-kit-TERMS.txt" = "third_party/licenses/ml-kit-TERMS.txt"
    "assets/licenses/42arch-pokemon-dataset-zh-MIT.txt" = "src/data/localization/sources/42arch-pokemon-dataset-zh/LICENSE"
  }

  foreach ($entryName in $licenseMappings.Keys) {
    $entry = $zip.GetEntry($entryName)
    if ($null -eq $entry) {
      throw "Missing license asset in APK: $entryName"
    }

    $stream = $entry.Open()
    try {
      $apkHash = [BitConverter]::ToString($sha.ComputeHash($stream)).Replace("-", "")
    } finally {
      $stream.Dispose()
    }
    $sourcePath = Join-Path $repoRoot $licenseMappings[$entryName]
    $sourceHash = Get-Sha256Hex $sourcePath
    if ($apkHash -ne $sourceHash) {
      throw "License asset differs from its tracked source: $entryName"
    }
  }

  foreach ($entryName in @(
    "assets/licenses/ml-kit/third_party_licenses.json",
    "assets/licenses/ml-kit/third_party_licenses.txt",
    "assets/licenses/ml-kit/latin/third_party_licenses.json",
    "assets/licenses/ml-kit/latin/third_party_licenses.txt"
  )) {
    $entry = $zip.GetEntry($entryName)
    if ($null -eq $entry -or $entry.Length -eq 0) {
      throw "Missing or empty ML Kit license asset in APK: $entryName"
    }
  }

  $featureEntry = $zip.GetEntry("assets/recognition/team-preview-templates-v2.bin")
  $metadataEntry = $zip.GetEntry("assets/recognition/team-preview-templates-v2.json")
  $roiEntry = $zip.GetEntry("assets/recognition/team-preview.safe-zone-roi.zh-Hans.v2.json")
  if ($null -eq $featureEntry -or $featureEntry.Length -eq 0) {
    throw "Missing or empty team-preview recognition feature pack in APK."
  }
  if ($null -eq $metadataEntry -or $metadataEntry.Length -eq 0) {
    throw "Missing or empty team-preview recognition feature metadata in APK."
  }
  if ($null -eq $roiEntry -or $roiEntry.Length -eq 0) {
    throw "Missing team-preview ROI metadata in APK."
  }
  $metadataReader = [System.IO.StreamReader]::new($metadataEntry.Open())
  try {
    $featureMetadata = $metadataReader.ReadToEnd() | ConvertFrom-Json
  } finally {
    $metadataReader.Dispose()
  }
  if ($featureMetadata.binaryFormat -ne "PTVFEAT2") {
    throw "Unexpected team-preview feature pack format in APK metadata."
  }
  if ([long]$featureMetadata.binary.bytes -ne $featureEntry.Length) {
    throw "Team-preview feature pack size does not match APK metadata."
  }
  $featureStream = $featureEntry.Open()
  try {
    $featureHash = [BitConverter]::ToString($sha.ComputeHash($featureStream)).Replace("-", "").ToLowerInvariant()
  } finally {
    $featureStream.Dispose()
  }
  if ($featureHash -ne ([string]$featureMetadata.binary.sha256).ToLowerInvariant()) {
    throw "Team-preview feature pack SHA-256 does not match APK metadata."
  }
  $roiStream = $roiEntry.Open()
  try {
    $roiHash = [BitConverter]::ToString($sha.ComputeHash($roiStream)).Replace("-", "").ToLowerInvariant()
  } finally {
    $roiStream.Dispose()
  }
  if ($roiHash -ne ([string]$featureMetadata.roi.sha256).ToLowerInvariant()) {
    throw "Team-preview ROI SHA-256 does not match APK metadata."
  }

  $presetsEntry = $zip.GetEntry("assets/damage/champions-presets.json")
  if ($null -eq $presetsEntry) {
    throw "Missing generated damage presets in APK."
  }
  $reader = [System.IO.StreamReader]::new($presetsEntry.Open())
  try {
    $presets = $reader.ReadToEnd() | ConvertFrom-Json
  } finally {
    $reader.Dispose()
  }
  $expectedLicenseAssets = @(
    "licenses/smogon-damage-calc-MIT.txt",
    "licenses/pkmn-ps-MIT.txt",
    "licenses/pkmn-mods-MIT.txt",
    "licenses/pokemon-showdown-MIT.txt"
  )
  if ((Compare-Object -ReferenceObject $expectedLicenseAssets -DifferenceObject @($presets.licenseAssets))) {
    throw "Generated damage preset attribution is incomplete in the APK."
  }

  if (@($zip.Entries | Where-Object { $_.FullName -match '(?i)(team_code_session_seed|state_private|access-token|\.private/)' }).Count -ne 0) {
    throw "Forbidden official session seed or private configuration in APK."
  }
  $resourceTable = (& $aapt2 dump resources $resolvedApkPath | Out-String)
  if ($LASTEXITCODE -ne 0) { throw "Could not inspect APK resource table." }
  # Release optimization shortens resource paths; resolve by stable resource name, not ZIP path.
  $caResource = [regex]::Match($resourceTable, 'resource (0x[0-9a-fA-F]+) raw/team_code_proxy_ca\s+\(\) \(file\) (\S+)')
  if (-not $caResource.Success) { throw "Missing proxy CA resource in APK." }
  $proxyCaEntry = $zip.GetEntry($caResource.Groups[2].Value)
  if ($null -eq $proxyCaEntry -or $proxyCaEntry.Length -eq 0) {
    throw "Missing dedicated team-code proxy CA certificate in APK."
  }
  $proxyCaStream = $proxyCaEntry.Open()
  try {
    $proxyCaHash = [BitConverter]::ToString($sha.ComputeHash($proxyCaStream)).Replace("-", "")
  } finally {
    $proxyCaStream.Dispose()
  }
  if ($proxyCaHash -ne (Get-Sha256Hex (Join-Path $repoRoot "android-app\app\src\main\res\raw\team_code_proxy_ca.crt"))) {
    throw "Packaged proxy CA differs from reviewed public certificate."
  }
  $hasProxyEndpoint = $false
  $hasProxyClient = $false
  foreach ($dexEntry in @($zip.Entries | Where-Object { $_.FullName -match '^classes\d*\.dex$' })) {
    $dexStream = $dexEntry.Open()
    $memory = [System.IO.MemoryStream]::new()
    try {
      $dexStream.CopyTo($memory)
      $dexText = [System.Text.Encoding]::UTF8.GetString($memory.ToArray())
      $hasProxyEndpoint = $hasProxyEndpoint -or $dexText.Contains("https://47.103.153.110/v1/team-code/resolve")
      $hasProxyClient = $hasProxyClient -or $dexText.Contains("TeamCodeProxyClient;")
    } finally {
      $dexStream.Dispose()
      $memory.Dispose()
      $dexText = $null
    }
  }
  if (-not $hasProxyEndpoint -or -not $hasProxyClient) {
    throw "APK is missing the fixed production proxy endpoint or client."
  }
  $isDebug = $expectedVersionName.EndsWith("-debug")
  $networkConfigName = if ($isDebug) { "network_security_config_debug" } else { "network_security_config" }
  $manifestTree = (& $aapt2 dump xmltree $resolvedApkPath --file AndroidManifest.xml | Out-String)
  if ($LASTEXITCODE -ne 0) { throw "Could not inspect APK manifest TLS policy." }
  $configResource = [regex]::Match($resourceTable, "resource (0x[0-9a-fA-F]+) xml/$networkConfigName\s+\(\) \(file\) (\S+)")
  if (-not $configResource.Success -or
      $manifestTree -notmatch "networkSecurityConfig[^`r`n]*@$($configResource.Groups[1].Value)") {
    throw "APK manifest does not select the expected network security configuration."
  }
  $expectedCleartext = if ($isDebug) { "true" } else { "false" }
  if ($manifestTree -notmatch "usesCleartextTraffic[^`r`n]*=$expectedCleartext(?:\s|$)") {
    throw "APK manifest cleartext policy is incorrect for this build type."
  }
  $networkTree = (& $aapt2 dump xmltree $resolvedApkPath --file $configResource.Groups[2].Value | Out-String)
  if ($LASTEXITCODE -ne 0) { throw "Could not inspect proxy domain TLS policy." }
  $domainPolicy = [regex]::Match($networkTree, '(?s)E: domain-config.*')
  if ($networkTree -notmatch "T: '47\.103\.153\.110'" -or
      -not $caResource.Success -or -not $domainPolicy.Success -or
      $domainPolicy.Value -notmatch 'cleartextTrafficPermitted=false' -or
      $domainPolicy.Value -notmatch 'includeSubdomains=false' -or
      $domainPolicy.Value -notmatch "src[^`r`n]*@$($caResource.Groups[1].Value)" -or
      $domainPolicy.Value -match '"system"|"user"') {
    throw "Proxy must trust only the dedicated CA for its exact IP and forbid cleartext."
  }
  if ($networkTree -notmatch "(?s)E: base-config.*?cleartextTrafficPermitted=$expectedCleartext" -or
      $networkTree -notmatch '"system"') {
    throw "Default TLS policy must retain system trust and the expected cleartext setting."
  }

  $teamCodeEntityMapEntry = $zip.GetEntry("assets/team-code/champions-entity-map.v20.json")
  if ($null -eq $teamCodeEntityMapEntry -or $teamCodeEntityMapEntry.Length -eq 0) {
    throw "Missing or empty Pokemon Champions team-code entity map in APK."
  }
  $teamCodeEntityMapStream = $teamCodeEntityMapEntry.Open()
  try {
    $apkTeamCodeEntityMapHash = [BitConverter]::ToString($sha.ComputeHash($teamCodeEntityMapStream)).Replace("-", "")
  } finally {
    $teamCodeEntityMapStream.Dispose()
  }
  $sourceTeamCodeEntityMapPath = Join-Path $repoRoot "tools\team-code-resolver\data\champions-entity-map.v20.json"
  $sourceTeamCodeEntityMapHash = Get-Sha256Hex $sourceTeamCodeEntityMapPath
  if ($apkTeamCodeEntityMapHash -ne $sourceTeamCodeEntityMapHash) {
    throw "Packaged team-code entity map differs from its tracked source."
  }
} finally {
  $sha.Dispose()
  $zip.Dispose()
}

$apk = Get-Item -LiteralPath $resolvedApkPath
$abiSummary = if ($ExpectedAbi) { ", ABI $ExpectedAbi" } else { "" }
$signerSummary = if ($ExpectedSignerSha256) { ", production signer verified" } else { "" }
Write-Output "APK release check passed: $($apk.Name) ($($apk.Length) bytes), version $expectedVersionName ($expectedVersionCode)$abiSummary$signerSummary, $expectedReleaseVariant variant identity, recognition and team-code data plus licenses present, proxy-only endpoint and dedicated CA/cleartext policy verified, official seed forbidden."
