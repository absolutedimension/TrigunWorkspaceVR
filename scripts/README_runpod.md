# RunPod 2D-to-3D Conversion Workflow

This guide details how to use the provided scripts to convert 2D meditation animations into 3D/Spatial videos for the Meta Quest app.

## Prerequisites
- A **RunPod** GPU instance (Torch-ready, e.g., RunPod PyTorch Template with CUDA 11/12).
- Recommended GPU: NVIDIA A100 or A6000 (Video inference is heavy).
- `git`, `ffmpeg`, `yt-dlp`.

## Step 1: Upload Scripts & Setup
1. SSH into your RunPod instance or open the Jupyter Terminal.
2. Clone this repo or copy the `scripts/` folder.
3. Install dependencies:
   ```bash
   pip install opencv-python transformers torch torchvision torchaudio tqdm yt-dlp
   apt-get update && apt-get install -y ffmpeg
   ```

## Step 2: Download & Split Video
Run the shell script to fetch the source video and split it into tracks.
```bash
chmod +x download_meditation.sh
./download_meditation.sh
```
*This will create a `meditation_tracks` directory with 6 `.mp4` files.*

## Step 3: Convert to 3D (RGBD Top-Bottom)
Run the Python conversion script. This script uses **Depth Anything V2** to generate a depth map for each frame.
The output format is **Top-Bottom**:
- **Top Half**: Original RGB Video
- **Bottom Half**: Grayscale Depth Map

This format allows us to use a custom shader in the Meta Spatial app to render the 3D effect (displacement) or use a standard VR player that supports Depth maps.

```bash
python convert_to_3d.py
```
*Outputs will be saved in `meditation_3d_sbs`.*

## Step 4: Transfer to Device/App
1. ZIP the output folder: `zip -r meditation_3d.zip meditation_3d_sbs`
2. Download the zip from RunPod.
3. Place these files in your Android Asset folder or host them on a cloud bucket for streaming.
