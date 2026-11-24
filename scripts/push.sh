#!/data/data/com.termux/files/usr/bin/bash
# Use: bash scripts/push.sh "commit message"
# Pehli baar: git remote add origin https://<TOKEN>@github.com/<USER>/jarvis.git
set -e
git add -A
git commit -m "${1:-update}" || true
git push -u origin main
echo "Push ho gaya. GitHub > Actions tab mein build dekho."
