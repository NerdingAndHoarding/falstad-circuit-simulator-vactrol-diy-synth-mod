param(
    [string]$Version = "0.1.0-beta.1"
)

$ErrorActionPreference = "Stop"
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$appDir = Join-Path $repoRoot "app"
$siteDir = Join-Path $repoRoot "site"
$warDir = Join-Path $appDir "war"
$distDir = Join-Path $appDir "dist"
$releaseDir = Join-Path $repoRoot "release"

function Assert-GeneratedPath([string]$Target) {
    $full = [System.IO.Path]::GetFullPath($Target)
    $prefix = $repoRoot.TrimEnd('\') + '\'
    if (-not $full.StartsWith($prefix, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "Refusing to modify a path outside the repository: $full"
    }
    return $full
}

if (-not (Test-Path -LiteralPath (Join-Path $siteDir "circuitjs.html"))) {
    throw "site/circuitjs.html is missing. Run gradlew.bat makeSite first."
}

foreach ($generated in @($warDir, $distDir, $releaseDir)) {
    $safePath = Assert-GeneratedPath $generated
    if (Test-Path -LiteralPath $safePath) {
        Remove-Item -LiteralPath $safePath -Recurse -Force
    }
}

Copy-Item -LiteralPath $siteDir -Destination $warDir -Recurse

$npm = "C:\Program Files\nodejs\npm.cmd"
if (-not (Test-Path -LiteralPath $npm)) { $npm = "npm.cmd" }
& $npm ci --prefix $appDir
if ($LASTEXITCODE -ne 0) { throw "npm ci failed" }
& $npm run package:win --prefix $appDir
if ($LASTEXITCODE -ne 0) { throw "Electron packaging failed" }

$packageDir = Get-ChildItem -LiteralPath $distDir -Directory | Select-Object -First 1
if (-not $packageDir) { throw "Electron package directory was not created" }

foreach ($notice in @("LICENSE", "COPYING.txt", "LICENSING.md", "MODIFICATIONS.md", "THIRD_PARTY_NOTICES.md", "README.md")) {
    Copy-Item -LiteralPath (Join-Path $repoRoot $notice) -Destination $packageDir.FullName
}

New-Item -ItemType Directory -Path $releaseDir | Out-Null
$zipName = "Falstad-Circuit-Simulator-Vactrol-DIY-Synth-Mod-v$Version-win-x64.zip"
$zipPath = Join-Path $releaseDir $zipName
Compress-Archive -Path (Join-Path $packageDir.FullName "*") -DestinationPath $zipPath -CompressionLevel Optimal

$hash = Get-FileHash -LiteralPath $zipPath -Algorithm SHA256
"$($hash.Hash.ToLowerInvariant())  $zipName" | Set-Content -LiteralPath (Join-Path $releaseDir "SHA256SUMS.txt") -Encoding ascii
Write-Output $zipPath
