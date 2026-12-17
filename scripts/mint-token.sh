#!/usr/bin/env bash
# Mints a development HS256 access token for this service.
#
#   ./scripts/mint-token.sh tenant-a                       # all scopes
#   ./scripts/mint-token.sh tenant-a ledger:read           # read only
#
# The secret must match app.security.jwt.hmac-secret (the local profile has a well-known one).
set -euo pipefail

TENANT="${1:?usage: mint-token.sh <tenant-id> [scope ...]}"
shift || true

python3 - "$TENANT" "$@" <<'PY'
import base64, hashlib, hmac, json, os, sys, time

secret = os.environ.get("JWT_HMAC_SECRET", "local-development-only-secret-change-me-32-bytes")
tenant = sys.argv[1]
scopes = sys.argv[2:] or ["ledger:read", "ledger:write", "ledger:admin"]


def b64(raw: bytes) -> str:
    return base64.urlsafe_b64encode(raw).rstrip(b"=").decode()


now = int(time.time())
header = {"alg": "HS256", "typ": "JWT"}
claims = {
    "iss": "helios-identity",
    "sub": f"user@{tenant}",
    "tenant_id": tenant,
    "scope": " ".join(scopes),
    "iat": now,
    "exp": now + 3600,
}
signing_input = b64(json.dumps(header, separators=(",", ":")).encode()) + "." + \
                b64(json.dumps(claims, separators=(",", ":")).encode())
signature = b64(hmac.new(secret.encode(), signing_input.encode(), hashlib.sha256).digest())
print(signing_input + "." + signature)
PY
