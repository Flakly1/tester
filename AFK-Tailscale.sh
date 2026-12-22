#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
umask 077
[[ $(uname -m) == aarch64 && -n ${PREFIX:-} ]] || { echo 'Requires ARM64 Termux.'; exit 1; }
app="$HOME/.afk-nexus-android"
dir="$HOME/.afk-ts"
socket="$dir/t.sock"
[[ -x "$app/control" && -f "$app/data/nexus.sqlite" ]] || { echo 'Finish local AFK Nexus setup first.'; exit 1; }
"$app/control" health
grep -qx 'export NEXUS_HOST=127.0.0.1' "$app/config"
grep -qx 'export NEXUS_PORT=3000' "$app/config"
node --input-type=module - "$app/data/nexus.sqlite" <<'JS'
import {DatabaseSync} from 'node:sqlite'
const db=new DatabaseSync(process.argv[2],{readOnly:true})
const ready=db.prepare("SELECT 1 FROM users WHERE role='admin'").get()
db.close()
if(!ready) throw Error('Create the local administrator before sharing')
JS
mkdir -p "$dir/state"
cd "$dir"
if [[ -f pid ]] && kill -0 "$(cat pid)" 2>/dev/null; then echo 'Test already running.'; exit 1; fi
url=https://pkgs.tailscale.com/stable
file=$(curl -fsS "$url/?mode=json" | node -p 'JSON.parse(require("fs").readFileSync(0,"utf8")).Tarballs.arm64')
[[ "$file" =~ ^tailscale_[0-9.]+_arm64\.tgz$ ]] || { echo 'Unknown ARM64 package.'; exit 1; }
if [[ ! -x tailscale || ! -x tailscaled || ! -f version || $(cat version) != "$file" ]]; then
  echo 'Downloading the official Tailscale ARM64 build...'
  curl -fSL --retry 2 "$url/$file" -o download.tgz
  hash=$(curl -fsSL "$url/$file.sha256" | cut -c1-64)
  [[ $hash =~ ^[a-fA-F0-9]{64}$ ]]
  printf '%s  download.tgz\n' "$hash" | sha256sum -c -
  tar -xzf download.tgz --strip-components=1 "${file%.tgz}/tailscale" "${file%.tgz}/tailscaled"
  chmod 700 tailscale tailscaled
  printf '%s' "$file" > version
  rm -f download.tgz
fi
ts(){ "$dir/tailscale" --socket="$socket" "$@"; }
./tailscaled --tun=userspace-networking --socket="$socket" --statedir="$dir/state" --state="$dir/state/tailscaled.state" --port=0 >daemon.log 2>&1 &
daemon=$!
echo "$daemon" > pid
cleanup(){ kill "$daemon" 2>/dev/null || true; wait "$daemon" 2>/dev/null || true; rm -f pid; }
trap cleanup EXIT
trap 'exit 0' INT TERM HUP
ready=no
for i in {1..20}; do
  sleep 1
  kill -0 "$daemon" 2>/dev/null || break
  if ts status --json 2>/dev/null | node -e 'const x=JSON.parse(require("fs").readFileSync(0,"utf8"));process.exit(x.BackendState?0:1)' 2>/dev/null; then ready=yes; break; fi
done
if [[ "$ready" != yes ]]; then
  echo 'Tailscale could not start. No dashboard was published.'
  if grep -Eqi 'permission denied|operation not permitted|netlinkrib' daemon.log; then echo 'Android denied a required operation.'; fi
  echo 'Private diagnostic log: ~/.afk-ts/daemon.log'
  exit 1
fi
echo 'Tailscale started. Use the private login link below if prompted.'
ts up --hostname=afk-a12 --accept-dns=false --accept-routes=false
read -rp 'Make your login page public via HTTPS? This may restart AFK Nexus once. Type YES: ' answer
[[ $answer == YES ]] || exit 0
if grep -qx 'export NEXUS_SECURE_COOKIES=0' "$app/config"; then
  sed -i 's/^export NEXUS_SECURE_COOKIES=0$/export NEXUS_SECURE_COOKIES=1/' "$app/config"
  "$app/control" restart
fi
grep -qx 'export NEXUS_SECURE_COOKIES=1' "$app/config"
for i in {1..30}; do
  if "$app/control" health >/dev/null 2>&1; then break; fi
  sleep 1
done
"$app/control" health
echo 'Leave this session running. Press Ctrl+C to stop sharing.'
ts funnel http://127.0.0.1:3000
