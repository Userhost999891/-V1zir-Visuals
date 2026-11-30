ffmpeg for the video wallpapers of Aesthetic Visuals
====================================================

windows-x86_64/ffmpeg.exe is FFmpeg 7.1.5 (https://ffmpeg.org), unchanged, built as a small static program for 64-bit
Windows that only reads video files (MP4, MOV, MKV, WebM, AVI; H.264, HEVC, VP8, VP9, MPEG-4) and writes their frames
as raw pictures for the game. It is licensed under the GNU Lesser General Public License, version 2.1 or later
(LICENSE-ffmpeg-LGPL-2.1.txt); FFmpeg is a trademark of Fabrice Bellard, originator of the FFmpeg project.

Its source is FFmpeg's git tag n7.1.5 (commit 3a0867c2bfda4a4d4309ca1a8cbdc6175e67f587):
https://github.com/FFmpeg/FFmpeg/tree/n7.1.5, also at https://ffmpeg.org/releases/ffmpeg-7.1.5.tar.xz.
It was configured and built with tools/ffmpeg/build.sh of the Aesthetic Visuals repository, which holds the exact
configure flags; anyone can rebuild it from that source, or replace it with another ffmpeg: the mod runs it as a
separate program and does not link to it.
