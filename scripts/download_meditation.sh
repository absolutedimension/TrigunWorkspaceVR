#!/bin/bash

# Required: yt-dlp and ffmpeg
# Usage: ./download_meditation.sh

VIDEO_URL="https://www.youtube.com/watch?v=yussA9xsCzg"
OUTPUT_DIR="meditation_tracks"
FULL_VIDEO="full_meditation.mp4"

mkdir -p "$OUTPUT_DIR"

echo "Downloading full video in 1080p..."
# Fetch best video with height exactly 1080. 
# We don't force a re-download if it exists to save time, unless incomplete.
if [ ! -f "$OUTPUT_DIR/$FULL_VIDEO" ]; then
    yt-dlp -f 'bestvideo[height=1080]+bestaudio/best[height=1080]/best' --merge-output-format mp4 --output "$OUTPUT_DIR/$FULL_VIDEO" "$VIDEO_URL"
else
    echo "Video already exists, skipping download."
fi

echo "Splitting and Converting video into tracks (H.264 Hardware Accel)..."
# We re-encode to h264 using h264_videotoolbox for Mac hardware acceleration.
# This fixes the QuickTime playback issue (AV1 codec) while being much faster than software libx264.
# -b:v 6000k: Set bitrate to 6Mbps (good for 1080p)

# Track 1: Love is All (00:00 - 07:22)
ffmpeg -y -i "$OUTPUT_DIR/$FULL_VIDEO" -ss 00:00:00 -to 00:07:22 -c:v h264_videotoolbox -b:v 6000k -c:a copy "$OUTPUT_DIR/01_Love_is_All.mp4"

# Track 2: Internal is Eternal (07:22 - 14:04)
ffmpeg -y -i "$OUTPUT_DIR/$FULL_VIDEO" -ss 00:07:22 -to 00:14:04 -c:v h264_videotoolbox -b:v 6000k -c:a copy "$OUTPUT_DIR/02_Internal_is_Eternal.mp4"

# Track 3: Deeper Self (14:04 - 19:47)
ffmpeg -y -i "$OUTPUT_DIR/$FULL_VIDEO" -ss 00:14:04 -to 00:19:47 -c:v h264_videotoolbox -b:v 6000k -c:a copy "$OUTPUT_DIR/03_Deeper_Self.mp4"

# Track 4: Pure Awareness (19:47 - 28:45)
ffmpeg -y -i "$OUTPUT_DIR/$FULL_VIDEO" -ss 00:19:47 -to 00:28:45 -c:v h264_videotoolbox -b:v 6000k -c:a copy "$OUTPUT_DIR/04_Pure_Awareness.mp4"

# Track 5: I Am (28:45 - 37:13)
ffmpeg -y -i "$OUTPUT_DIR/$FULL_VIDEO" -ss 00:28:45 -to 00:37:13 -c:v h264_videotoolbox -b:v 6000k -c:a copy "$OUTPUT_DIR/05_I_Am.mp4"

# Track 6: Quiet the Mind (37:13 - END)
ffmpeg -y -i "$OUTPUT_DIR/$FULL_VIDEO" -ss 00:37:13 -c:v h264_videotoolbox -b:v 6000k -c:a copy "$OUTPUT_DIR/06_Quiet_the_Mind.mp4"

echo "Done! Tracks are in $OUTPUT_DIR"
