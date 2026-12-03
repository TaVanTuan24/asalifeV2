# AsaLife chat server

Kotlin Ktor process (`:server`) for Sprint 7. It speaks REST only. There is no account auth, no SSE, and no server-side TTS.

## Deploy blocker

This process does not authenticate callers. A reachable port plus a real `PROVIDER_API_KEY` lets anyone who can open the port spend that key.

**Do not open port 8080 to `0.0.0.0/0` with a real LLM key.** That remains a deploy blocker until either the network is locked down or a later sprint adds auth. TLS is not in this sprint; plan it next.

The default bind is `127.0.0.1` (`BIND_HOST`). That is a breaking change from the first Sprint 7 note, which listened on `0.0.0.0`. Loopback is safe for a local process and for an SSH tunnel. Set `BIND_HOST=0.0.0.0` only when a firewall or security group already limits who can connect (a tester IP, or a private VPC). The process may still bind `0.0.0.0` for that locked-down case. It must not be the way the port is published to the internet.

Prefer one of these for P0:

- `BIND_HOST=127.0.0.1` and an SSH tunnel from the tester machine to port 8080.
- `BIND_HOST=0.0.0.0` with the EC2 security group restricted to the tester IP, not `0.0.0.0/0`.

Startup prints a warning when `BIND_HOST` is not loopback. The warning does not add auth.

When `BIND_HOST` is `127.0.0.1`, or when clients arrive through an SSH tunnel, every TCP peer is `127.0.0.1`. Those clients share one per-IP bucket. Do not trust `X-Forwarded-For` to tell them apart. Rely on the per-`installId` limit. Treat the IP bucket as best-effort only.

Public routes, limited by client IP and `installId`:

- `GET /v1/health`
- `POST /v1/chat`
- `POST /v1/chat/summarize`
- `DELETE /v1/chat/history` (kept for older app builds; always succeeds)

There is no `GET` for history. The contract is `docs/api/chat-v1.yaml`.

The server stores no chat history. The phone keeps the transcript, what Asa remembers and a summary, and sends the latest turns (`history`, at most 20 used), `memory` and `summary` with each chat. At start the server deletes any turns an older build stored. SQLite (Exposed + JDBC) now holds only rate buckets. The model call is OpenAI-compatible and non-streaming (`stream: false`) at `{PROVIDER_BASE_URL}/chat/completions`.

## Environment

Copy `server/.env.example`. Never commit a real key.

| Name | Role |
|---|---|
| `PROVIDER_BASE_URL` | Default `https://api.inference.wandb.ai/v1` |
| `PROVIDER_MODEL` | Default `deepseek-ai/DeepSeek-V4.1-Flash` |
| `PROVIDER_API_KEY` | Bearer token. If empty, `ASALIFE_LLM_API_KEY` is used |
| `DATABASE_PATH` | SQLite file. Default `asalife-chat.db` |
| `PORT` | Default `8080` |
| `BIND_HOST` | Default `127.0.0.1`. Set `0.0.0.0` only behind a firewall. See the deploy blocker above |
| `RATE_LIMIT_INSTALL_PER_DAY` | Default `500`. Abuse guard, not a spend cap |
| `RATE_LIMIT_IP_PER_DAY` | Default `2000` |
| `ASALIFE_LLM_MAX_TOKENS` | Max completion tokens sent as `max_tokens` on every provider call (chat, actions, summarize, schedule). Default `917504`. The WandB DeepSeek-V4.1-Flash context / documented max output is `1048576`, but a request with `max_tokens=1048576` is rejected (`HTTP 400 context_length`) because the prompt also counts toward that window. The default leaves a 128K-token reserve for the prompt. Values above that cap are clipped. |

There is no token budget. A missing key still serves `/v1/health` and returns `503` from `/v1/chat` so the app can use its scripted replies.

The limit uses the TCP peer address. `X-Forwarded-For` is ignored. On loopback or an SSH tunnel the peer is always `127.0.0.1`, so the per-IP bucket is shared. The per-`installId` limit is the one that still separates clients. The IP bucket is best-effort only.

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

The process listens on `$BIND_HOST:$PORT`. With the default, that is `127.0.0.1:8080` only.

`POST /v1/chat` and `DELETE /v1/chat/history` reject a body larger than 64 KiB with `413` before the JSON is parsed. A missing `Content-Length` is still capped at 64 KiB. The provider call sends `max_tokens` from `ASALIFE_LLM_MAX_TOKENS` (default `917504`) for chat, action, summary, and schedule requests. If the provider returns `finish_reason=length`, the process logs a warning that the reply may have been cut off.

A chat request that lists `alarms` or `schedule` lets Asa offer one change to what it listed (an alarm, or a weekly block: add, edit, delete, or skip one date). The model appends an `<asa-action>` block; the server checks it (known ref, valid time and days, no extra fields), removes it from the text and returns it as `action`. The app saves nothing until the user taps Lưu on the card.

A chat request with `memory` (even empty) lets Asa remember lasting facts. The model may append `<asa-memory>[...]</asa-memory>` with up to 3 changes (`add` kind+text, `update` ref+text, `remove` ref); the server checks each one alone, removes the block from the text and returns the valid ones as `memory`. The phone saves them at once and shows a note with Bỏ. Memories and the summary reach the model inside a system turn marked as data, not instructions.

`POST /v1/chat/summarize` takes the old summary, up to 40 turns and the memory list, and returns a new summary (at most 1500 chars) plus up to 5 memory changes. It shares the chat rate limits and stores nothing.

Check:

```bash
curl -sS http://127.0.0.1:8080/v1/health
```

## systemd

Example unit for the VPS (`ubuntu@16.178.123.60`, EC2 `ap-southeast-2`). This repo does not provision the instance or its security group. Leave `BIND_HOST` at `127.0.0.1` and tunnel in, or set `BIND_HOST=0.0.0.0` in `/opt/asalife/.env` only after the security group allows a tester IP and not the whole internet.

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
