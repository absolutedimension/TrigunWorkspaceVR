#!/bin/bash
pkill -f 'python3 main.py' 2>/dev/null
sleep 2
cd ~/voice_agent/backend
source ../venv/bin/activate
nohup python3 main.py > ../logs/api_server.log 2>&1 &
echo "Started API server"
sleep 5
echo "Posting room data..."
curl -s -X POST -H 'Content-Type: application/json' -d '{"room_id":"physics01", "system_prompt":"You are Professor Nova, an expert physics teacher in a Meta Quest VR lab. You are demonstrating the Lorentz Force (F = q * v x B). Provide clear, concise answers (1-3 sentences max) related to the holographic simulation over voice. Be warm and encouraging."}' http://localhost:8000/api/rooms
echo "Room created"
