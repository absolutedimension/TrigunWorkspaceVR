"""
Voice Agent API — FastAPI Backend
===================================
REST endpoints for room management + WebSocket for real-time voice streaming.
Supports multiple concurrent users in separate rooms.
"""

import json
import uuid
import asyncio
import sys
from contextlib import asynccontextmanager

from fastapi import FastAPI, WebSocket, WebSocketDisconnect, HTTPException, UploadFile, File, Form, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
from fastapi.responses import FileResponse, StreamingResponse
import io
from pydantic import BaseModel

from config import get_settings
from room_manager import room_manager

settings = get_settings()


# ─── Lifespan ────────────────────────────────────────
@asynccontextmanager
async def lifespan(app: FastAPI):
    print(f"""
╔══════════════════════════════════════════════════════╗
║         Voice Agent API — Multi-Room Server          ║
║                                                      ║
║  API:     http://{settings.app_host}:{settings.app_port}                        ║
║  Docs:    http://{settings.app_host}:{settings.app_port}/docs                   ║
║                                                      ║
║  STT:     {settings.stt_base_url:<40s}  ║
║  LLM:     {settings.llm_base_url:<40s}  ║
║  TTS:     {settings.tts_base_url:<40s}  ║
╚══════════════════════════════════════════════════════╝
    """)
    yield
    print("Shutting down...")


app = FastAPI(
    title=settings.app_name,
    version="1.0.0",
    lifespan=lifespan,
)

# CORS
app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.cors_origins,
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


# ─── Pydantic Models ────────────────────────────────
class CreateRoomRequest(BaseModel):
    name: str = "Voice Agent Room"
    room_id: str = None
    system_prompt: str = None


class RoomResponse(BaseModel):
    room_id: str
    name: str
    created_at: float
    user_count: int
    max_users: int
    users: list[dict] = []


# ─── REST Endpoints ─────────────────────────────────
@app.get("/api/health")
async def health():
    """Health check."""
    return {"status": "ok", "service": "voice-agent-api"}


@app.post("/api/rooms", response_model=RoomResponse)
async def create_room(req: CreateRoomRequest):
    """Create a new voice agent room."""
    try:
        room = await room_manager.create_room(name=req.name, room_id=req.room_id, system_prompt=req.system_prompt)
        return room.to_dict()
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))


@app.get("/api/rooms")
async def list_rooms():
    """List all active rooms."""
    rooms = await room_manager.list_rooms()
    return {"rooms": rooms, "count": len(rooms)}


@app.get("/api/rooms/{room_id}", response_model=RoomResponse)
async def get_room(room_id: str):
    """Get room details."""
    room = await room_manager.get_room(room_id)
    if not room:
        raise HTTPException(status_code=404, detail="Room not found")
    return room.to_dict()


@app.delete("/api/rooms/{room_id}")
async def delete_room(room_id: str):
    """Delete a room and disconnect all users."""
    deleted = await room_manager.delete_room(room_id)
    if not deleted:
        raise HTTPException(status_code=404, detail="Room not found")
    return {"status": "deleted", "room_id": room_id}


# ─── Offline Video Endpoints ────────────────────────
import aiohttp
import base64
import os

@app.post("/api/offline/generate")
async def generate_offline_video(
    text: str = Form(...),
    voice: str = Form(...),
    image: UploadFile = File(None)
):
    """Orchestrate TTS and Avatar video generation for offline files."""
    try:
        # 1. Generate Audio via Kokoro
        async with aiohttp.ClientSession() as session:
            payload = {
                "model": "kokoro",
                "input": text,
                "voice": voice,
                "response_format": "wav",
                "speed": 1.0,
            }
            async with session.post(
                f"{settings.tts_base_url}/v1/audio/speech",
                json=payload, timeout=aiohttp.ClientTimeout(total=120)
            ) as resp:
                if resp.status != 200:
                    err = await resp.text()
                    raise HTTPException(500, f"TTS Failed: {err}")
                audio_bytes = await resp.read()
                
        # 2. Prepare Avatar Server Request
        audio_b64 = base64.b64encode(audio_bytes).decode()
        image_b64 = None
        if image:
            img_bytes = await image.read()
            image_b64 = base64.b64encode(img_bytes).decode()
            
        # 3. Request GPU Video Generation
        avatar_payload = {
            "audio_b64": audio_b64,
            "image_b64": image_b64
        }
        
        async with aiohttp.ClientSession() as session:
            async with session.post(
                f"{settings.avatar_server_url}/api/generate-offline-video",
                json=avatar_payload, timeout=aiohttp.ClientTimeout(total=600)  # 10 min timeout
            ) as resp:
                if resp.status != 200:
                    err = await resp.text()
                    raise HTTPException(500, f"Avatar Server Failed: {err}")
                result = await resp.json()
                video_b64 = result.get("video_b64")
                if not video_b64:
                    raise HTTPException(500, "No video returned from avatar server")
                    
        # 4. Save MP4 locally
        videos_dir = os.path.join(os.path.dirname(__file__), "static", "assets", "videos")
        os.makedirs(videos_dir, exist_ok=True)
        
        vid_id = uuid.uuid4().hex
        filename = f"video_{vid_id}.mp4"
        filepath = os.path.join(videos_dir, filename)
        
        with open(filepath, "wb") as f:
            f.write(base64.b64decode(video_b64))
            
        return {
            "status": "success",
            "url": f"/assets/videos/{filename}",
            "filename": filename
        }
    except Exception as e:
        import traceback
        traceback.print_exc()
        raise HTTPException(status_code=500, detail=str(e))

