# ARM64 audio libraries

Gradle consumes the checked-in libraries directly. Rebuild them when upgrading
FFmpeg, SoXR, the Android platform level or the DSP filter list.

## Build locally

Install Android NDK **28.2.13676358** and Android SDK CMake **3.22.1** with SDK Manager.
Set `ANDROID_HOME` or pass `-Sdk`. The Windows default is `%LOCALAPPDATA%\Android\Sdk`.

- Windows x64 requires Git for Windows in Program Files, Visual Studio C++ Build
  Tools with the Windows SDK, curl and a tar supporting Zstandard. The build uses
  Git Bash and a checksum-pinned MSYS GNU Make inside the work directory.
- Linux x64 requires PowerShell 7, Bash, GCC, GNU Make, tar, xz, curl and standard
  build utilities. The manual **Build ARM64 FFmpeg** workflow packages the result
  for download without changing the repository.

Run from the root with PowerShell 7. The first command only builds and verifies.
The second also updates `app/src/main/jniLibs/arm64-v8a` and `app/src/main/cpp/include`.

```powershell
./scripts/build-ffmpeg.ps1
./scripts/build-ffmpeg.ps1 -Install
```

Each invocation creates a separate `app/build/ffmpeg-audio/run-*/stage/audiophile`
package. It contains the five shared libraries, public headers and license files.
Archives are cached under `app/build/ffmpeg-audio` and checked against SHA-256 on
each build. Remove a damaged archive to download it again. Avoid running Gradle
clean during compilation.

To install an existing package, put the NDK's LLVM bin directory on PATH and run
`./scripts/install-ffmpeg-prebuilt.ps1 -OutputRoot <extracted-package>`.
Use only trusted packages. The installer checks the ABI, 16 KB segment alignment,
SONAME, dependencies and SoXR before copying. It leaves libusb untouched.

## Audio profile and verification

[FFmpeg 8.1](https://ffmpeg.org/releases/ffmpeg-8.1.tar.xz) links
[SoXR 0.1.3](https://github.com/chirlu/soxr/tree/945b592b70470e29f917f4de89b4281fbbd540c0)
as position-independent static code inside libswresample. The app uses shared
FFmpeg libraries. Keep the matching sources and licenses with release materials.
The local-file protocol and custom AVIO cover paths and Android document descriptors.
The [profile](configure-audio.sh) lists the demuxers, decoders and DSP filters.
It excludes network access, video codecs, swscale, device capture and encoders.

After an update, build the debug APK and run the native tests on a device with
`arm64-v8a` support, including emulators with ARM translation.

```powershell
rtk gradlew :app:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile.NativeDspChainTest,com.androidexpert35.audiophilemusicplayer.data.quality.QualityAnalyzerInstrumentedTest'
```

For codec changes, compare decoded lengths and checksums before and after a seek
against the previous build. Include DSF and DFF in raw and PCM modes, WAV at
16/24/32 bits, AIFF, FLAC, ALAC, MP3, AAC, Vorbis, Opus and WMA. Verify USB
transport separately on a physical DAC.

The WAV demuxer uses the S/PDIF demuxer to identify compressed IEC 61937 bursts.
The instrumented regression test opens two PCM-tagged WAV files containing
encoded silence. To regenerate them with a host FFmpeg that includes encoders,
run the following from `app/src/androidTest/assets/iec61937` in Bash.

```bash
for codec in ac3 dca; do
    ffmpeg -f lavfi -i anullsrc=r=48000:cl=stereo -t 0.25 -c:a "$codec" -strict -2 -b:a 384k -f spdif "$codec.spdif"
    ffmpeg -f s16le -ar 48000 -ac 2 -i "$codec.spdif" -map_metadata -1 -fflags +bitexact -c:a copy "$codec.wav"
done
```
