<#
.SYNOPSIS
Validate a staged ARM64 FFmpeg package before updating Audiophile's five libraries and headers.
.DESCRIPTION
Use with the output of build-ffmpeg.ps1 and the NDK LLVM tools on PATH.
The installer never copies other libraries such as libusb or a standalone SoXR.
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$OutputRoot,
    [switch]$VerifyOnly
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path -LiteralPath $OutputRoot).Path
$main = Join-Path $PSScriptRoot '../app/src/main'
$names = 'avcodec', 'avformat', 'avfilter', 'avutil', 'swresample'
$files = $names | ForEach-Object { "lib$_.so" }
$allowed = @('libc.so', 'libm.so', 'libdl.so', 'libz.so', 'liblog.so', 'libandroid.so') + $files

# Check the actual binary interface, including every load segment and transitive dependency.
foreach ($name in $names) {
    $lib = "lib$name"
    $file = "$root/lib/$lib.so"
    $elf = & llvm-readelf -h -l -d -W $file
    if ($LASTEXITCODE -ne 0 -or !($elf -match 'Machine:\s+AArch64') -or
        !($elf -match "\(SONAME\).*\[$lib\.so\]")) {
        throw "Expected an Android ARM64 shared library with SONAME $lib.so"
    }
    $loads = $elf -match '^\s*LOAD\s'
    if (!$loads) { throw "No loadable segments in $lib" }
    foreach ($load in $loads) {
        if ([int64]($load.Trim() -split '\s+')[-1] -lt 16384) { throw "Invalid 16 KB alignment in $lib" }
    }
    foreach ($line in ($elf -match '\(NEEDED\)')) {
        if ($line -notmatch '\[([^\]]+)\]' -or $Matches[1] -cnotin $allowed) {
            throw "Unexpected dependency for $lib - $line"
        }
    }
    if (!(Test-Path -LiteralPath "$root/include/$lib/version.h")) { throw "Missing $lib headers" }
}
$config = & llvm-strings "$root/lib/libswresample.so" | Select-String -SimpleMatch '--enable-libsoxr'
if ($LASTEXITCODE -ne 0 -or !$config) { throw 'SoXR support missing from libswresample.' }
if ($VerifyOnly) { return }

foreach ($name in $names) {
    Copy-Item -LiteralPath "$root/lib/lib$name.so" -Destination "$main/jniLibs/arm64-v8a/" -Force
    Copy-Item -LiteralPath "$root/include/lib$name" -Destination "$main/cpp/include/" -Recurse -Force
}
