#!/usr/bin/env bash
# LiveKit Server PoC 驗證指令碼；
# 用法： bash verify.sh
set -e

API_KEY="${LIVEKIT_API_KEY:-devkey}"
API_SECRET="${LIVEKIT_API_SECRET:-secret-poc-key-min-32-chars-required-here}"
HOST="${LIVEKIT_HOST:-localhost:7880}"
ROOM="${LIVEKIT_ROOM:-poc-room}"

ok()   { printf "[OK]   %s\n" "$1"; }
fail() { printf "[FAIL] %s\n" "$1"; exit 1; }

echo "==> 1/5 等待 HTTP 端點就緒 (http://${HOST}/)"
for i in $(seq 1 20); do
  code=$(curl -s -o /dev/null -w "%{http_code}" "http://${HOST}/" || echo "000")
  [ "$code" = "200" ] && { ok "HTTP 200"; break; }
  [ $i -eq 20 ] && fail "20 秒內未就緒 (last code=${code})"
  sleep 1
done

echo "==> 2/5 簽發管理 + 客戶端許可權 Token"
TOKEN=$(API_KEY="$API_KEY" API_SECRET="$API_SECRET" ROOM="$ROOM" python3 - <<'PY'
import json, time, hmac, hashlib, base64, os
def b64u(b): return base64.urlsafe_b64encode(b).rstrip(b'=').decode()
header  = b64u(json.dumps({"alg":"HS256","typ":"JWT"}, separators=(',',':')).encode())
payload = b64u(json.dumps({
    "iss": os.environ["API_KEY"],
    "sub": "poc-tester",
    "name": "PoC Tester",
    "video": {
        "roomJoin": True, "room": os.environ["ROOM"],
        "canPublish": True, "canSubscribe": True, "canPublishData": True,
        "roomCreate": True, "roomList": True, "roomAdmin": True
    },
    "exp": int(time.time()) + 3600,
    "nbf": int(time.time())
}, separators=(',',':')).encode())
sig = b64u(hmac.new(os.environ["API_SECRET"].encode(),
                    f"{header}.{payload}".encode(),
                    hashlib.sha256).digest())
print(f"{header}.{payload}.{sig}")
PY
)
[ -n "$TOKEN" ] || fail "Token 生成失敗"
ok "Token 已生成 (${#TOKEN} chars)"

echo "==> 3/5 建立房間 ${ROOM} (CreateRoom RPC)"
create_resp=$(curl -s -X POST "http://${HOST}/twirp/livekit.RoomService/CreateRoom" \
    -H "Authorization: Bearer ${TOKEN}" \
    -H "Content-Type: application/json" \
    -d "{\"name\":\"${ROOM}\",\"empty_timeout\":300,\"max_participants\":10}")
echo "    響應: $create_resp"
echo "$create_resp" | jq -e '.sid' >/dev/null 2>&1 \
    && ok "房間已建立" \
    || fail "CreateRoom 失敗"

echo "==> 4/5 列出房間 (ListRooms RPC)"
list_resp=$(curl -s -X POST "http://${HOST}/twirp/livekit.RoomService/ListRooms" \
    -H "Authorization: Bearer ${TOKEN}" \
    -H "Content-Type: application/json" \
    -d '{}')
room_count=$(echo "$list_resp" | jq '.rooms | length' 2>/dev/null || echo "0")
ok "目前房間數: ${room_count}"
echo "$list_resp" | jq '.'

echo "==> 5/5 刪除房間 (DeleteRoom RPC) —— 清理"
del_resp=$(curl -s -X POST "http://${HOST}/twirp/livekit.RoomService/DeleteRoom" \
    -H "Authorization: Bearer ${TOKEN}" \
    -H "Content-Type: application/json" \
    -d "{\"room\":\"${ROOM}\"}")
ok "刪除響應: $del_resp"

# 重新籤一個僅 client 許可權的 token；用於瀏覽器進會
CLIENT_TOKEN=$(API_KEY="$API_KEY" API_SECRET="$API_SECRET" ROOM="$ROOM" python3 - <<'PY'
import json, time, hmac, hashlib, base64, os
def b64u(b): return base64.urlsafe_b64encode(b).rstrip(b'=').decode()
header  = b64u(json.dumps({"alg":"HS256","typ":"JWT"}, separators=(',',':')).encode())
payload = b64u(json.dumps({
    "iss": os.environ["API_KEY"],
    "sub": "browser-tester",
    "name": "Browser",
    "video": {
        "roomJoin": True, "room": os.environ["ROOM"],
        "canPublish": True, "canSubscribe": True, "canPublishData": True
    },
    "exp": int(time.time()) + 7200
}, separators=(',',':')).encode())
sig = b64u(hmac.new(os.environ["API_SECRET"].encode(),
                    f"{header}.{payload}".encode(),
                    hashlib.sha256).digest())
print(f"{header}.{payload}.{sig}")
PY
)

echo ""
echo "============================================================"
echo "  LiveKit Server 驗證透過"
echo "============================================================"
echo "  瀏覽器測試 (開兩個視窗能互通)："
echo "    https://meet.livekit.io/?liveKitUrl=ws%3A%2F%2F${HOST}&token=${CLIENT_TOKEN}"
echo ""
echo "  停止服務："
echo "    docker compose -f tools/livekit-poc/docker-compose.yml down"
echo "============================================================"
