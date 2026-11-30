#!/usr/bin/env bash
# Démarre l'appli sur un simulateur iPhone, vérifie qu'elle reste en vie et prend des captures.
set -euo pipefail
APP="$1"
OUT=captures
mkdir -p "$OUT"
DEVICE=$(xcrun simctl list devices available -j | python3 -c '
import json,sys
d=json.load(sys.stdin)["devices"]
c=[x for k,v in d.items() if "iOS" in k for x in v if x["name"].startswith("iPhone")]
print(c[-1]["udid"])')
echo "Simulateur : $DEVICE"
xcrun simctl boot "$DEVICE" || true
xcrun simctl bootstatus "$DEVICE" -b
xcrun simctl install "$DEVICE" "$APP"
xcrun simctl launch "$DEVICE" dev.kevin.kevcascade.natif
sleep 20
xcrun simctl io "$DEVICE" screenshot "$OUT/ios-titre.png"
if ! xcrun simctl spawn "$DEVICE" launchctl list | grep -q "dev.kevin.kevcascade.natif"; then
  echo "::error::L'appli iOS s'est arrêtée au démarrage"
  xcrun simctl spawn "$DEVICE" log show --last 2m --predicate 'process == "Mecanimo"' > "$OUT/journal.txt" || true
  exit 1
fi
echo "Appli iOS démarrée et en vie."
