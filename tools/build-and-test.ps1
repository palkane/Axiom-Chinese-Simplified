param(
    [string]$GradleCache = "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1"
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Push-Location $root
try {
    function Find-Jar([string]$group, [string]$artifact, [string]$version) {
        $folder = Join-Path $GradleCache "$group/$artifact/$version"
        $jar = Get-ChildItem -LiteralPath $folder -Recurse -Filter "$artifact-$version.jar" | Select-Object -First 1
        if (!$jar) { throw "Missing dependency: $group/$artifact/$version in $GradleCache" }
        return $jar.FullName
    }
    $deps = @(
        (Find-Jar 'org.ow2.asm' 'asm' '9.9.1')
        (Find-Jar 'org.ow2.asm' 'asm-tree' '9.9.1')
        (Find-Jar 'org.ow2.asm' 'asm-analysis' '9.7.1')
        (Find-Jar 'com.google.code.gson' 'gson' '2.13.2')
        (Find-Jar 'it.unimi.dsi' 'fastutil' '8.5.18')
        (Join-Path $root 'vaultpatcher-all-1.5.3-fix.jar')
    ) -join ';'
    $vpHash = (Get-FileHash -LiteralPath 'vaultpatcher-all-1.5.3-fix.jar' -Algorithm SHA1).Hash
    if ($vpHash -ne '168c8263a6cb290677cca56defe495cbca03a6c2') { throw 'Unexpected VaultPatcher binary; official 1.5.3-fix required' }
    $sources = Get-ChildItem -LiteralPath $PSScriptRoot -Filter '*.java' | Select-Object -ExpandProperty FullName
    javac -encoding UTF-8 -cp $deps -d build/tools $sources
    if ($LASTEXITCODE -ne 0) { throw 'javac failed' }
    java -cp "build/tools;$deps" BuildLocalizationPatch Axiom-6.0.5-for-MC26.1.jar vaultpatcher/patch
    if ($LASTEXITCODE -ne 0) { throw 'Patch build failed' }
    if (Test-Path -LiteralPath (Join-Path $PSScriptRoot 'VerifyCompatibility.java')) {
        java -cp "build/tools;$deps" VerifyCompatibility Axiom-6.0.5-for-MC26.1.jar .
        if ($LASTEXITCODE -ne 0) { throw 'VaultPatcher compatibility verification failed' }
    }
    if (Test-Path -LiteralPath (Join-Path $PSScriptRoot 'test_translations.py')) {
        python tools/test_translations.py
        if ($LASTEXITCODE -ne 0) { throw 'Translation verification failed' }
    }
} finally {
    Pop-Location
}
