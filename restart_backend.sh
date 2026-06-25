#!/bin/bash
echo "Killing old python3 main.py processes..."
pkill -f 'python3 main.py' || true
sleep 1

echo "Killing tmux session if exists..."
tmux kill-session -t backend || true
sleep 1

echo "Starting backend in tmux session..."
cd /home/dk-gpu-ubuntu/voice_agent/backend
tmux new-session -d -s backend '/home/dk-gpu-ubuntu/voice_agent/venv/bin/python3 main.py'

echo "Backend started! Waiting 3 seconds to check port..."
sleep 3
sudo netstat -tlnp | grep 8000 || true
echo "Restart complete."
