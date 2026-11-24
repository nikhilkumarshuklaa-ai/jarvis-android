#!/data/data/com.termux/files/usr/bin/bash
# Termux mein ek baar chalao: bash scripts/setup_termux.sh
pkg update -y && pkg upgrade -y
pkg install -y git unzip nano
echo "Git name aur email set karo (apne GitHub wale):"
read -p "Name: " N; read -p "Email: " E
git config --global user.name "$N"
git config --global user.email "$E"
git config --global init.defaultBranch main
echo "Setup complete."
