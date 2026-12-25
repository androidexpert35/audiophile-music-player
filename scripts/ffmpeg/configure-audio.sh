#!/usr/bin/env bash
# Run in a fresh FFmpeg 8.1 source tree after building static SoXR for the same ABI.
set -euo pipefail

# Keep the scanner's formats plus the lossless containers accepted by direct opens.
# IFF handles DSDIFF, while DSF supplies planar DSD.
# wavdec requires spdif to distinguish IEC 61937 bursts from ordinary PCM.
demuxers=aac,aiff,ape,asf,caf,dsf,flac,iff,loas,matroska,mov,mp3,ogg,spdif,tta,w64,wav,wv
decoders=aac,aac_latm,alac,ape,flac,mp1float,mp2float,mp3float,mp3adufloat,mp3on4float,opus,vorbis
decoders+=,wavpack,tta,wmalossless,wmapro,wmav1,wmav2,wmavoice,dsd_lsbf,dsd_msbf,dsd_lsbf_planar,dsd_msbf_planar,dst
decoders+=,adpcm_ima_wav,adpcm_ima_qt,adpcm_ms,adpcm_g722,adpcm_g726,adpcm_g726le,gsm_ms,amrnb,amrwb,ac3,eac3,dca
parsers=aac,aac_latm,ac3,dca,flac,mpegaudio,opus,vorbis
pcm=$(sed -n 's/^extern const FFCodec ff_\(pcm_[a-z0-9_]*\)_decoder;.*/\1/p' libavcodec/allcodecs.c | grep -v '_at$' | paste -sd, -)
filters=aresample,aformat,volume,alimiter,lowpass,aexciter,equalizer,stereotools,asplit,amix,amultiply

# The host environment supplies the NDK LLVM tools on PATH. Use a relative path
# to SoXR so neither host-specific absolute paths nor user names enter the binary.
bash configure --prefix=/audiophile --target-os=android --arch=aarch64 --enable-cross-compile \
    --cc="clang --target=aarch64-linux-android33" --cxx="clang++ --target=aarch64-linux-android33" \
    --host-cc="${HOST_CC:-cc}" --ar=llvm-ar --nm=llvm-nm --ranlib=llvm-ranlib --strip=llvm-strip \
    --extra-cflags="-O3 -fPIC -I../soxr/src" \
    --extra-ldflags="-L../soxr-build/src -Wl,-z,max-page-size=16384" --extra-libs=-lm \
    --enable-shared --disable-static --enable-pic --disable-debug --disable-doc --disable-programs \
    --disable-autodetect --enable-zlib --enable-libsoxr --disable-network --disable-avdevice \
    --disable-swscale --disable-everything --enable-protocol=file \
    --enable-demuxer="$demuxers" --enable-decoder="$decoders,$pcm" \
    --enable-parser="$parsers" \
    --enable-bsf=aac_adtstoasc --enable-filter="$filters"

# configure can warn and still succeed if a component has unmet dependencies.
for kind in demuxer decoder filter parser; do
    case $kind in
        demuxer) required=$demuxers ;;
        decoder) required=$decoders,$pcm ;;
        filter) required=$filters ;;
        parser) required=$parsers ;;
    esac
    for item in ${required//,/ }; do
        printf '#define CONFIG_%s_%s 1\n' "${item^^}" "${kind^^}"
    done
done > required-components.txt
if ! awk 'NR==FNR { enabled[$0]=1; next } !($0 in enabled) { print "Missing:", $0; failed=1 }
          END { exit failed }' config_components.h required-components.txt; then
    exit 1
fi
