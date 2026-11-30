#!/bin/sh
# Builds the ffmpeg.exe that ships in the mod (src/main/resources/v1zir/ffmpeg/windows-x86_64) for its video
# wallpapers: FFmpeg 7.1.5 (git tag n7.1.5, commit 3a0867c2bfda4a4d4309ca1a8cbdc6175e67f587), cross-compiled for
# 64-bit Windows with mingw-w64, static, LGPL 2.1 or later (no GPL or non-free parts), reading video files only.
# Needs: git, make, nasm and gcc-mingw-w64-x86-64 (Debian/Ubuntu). Usage: tools/ffmpeg/build.sh <work dir>
set -e
work=${1:-build/ffmpeg}
mkdir -p "$work"
cd "$work"
[ -d src ] || git clone --depth 1 --branch n7.1.5 https://github.com/FFmpeg/FFmpeg src
cd src
./configure --target-os=mingw32 --arch=x86_64 --cross-prefix=x86_64-w64-mingw32- \
 --disable-everything --disable-autodetect --disable-doc --disable-debug --disable-network \
 --disable-ffplay --disable-ffprobe --enable-ffmpeg --enable-static --disable-shared --extra-ldflags=-static \
 --enable-w32threads --enable-protocol=file,pipe \
 --enable-demuxer=mov,matroska,avi,mpegts,flv,m4v,h264,hevc,ivf \
 --enable-decoder=h264,hevc,vp8,vp9,mpeg4,mpeg2video,mpeg1video,mjpeg,msmpeg4v3 \
 --enable-parser=h264,hevc,vp8,vp9,mpeg4video,mpegvideo,mjpeg \
 --enable-bsf=h264_mp4toannexb,hevc_mp4toannexb,vp9_superframe_split \
 --enable-filter=scale,format,null,fps,crop,pad,setsar \
 --enable-encoder=rawvideo --enable-muxer=rawvideo,null \
 --enable-swscale --enable-avfilter
make -j"$(nproc)"
echo "Built $(pwd)/ffmpeg.exe"
