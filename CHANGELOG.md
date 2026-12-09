# Changelog

## [Unreleased]

### New Features

- **Single-shot USSD replies** — Added `POST /api/v1/ussd`, which silently sends a single-shot USSD `code` and returns `{ "code": "...", "response": "..." }`. Requires Android 8.0+, `CALL_PHONE`, a valid USSD code, and a carrier/network reply; the default SIM is used. Codes that open an interactive menu are not supported.
  - **Request example:**
    ```bash
    curl -X POST \
      -u "username:password" \
      -H "Content-Type: application/json" \
      -d '{"code": "*123#"}' \
      http://device-ip:8084/api/v1/ussd
    ```
  - **Responses:** `200` returns the network reply; `400` rejects malformed/missing `code` or invalid USSD format; `401` rejects invalid credentials; `501` means Android version below 8.0; `502` means network/device rejection with `failureCode` `-1` or `-2`; `504` means no reply within 30 seconds. A timeout does not prove no operator-side effect.

## [0.2.1] - 2026-01-03

### Bug Fixes

- **Phone number permission** — Request `READ_PHONE_NUMBERS` on Android 8.0+ in addition to the existing phone permissions so phone-number reads can succeed when granted.

## [0.2.0] - 2025-04-21

### New Features

- **Connection details on Home** — Show local and public IP addresses with the server port, plus username and password credentials, with copy support.

## [0.1.0] - 2025-04-15

### New Features

- **Call webhooks** — Added authenticated `GET /api/v1/webhooks`, `POST /api/v1/webhooks`, and `DELETE /api/v1/webhooks/{id}` for `call:ringing`, `call:started`, and `call:ended`. `POST` creates a webhook with a generated `id` or replaces an existing `id`. Receiver URLs must use `https://`, or `http://127.0.0.1` for loopback-only HTTP. Events contain `id`, `webhookId`, `event`, `deviceId`, and `payload.phoneNumber`.
- **Retries and signing** — Retriable webhook delivery failures use exponential backoff and a configurable retry count. Sign requests with `X-Signature`, `X-Timestamp`, and HMAC-SHA256 over `body + timestamp`; the signing key is shown in **Settings → Webhooks**. Requests are compatible with SMSGate webhook request structure and signing.

## [0.0.2] - 2025-04-11

### Bug Fixes

- **End idle call** — `DELETE /api/v1/calls` returns `404 No ringing or active call` when neither a call is ringing nor active, instead of attempting termination.

## [0.0.1] - 2025-04-09

### New Features

- **Call management API** — Added basic authentication, `POST /api/v1/calls` to start a call, and `DELETE /api/v1/calls` to end a ringing or active call. `POST /api/v1/calls` accepts `{"call":{"phoneNumber":"..."}}`.
- **Random server password** — Generate an 8-character random server password on first run if none has been set.
- **App polish** — Refreshed app icons, theme, notification icons, and launcher assets.