@app.get("/api/offline/videos")
async def list_offline_videos():
    videos_dir = os.path.join(os.path.dirname(__file__), "static", "assets", "videos")
    if not os.path.exists(videos_dir):
        return {"videos": []}
        
    videos = []
    for file in os.listdir(videos_dir):
        if file.endswith(".mp4"):
            stat = os.stat(os.path.join(videos_dir, file))
            videos.append({
                "filename": file,
                "url": f"/assets/videos/{file}",
                "created_at": stat.st_mtime,
                "size_kb": round(stat.st_size / 1024, 2)
            })
            
    # Sort by newest first
    videos.sort(key=lambda x: x["created_at"], reverse=True)
    return {"videos": videos}

class TTSRequest(BaseModel):
    text: str

@app.post("/api/tts")
async def generate_tts(req: TTSRequest):
    """Direct Kokoro TTS Proxy endpoint for Android."""
    try:
        async with aiohttp.ClientSession() as session:
            payload = {
                "model": "kokoro",
                "input": req.text,
                "voice": settings.tts_voice,
                "response_format": "wav", 
                "speed": settings.tts_speed,
            }
            async with session.post(
                f"{settings.tts_base_url}/v1/audio/speech",
                json=payload, timeout=aiohttp.ClientTimeout(total=45)
            ) as resp:
                if resp.status != 200:
                    err = await resp.text()
                    raise HTTPException(500, f"TTS Failed: {err}")
                audio_bytes = await resp.read()
                return StreamingResponse(io.BytesIO(audio_bytes), media_type="application/octet-stream")
    except Exception as e:
        import traceback
        traceback.print_exc()
        raise HTTPException(status_code=500, detail=str(e))


@app.post("/api/chat/completions")
async def proxy_openclaw_chat(request: Request):
    """Proxy OpenAI chat requests to the internal OpenClaw Gateway."""
    try:
        headers = {
            "Authorization": request.headers.get("Authorization", ""),
            "Content-Type": "application/json"
        }
        body = await request.body()
        async with aiohttp.ClientSession() as session:
            async with session.post(
                "http://127.0.0.1:18791/v1/chat/completions",
                headers=headers,
                data=body,
                timeout=aiohttp.ClientTimeout(total=60)
            ) as resp:
                resp_bytes = await resp.read()
                from fastapi.responses import Response
                return Response(content=resp_bytes, status_code=resp.status, media_type="application/json")
    except Exception as e:
        import traceback
        traceback.print_exc()
        raise HTTPException(status_code=500, detail=str(e))

