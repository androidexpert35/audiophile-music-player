<#
.SYNOPSIS
Build the pinned ARM64 decoder and SoXR without modifying the app unless -Install is given.
.DESCRIPTION
Requires Android SDK NDK 28.2 and CMake 3.22.1. On Windows use Git for Windows
and Visual Studio C++ Build Tools with Windows SDK. On Linux use pwsh and build-essential.
#>
[CmdletBinding()]
param(
    [switch]$Install,
    [ValidateRange(1, 64)][int]$Jobs = 8,
    [string]$Sdk = $env:ANDROID_HOME
)
$ErrorActionPreference = 'Stop'
if (!$Sdk) { $Sdk = $env:ANDROID_SDK_ROOT }
$windowsHost = $env:OS -eq 'Windows_NT'
if (!$Sdk -and $windowsHost) { $Sdk = "$env:LOCALAPPDATA/Android/Sdk" }
if (!$Sdk) { throw 'Set ANDROID_HOME or supply -Sdk.' }

$hostTag = if ($windowsHost) { 'windows-x86_64' } else { 'linux-x86_64' }
$ndk = (Resolve-Path "$Sdk/ndk/28.2.13676358").Path
$llvm = "$ndk/toolchains/llvm/prebuilt/$hostTag/bin"
$cm = (Resolve-Path "$Sdk/cmake/3.22.1/bin").Path
$cache = Join-Path $PSScriptRoot '../app/build/ffmpeg-audio'
$work = New-Item -ItemType Directory -Path "$cache/run-$([guid]::NewGuid().ToString('N'))" -Force

function Invoke-BuildTool([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program failed ($LASTEXITCODE) in $(Get-Location)" }
}

function Get-PinnedArchive([string]$Name, [string]$Url, [string]$Digest) {
    $file = Join-Path $cache $Name
    if (!(Test-Path -LiteralPath $file)) {
        $download = Join-Path $work $Name
        Invoke-BuildTool (Get-Command curl -CommandType Application | Select-Object -First 1).Source @('-fsSL', '--retry', '3', $Url, '-o', $download)
        if ((Get-FileHash $download).Hash -ne $Digest) { throw "Invalid download: $Url" }
        Move-Item -LiteralPath $download -Destination $file
    }
    if ((Get-FileHash $file).Hash -ne $Digest) { throw "Checksum mismatch: $file" }
    return $file
}

$oldPath, $oldInclude, $oldHostCC = $env:PATH, $env:INCLUDE, $env:HOST_CC
Push-Location $work
try {
    $env:PATH = "$llvm$([IO.Path]::PathSeparator)$oldPath"
    $bash = 'bash'
    $make = 'make'
    $env:HOST_CC = 'gcc'
    if ($windowsHost) {
        $bash = (Resolve-Path "$env:ProgramFiles/Git/bin/bash.exe").Path
        # The NDK compiler can compile FFmpeg's host probes using the native CRT headers.
        $vs = "${env:ProgramFiles(x86)}/Microsoft Visual Studio"
        $tools = & "$vs/Installer/vswhere.exe" -latest -products '*' -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath
        if (!$tools) { throw 'Visual Studio C++ Build Tools missing.' }
        $vc = Get-ChildItem "$tools/VC/Tools/MSVC/*/include/vcruntime.h" | Sort-Object FullName | Select-Object -Last 1
        $crt = Get-ChildItem "${env:ProgramFiles(x86)}/Windows Kits/10/Include/*/ucrt/ctype.h" | Sort-Object FullName | Select-Object -Last 1
        if (!$vc -or !$crt) { throw 'Windows SDK and MSVC headers required.' }
        $env:INCLUDE = "$($crt.DirectoryName);$($vc.DirectoryName)"
        $env:HOST_CC = 'clang --target=x86_64-pc-windows-msvc'
        # Use the MSYS make executable with Git Bash's runtime. NDK make uses cmd.exe.
        $archive = Get-PinnedArchive make.zst 'https://repo.msys2.org/msys/x86_64/make-4.4.1-3-x86_64.pkg.tar.zst' 'AF0BDBA17F06FE037F0194069ADAA31A8FE45F1A11381501896AEA1FAE37BD5D'
        Invoke-BuildTool tar @('-xf', $archive, 'usr/bin/make.exe')
        $make = '../usr/bin/make.exe'
    }

    $ffmpeg = Get-PinnedArchive ffmpeg.tar.xz 'https://ffmpeg.org/releases/ffmpeg-8.1.tar.xz' 'B072AED6871998CCE9B36E7774033105CA29E33632BE5B6347F3206898E0756A'
    $soxr = Get-PinnedArchive soxr.tar.gz 'https://codeload.github.com/chirlu/soxr/tar.gz/945b592b70470e29f917f4de89b4281fbbd540c0' 'AE970B44833C7DD2B088D5928B27C7F1796198FF5BC5386B90393AAF33E53D51'
    Invoke-BuildTool tar @('-xf', $ffmpeg)
    New-Item -ItemType Directory soxr | Out-Null
    # The upstream LSR test symlink requires Windows developer mode and is unused.
    Invoke-BuildTool tar @('-xf', $soxr, '--strip-components=1', '--exclude=*/inst-check-soxr-lsr', '-C', 'soxr')
    Invoke-BuildTool "$cm/cmake" @(
        '-S', 'soxr', '-B', 'soxr-build', '-G', 'Ninja', "-DCMAKE_MAKE_PROGRAM=$cm/ninja$(if ($windowsHost) {'.exe'})",
        "-DCMAKE_TOOLCHAIN_FILE=$ndk/build/cmake/android.toolchain.cmake",
        '-DANDROID_ABI=arm64-v8a', '-DANDROID_PLATFORM=android-33', '-DCMAKE_BUILD_TYPE=Release',
        '-DCMAKE_POSITION_INDEPENDENT_CODE=ON', '-DBUILD_TESTS=OFF', '-DBUILD_SHARED_LIBS=OFF',
        '-DWITH_OPENMP=OFF', '-DWITH_LSR_BINDINGS=OFF'
    )
    Invoke-BuildTool "$cm/cmake" @('--build', 'soxr-build', '--target', 'soxr', '-j', $Jobs)
    Copy-Item "$PSScriptRoot/ffmpeg/configure-audio.sh" .
    Write-Host "Configuring FFmpeg in $work"
    Invoke-BuildTool $bash @('-c', 'cd ffmpeg-8.1 && bash ../configure-audio.sh')
    Invoke-BuildTool $bash @('-c', "cd ffmpeg-8.1 && $make -j$Jobs LN_S='cp -f' install-libs install-headers DESTDIR=../stage")
    $output = Join-Path $work 'stage/audiophile'
    Copy-Item 'soxr/LICENCE' "$output/SoXR-LICENCE"
    Copy-Item 'ffmpeg-8.1/COPYING.LGPLv2.1' "$output/FFmpeg-LGPLv2.1"
    & "$PSScriptRoot/install-ffmpeg-prebuilt.ps1" -OutputRoot $output -VerifyOnly:(!$Install)
    Write-Host "Verified native package: $output"
} finally {
    Pop-Location
    $env:PATH, $env:INCLUDE, $env:HOST_CC = $oldPath, $oldInclude, $oldHostCC
}
