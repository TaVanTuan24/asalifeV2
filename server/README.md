# AsaLife chat server

Kotlin Ktor process (`:server`) for Sprint 7. It speaks REST only. There is no account auth, no SSE, and no server-side TTS.

Public routes, limited by client IP and `installId`:

- `GET /v1/health`
- `POST /v1/chat`
- `DELETE /v1/chat/history`

There is no `GET` for history. The contract is `docs/api/chat-v1.yaml`.

History is SQLite (Exposed + JDBC), keyed by `installId`. The model call is OpenAI-compatible and non-streaming (`stream: false`) at `{PROVIDER_BASE_URL}/chat/completions`.

## Environment

Copy `server/.env.example`. Never commit a real key.

| Name | Role |
|---|---|
| `PROVIDER_BASE_URL` | Default `https://api.inference.wandb.ai/v1` |
| `PROVIDER_MODEL` | Default `deepseek-ai/DeepSeek-V4.1-Flash` |
| `PROVIDER_API_KEY` | Bearer token. If empty, `ASALIFE_LLM_API_KEY` is used |
| `DATABASE_PATH` | SQLite file. Default `asalife-chat.db` |
| `PORT` | Default `8080` |
| `RATE_LIMIT_INSTALL_PER_DAY` | Default `500`. Abuse guard, not a spend cap |
| `RATE_LIMIT_IP_PER_DAY` | Default `2000` |

There is no token budget. A missing key still serves `/v1/health` and returns `503` from `/v1/chat` so the app can use its scripted replies.

The limit uses the TCP peer address. `X-Forwarded-For` is ignored.

## Run locally

From the repo root, with JDK 21:

```bash
set -a
source server/.env
set +a
./gradlew :server:run
```

Or build a start script and leave it up with nohup:

```bash
./gradlew :server:installDist
mkdir -p logs
set -a
source /opt/asalife/.env
set +a
nohup server/build/install/server/bin/server > logs/server.log 2>&1 &
```

The process listens on `0.0.0.0:$PORT`.

Check:

```bash
curl -sS http://127.0.0.1:8080/v1/health
```

## systemd

Example unit for the VPS (`ubuntu@16.178.123.60`, EC2 `ap-southeast-2`). This repo does not provision the instance.

```
[Unit]
Description=AsaLife chat
After=network.target

[Service]
User=asalife
WorkingDirectory=/opt/asalife
EnvironmentFile=/opt/asalife/.env
ExecStart=/opt/asalife/server/bin/server
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

Copy `server/build/install/server` to `/opt/asalife/server` after `installDist`. Keep `.env` out of git.

## Android debug URL

Debug `BuildConfig.CHAT_BACKEND_URL` defaults to `http://16.178.123.60:8080`.

A gitignored `local.properties` entry overrides that for the emulator:

```
asalife.chat.backendUrl=http://10.0.2.2:8080
```

`10.0.2.2` is the emulator alias of the host machine. Debug cleartext allows that host and `16.178.123.60`. Release sets the URL empty and blocks cleartext, so release builds stay on the scripted replies until an HTTPS URL exists.
