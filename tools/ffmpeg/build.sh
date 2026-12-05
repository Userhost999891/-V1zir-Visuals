#!/bin/sh
# Builds the ffmpeg.exe that ships in the mod (src/main/resources/v1zir/ffmpeg/windows-x86_64) for its video
# wallpapers: FFmpeg 7.1.5 (git tag n7.1.5, commit 3a0867c2bfda4a4d4309ca1a8cbdc6175e67f587), cross-compiled for
# 64-bit Windows with mingw-w64, static, LGPL 2.1 or later (no GPL or non-free parts), reading video files only, with
# dav1d 1.5.1 (git tag 1.5.1, commit 42b2b24fb8819f1ed3643aa9cf2a62f03868e3aa, BSD 2-Clause) for AV1 videos.
# Needs: git, make, nasm, ninja, meson and gcc-mingw-w64-x86-64 (Debian/Ubuntu; meson from pip).
# Usage: tools/ffmpeg/build.sh <work dir>
set -e
work=${1:-build/ffmpeg}
mkdir -p "$work"
cd "$work"
work=$(pwd)
# dav1d, static, for the AV1 decoder.
[ -d dav1d ] || git clone --depth 1 --branch 1.5.1 https://github.com/videolan/dav1d dav1d
(cd dav1d && meson setup build --cross-file package/crossfiles/x86_64-w64-mingw32.meson --default-library=static \
 --buildtype=release -Denable_tools=false -Denable_tests=false -Denable_examples=false --prefix="$work/prefix" \
 && ninja -C build install)
[ -d src ] || git clone --depth 1 --branch n7.1.5 https://github.com/FFmpeg/FFmpeg src
cd src
PKG_CONFIG_LIBDIR="$work/prefix/lib/pkgconfig" ./configure --target-os=mingw32 --arch=x86_64 \
 --cross-prefix=x86_64-w64-mingw32- --pkg-config=pkg-config --pkg-config-flags=--static \
 --disable-everything --disable-autodetect --disable-doc --disable-debug --disable-network \
 --disable-ffplay --disable-ffprobe --enable-ffmpeg --enable-static --disable-shared --extra-ldflags=-static \
 --enable-w32threads --enable-protocol=file,pipe \
 --enable-libdav1d \
 --enable-demuxer=mov,matroska,avi,mpegts,flv,m4v,h264,hevc,ivf,obu \
 --enable-decoder=h264,hevc,vp8,vp9,mpeg4,mpeg2video,mpeg1video,mjpeg,msmpeg4v3,libdav1d \
 --enable-parser=h264,hevc,vp8,vp9,mpeg4video,mpegvideo,mjpeg,av1 \
 --enable-bsf=h264_mp4toannexb,hevc_mp4toannexb,vp9_superframe_split \
 --enable-filter=scale,format,null,fps,crop,pad,setsar \
 --enable-encoder=rawvideo --enable-muxer=rawvideo,null \
 --enable-swscale --enable-avfilter
make -j"$(nproc)"
echo "Built $(pwd)/ffmpeg.exe"
