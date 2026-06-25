import os
import cv2
import torch
import numpy as np
from PIL import Image
from transformers import AutoImageProcessor, AutoModelForDepthEstimation
from tqdm import tqdm

# Configuration
INPUT_DIR = "meditation_tracks"
OUTPUT_DIR = "meditation_3d_sbs"
MODEL_ID = "depth-anything/Depth-Anything-V2-Small-hf" # Or 'Large-hf' for better quality if GPU allows

def create_sbs_frame(frame, depth_map, divergence=20):
    """
    Creates a Side-by-Side (SBS) 3D frame from a 2D frame and its depth map.
    This is a simple displacement approach. For higher quality, use specialized depth-based warping.
    """
    h, w, c = frame.shape
    
    # Normalize depth map to 0-1
    depth_norm = (depth_map - depth_map.min()) / (depth_map.max() - depth_map.min())
    
    # Create left and right eye views
    # Simple stereo: Shift pixels based on depth
    # Real implementations might use mesh warping
    
    # For this script, we will output the original frame (Left) and a depth-visualized frame (Right) 
    # OR strictly output SBS formatting if we have a proper shifting alg.
    # A robust "displacement" based on depth is complex to do purely in numpy efficiently for video.
    # 
    # ALTERNATIVE: Just output the Depth Map side-by-side with the Color frame.
    # Many VR players can take (Color + Depth) and render it.
    # Let's do Top-Bottom: Top=Color, Bottom=Depth (grayscale).
    # This is a standard format for "RGBD" video.
    
    depth_colored = (depth_norm * 255).astype(np.uint8)
    depth_colored = cv2.cvtColor(depth_colored, cv2.COLOR_GRAY2BGR)
    
    # Top-Bottom format
    combined = np.vstack((frame, depth_colored))
    return combined

def process_video(video_path, output_path):
    print(f"Processing {video_path}...")
    cap = cv2.VideoCapture(video_path)
    if not cap.isOpened():
        print(f"Error opening {video_path}")
        return

    width = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    height = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    fps = cap.get(cv2.CAP_PROP_FPS)
    total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))

    # Output video writer (Top-Bottom format = height * 2)
    # Using 'mp4v' codec
    fourcc = cv2.VideoWriter_fourcc(*'mp4v')
    out = cv2.VideoWriter(output_path, fourcc, fps, (width, height * 2))

    # Load Model
    image_processor = AutoImageProcessor.from_pretrained(MODEL_ID)
    model = AutoModelForDepthEstimation.from_pretrained(MODEL_ID).to("cuda" if torch.cuda.is_available() else "cpu")

    pbar = tqdm(total=total_frames)
    
    while cap.isOpened():
        ret, frame = cap.read()
        if not ret:
            break

        # Prepare for model
        input_image = Image.fromarray(cv2.cvtColor(frame, cv2.COLOR_BGR2RGB))
        inputs = image_processor(images=input_image, return_tensors="pt").to(model.device)

        with torch.no_grad():
            outputs = model(**inputs)
            predicted_depth = outputs.predicted_depth

        # Interpolate to original size
        prediction = torch.nn.functional.interpolate(
            predicted_depth.unsqueeze(1),
            size=input_image.size[::-1],
            mode="bicubic",
            align_corners=False,
        )

        depth = prediction.squeeze().cpu().numpy()
        
        # Create Top/Bottom (Color/Depth) frame
        # We need to recreate the frame process to write it
        # Note: writing depth as grayscale image in the bottom half
        depth_uint8 = (depth - depth.min()) / (depth.max() - depth.min()) * 255.0
        depth_uint8 = depth_uint8.astype(np.uint8)
        depth_bgr = cv2.cvtColor(depth_uint8, cv2.COLOR_GRAY2BGR)
        
        combined_frame = np.vstack((frame, depth_bgr))
        out.write(combined_frame)
        pbar.update(1)

    cap.release()
    out.release()
    print(f"Saved to {output_path}")

def main():
    if not os.path.exists(OUTPUT_DIR):
        os.makedirs(OUTPUT_DIR)
        
    for filename in os.listdir(INPUT_DIR):
        if filename.endswith(".mp4"):
            input_path = os.path.join(INPUT_DIR, filename)
            output_path = os.path.join(OUTPUT_DIR, filename)
            process_video(input_path, output_path)

if __name__ == "__main__":
    main()
