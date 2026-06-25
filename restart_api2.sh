#!/bin/bash
pkill -9 -f 'python3 main.py' 2>/dev/null
sleep 2
cd ~/voice_agent/backend
source ../venv/bin/activate
mkdir -p ../logs
nohup python3 main.py > ../logs/api_server.log 2>&1 &
echo "Server restarted"