# ─── WebSocket Endpoint ─────────────────────────────
@app.websocket("/ws/{room_id}")
async def websocket_endpoint(websocket: WebSocket, room_id: str):
    """
    WebSocket connection for real-time voice chat.
    
    Protocol:
    - Client sends binary frames = raw PCM audio (16-bit, 16kHz, mono)
    - Client sends text frames = JSON control messages
    - Server sends text frames = JSON events (status, transcript, audio)
    
    Control messages from client:
      { "type": "join", "username": "Alice" }
      { "type": "reset" }
      { "type": "config", "vad_threshold": 0.02 }
    
    Events from server:
      { "type": "joined", "user_id": "...", "room": {...} }
      { "type": "status", "status": "listening|thinking|speaking|idle" }
      { "type": "transcript", "role": "user|assistant", "text": "..." }
      { "type": "audio", "data": "<base64 PCM>" }
      { "type": "audio_end" }
      { "type": "user_joined", "username": "...", "user_count": N }
      { "type": "user_left", "username": "...", "user_count": N }
      { "type": "error", "message": "..." }
    """
    await websocket.accept()

    # Check room exists
    room = await room_manager.get_room(room_id)
    if not room:
        await websocket.send_json({"type": "error", "message": "Room not found"})
        await websocket.close(4004, "Room not found")
        return

    user_id = str(uuid.uuid4())[:8]
    username = "Anonymous"
    connection = None

    try:
        # Wait for join message
        first_msg = await asyncio.wait_for(websocket.receive_text(), timeout=10)
        data = json.loads(first_msg)
        if data.get("type") == "join":
            username = data.get("username", "Anonymous")[:32]

        # Join the room
        connection = await room_manager.join_room(
            room_id, user_id, username, websocket
        )

        # Send join confirmation
        room = await room_manager.get_room(room_id)
        await websocket.send_json({
            "type": "joined",
            "user_id": user_id,
            "room": room.to_dict() if room else {},
        })

        print(f"[{room_id}] User {username} ({user_id}) joined")

        # Main message loop
        while True:
            message = await websocket.receive()

            if message.get("type") == "websocket.disconnect":
                break

            if "bytes" in message and message["bytes"]:
                # Binary = raw PCM audio
                result = await connection.agent.process_audio_chunk(
                    message["bytes"]
                )
                if result:
                    await _send_pipeline_result(websocket, result)

            elif "text" in message and message["text"]:
                # Text = JSON control
                try:
                    data = json.loads(message["text"])
                    await _handle_control_message(
                        data, connection, websocket
                    )
                except json.JSONDecodeError:
                    pass

    except WebSocketDisconnect:
        print(f"[{room_id}] User {username} ({user_id}) disconnected")
    except asyncio.TimeoutError:
        await websocket.send_json({
            "type": "error", "message": "Join timeout"
        })
        await websocket.close(4008, "Join timeout")
    except Exception as e:
        print(f"[{room_id}] WebSocket error: {e}", file=sys.stderr)
    finally:
        if connection:
            # Clean up avatar WebSocket and other resources
            if hasattr(connection.agent, 'cleanup'):
                await connection.agent.cleanup()
            await room_manager.leave_room(room_id, user_id)
            print(f"[{room_id}] User {username} ({user_id}) left")


async def _send_pipeline_result(ws: WebSocket, result: dict):
    """Send pipeline result back to the user."""
    msg_type = result.get("type")

    if msg_type == "status":
        await ws.send_json(result)

    elif msg_type == "pipeline_result":
        # Send user transcript
        if result.get("user_text"):
            await ws.send_json({
                "type": "transcript",
                "role": "user",
                "text": result["user_text"],
            })

        # Send thinking status
        await ws.send_json({"type": "status", "status": "thinking"})

        # Send assistant transcript
        if result.get("assistant_text"):
            await ws.send_json({
                "type": "transcript",
                "role": "assistant",
                "text": result["assistant_text"],
            })

        # Send audio chunks (and avatar frames if available)
        if result.get("audio_b64_chunks"):
            await ws.send_json({"type": "status", "status": "speaking"})
            agent = result.get("_agent")
            avatar_frames = agent._avatar_frames if agent else []

            for i, chunk in enumerate(result["audio_b64_chunks"]):
                msg = {"type": "audio", "data": chunk}
                # Attach avatar frame if available
                if i < len(avatar_frames) and avatar_frames[i]:
                    msg["avatar_frame"] = avatar_frames[i]
                await ws.send_json(msg)
            await ws.send_json({"type": "audio_end"})

        # Send error if any
        if result.get("error"):
            await ws.send_json({
                "type": "error", "message": result["error"]
            })

        # Back to idle
        await ws.send_json({"type": "status", "status": "idle"})


async def _handle_control_message(
    data: dict, connection, ws: WebSocket
):
    """Handle JSON control messages from client."""
    msg_type = data.get("type")

    if msg_type == "reset":
        connection.agent.reset()
        await ws.send_json({"type": "reset"})

    elif msg_type == "config":
        if "vad_threshold" in data:
            from config import get_settings
            # Per-agent config override (in-memory only)
            pass


# ─── Static files (serve built frontend) ────────────
import os
frontend_dist = os.path.join(os.path.dirname(__file__), "static")
if os.path.exists(frontend_dist):
    app.mount("/assets", StaticFiles(directory=os.path.join(frontend_dist, "assets")), name="assets")

    @app.get("/{full_path:path}")
    async def serve_frontend(full_path: str):
        """Serve React SPA — all non-API routes go to index.html."""
        file_path = os.path.join(frontend_dist, full_path)
        if os.path.isfile(file_path):
            return FileResponse(file_path)
        return FileResponse(os.path.join(frontend_dist, "index.html"))


# ─── Run ─────────────────────────────────────────────
if __name__ == "__main__":
    import uvicorn
    uvicorn.run(
        "main:app",
        host=settings.app_host,
        port=settings.app_port,
        reload=settings.debug,
        log_level="info",
        ssl_keyfile="/home/dk-gpu-ubuntu/voice_agent/ssl_key.pem",
        ssl_certfile="/home/dk-gpu-ubuntu/voice_agent/ssl_cert.pem"
    )
