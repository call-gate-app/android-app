# 📞 CallGate

[![Apache License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)

**Call Management API for Android™**

CallGate provides programmatic control of phone calls through a REST API, specifically designed for automation scenarios requiring basic call management without voice interaction.

> ⚠️ **No Audio Handling** - This app only manages call initiation/termination, **does NOT handle voice playback or recording**

- [📞 CallGate](#-callgate)
  - [🌟 Features](#-features)
  - [📦 Getting Started](#-getting-started)
    - [Prerequisites](#prerequisites)
    - [Installation](#installation)
  - [🚀 Core API Usage](#-core-api-usage)
    - [📞 Call Management](#-call-management)
      - [Start Call](#start-call)
      - [Execute USSD Code through Android](#execute-ussd-code-through-android)
      - [Execute USSD Code and Get the Reply](#execute-ussd-code-and-get-the-reply)
      - [End Active Call](#end-active-call)
  - [Configuration](#configuration)
    - [Application Configuration](#application-configuration)
    - [`requests.http` / REST Client](#requestshttp--rest-client)
    - [Release Build Signing](#release-build-signing)
  - [📡 Webhook System](#-webhook-system)
    - [Events](#events)
    - [Webhook Configuration](#webhook-configuration)
    - [Example Payload](#example-payload)
    - [SMSGate Compatibility](#smsgate-compatibility)
  - [🔒 Security Best Practices](#-security-best-practices)
  - [🛠️ Troubleshooting](#️-troubleshooting)
    - [CORS Error Resolution](#cors-error-resolution)
  - [🌐 Related Projects](#-related-projects)
  - [📌 Project Status](#-project-status)
  - [🗺️ Roadmap](#️-roadmap)
  - [🤝 Contributing](#-contributing)
  - [📜 License](#-license)

## 🌟 Features

- 📲 Call control via HTTP API
- 📞 USSD support + single-shot replies on Android 8.0+
- 📡 Real-time webhook notifications
- 🔒 Basic authentication protection
- 📶 Local server operation (no internet required)
- 🛠️ Simple JSON API structure

## 📦 Getting Started

### Prerequisites

- Android device with telephony support and a SIM card
- Network access to the device
- Android 8.0 or above for silent single-shot USSD replies
- Required phone permissions granted when starting the server

### Installation

1. [Download the latest APK](https://github.com/call-gate-app/android-app/releases/latest)
2. Install and launch the app
3. Tap "Offline" to start server → Status bar icon appears
4. **First Steps:**
    - Settings → Server… to view credentials
    - Change the randomly generated password to something secure, if necessary

## 🚀 Core API Usage

**Base URL:** `http://<device-ip>:8084/api/v1`

### 📞 Call Management

#### Start Call

```http
POST /calls
```

```bash
curl -X POST \
  -u "username:password" \
  -H "Content-Type: application/json" \
  -d '{"call": {"phoneNumber": "+1234567890"}}' \
  http://device-ip:8084/api/v1/calls
```

**Responses:**

- `200 OK`: Call intent handed to Android; call connection is not confirmed
- `400 Bad Request`: Malformed request
- `401 Unauthorized`: Invalid credentials
- `500 Internal Server Error`: Call intent could not be launched

#### Execute USSD Code through Android

To execute a USSD code, use the same `/calls` endpoint but provide the USSD code in the `phoneNumber` field, just like in the standard phone app.

```http
POST /calls
```

```bash
curl -X POST \
  -u "username:password" \
  -H "Content-Type: application/json" \
  -d '{"call": {"phoneNumber": "*123#"}}' \
  http://device-ip:8084/api/v1/calls
```

**Important Note:** This uses Android `ACTION_CALL` and does not return any USSD result. `200 OK` means the call intent was handed to Android, not that a code was sent, a call connected, or a reply was received. Whether Android or the carrier accepts a particular USSD-style `phoneNumber` is not checked by CallGate. Use `POST /ussd` for silent single-shot USSD with a verified format and a reply.

**Responses:**

- `200 OK`: Call intent handed to Android (no USSD result returned)
- `400 Bad Request`: Malformed request
- `401 Unauthorized`: Invalid credentials
- `500 Internal Server Error`: Call intent could not be launched

#### Execute USSD Code and Get the Reply

Requires Android 8.0 or above. Sends the code silently (no dialer screen) and returns the network's reply text. Write the code as-is; `#` needs no encoding in the JSON body.

```http
POST /ussd
```

```bash
curl -X POST \
  -u "username:password" \
  -H "Content-Type: application/json" \
  -d '{"code": "*123#"}' \
  http://device-ip:8084/api/v1/ussd
```

```json
{ "code": "*123#", "response": "Your balance is ..." }
```

Only single-shot codes are supported: if the network answers with a menu that expects further input, Android reports a failure. The request uses the default SIM.

**Responses:**

- `200 OK`: Reply received, see `response`
- `400 Bad Request`: Invalid USSD code format
- `401 Unauthorized`: Invalid credentials
- `500 Internal Server Error`: Call handling failed (e.g. missing CALL_PHONE permission)
- `501 Not Implemented`: Android version below 8.0
- `502 Bad Gateway`: Network or device rejected the request; `failureCode` examples include `-1` (failed), `-2` (service unavailable), and `-3` (not allowed)
- `504 Gateway Timeout`: No reply within 30 seconds; the code may still have been processed

#### End Active Call

```http
DELETE /calls
```

```bash
curl -X DELETE \
  -u "username:password" \
  http://device-ip:8084/api/v1/calls
```

**Responses**

- `204 No Content`: Call ended
- `404 Not Found`: No ringing or active call
- `500 Internal Server Error`: Termination failed

## Configuration

### Application Configuration

CallGate uses in-app settings; it does not read a root `.env` file. Settings marked restart-required take effect after restarting the server.

**Settings → Server…**

| Setting           | Purpose                          | Default / verified value                          |
| ----------------- | -------------------------------- | ------------------------------------------------- |
| `server.port`     | HTTP server port                 | `8084`                                            |
| `server.username` | HTTP Basic authentication name   | `call`                                            |
| `server.password` | HTTP Basic authentication secret | Randomly generated if unset; shown on Home screen |

The API base URL is `http://<device-ip>:8084/api/v1`; replace `8084` with `server.port` when changed. Credentials are also shown on the Home screen. Change the generated password to a strong secret if necessary.

**Settings → Webhooks** includes `webhooks.internet_required`, `webhooks.retry_count`, and `webhooks.signing_key`. Retry counts and signing keys are app settings, not `.env.example` entries.

### `requests.http` / REST Client

[`.env.example`](.env.example) is a secrets-free template. Copy its `CALLGATE__*` entries to a root `.env` for VS Code REST Client, then fill in real values. `.env` is gitignored; never commit real credentials. Adding entries to root `.env` alone does not configure Gradle.

| Variable             | Purpose                                                |
| -------------------- | ------------------------------------------------------ |
| `CALLGATE__BASE_URL` | Base URL for `requests.http`; includes `/api/v1`       |
| `CALLGATE__USERNAME` | HTTP Basic authentication username                     |
| `CALLGATE__PASSWORD` | HTTP Basic authentication password; secret placeholder |
| `CALLGATE__PHONE`    | Phone number for call tests                            |
| `CALLGATE__USSD`     | USSD code for dialer and single-shot tests             |

`CALLGATE__USSD` for `POST /ussd` must match `^[*#][0-9*#]*#$`. `POST /calls` uses Android `ACTION_CALL`, not the silent `POST /ussd` API. `CALLGATE__PHONE` is only needed for call samples. `CALLGATE__BASE_URL`, `CALLGATE__USERNAME`, and `CALLGATE__PASSWORD` are needed for authenticated API requests; `CALLGATE__PASSWORD` must contain the actual app password.

### Release Build Signing

Release builds require `app/keystore.jks`, which is gitignored. Export these environment variables in the shell or configure them in CI; `.env` inclusion alone does not load them into Gradle.

| Variable                 | Purpose                      |
| ------------------------ | ---------------------------- |
| `SIGNING_KEY_ALIAS`      | Release key alias            |
| `SIGNING_KEY_PASSWORD`   | Release key password; secret |
| `SIGNING_STORE_PASSWORD` | Keystore password; secret    |

```bash
export SIGNING_KEY_ALIAS=change-me
export SIGNING_KEY_PASSWORD=change-me
export SIGNING_STORE_PASSWORD=change-me
./gradlew assembleRelease
# or
./gradlew bundleRelease
```

Replace placeholders with real values only in your shell or secret store. Keep `SIGNING_KEY_PASSWORD`, `SIGNING_STORE_PASSWORD`, keystore contents, `.env`, and `local.properties` out of commits.

## 📡 Webhook System

### Events

| Event          | Description       |
| -------------- | ----------------- |
| `call:ringing` | Device is ringing |
| `call:started` | Call connected    |
| `call:ended`   | Call terminated   |

### Webhook Configuration

**Base URL:** `http://<device-ip>:8084/api/v1`

| Method | Endpoint         | Description               |
| ------ | ---------------- | ------------------------- |
| POST   | `/webhooks`      | Create or replace webhook |
| GET    | `/webhooks`      | Retrieve all webhooks     |
| DELETE | `/webhooks/{id}` | Delete a specific webhook |

```bash
# Register webhook
curl -X POST \
  -u "username:password" \
  -H "Content-Type: application/json" \
  -d '{"event":"call:started", "url":"https://your-server.com/webhook"}' \
  http://device-ip:8084/api/v1/webhooks

# Retrieve all webhooks
curl -X GET \
  -u "username:password" \
  http://device-ip:8084/api/v1/webhooks

# Delete a specific webhook
curl -X DELETE \
  -u "username:password" \
  http://device-ip:8084/api/v1/webhooks/123
```

**Requirements:**

- Receiver accessible from device
- Receiver URL starts with `https://`, or `http://127.0.0.1` for loopback-only HTTP
- Valid SSL certificate on receiver for remote HTTPS

Webhook bodies contain `id`, `webhookId`, `event`, `deviceId`, and `payload`. `id` is optional when registering: omit it to create with a generated id, or provide an existing `id` to replace that webhook.

### Example Payload

```json
{
  "deviceId": "0000000019c2d7bf00000195fe00ac0c",
  "event": "call:ringing",
  "id": "cKTqpr_Rrdgqzsv5ZyqWT",
  "payload": {
    "phoneNumber": "6505551212"
  },
  "webhookId": "hNMNzp4EYlwWsGxWiWcpD"
}
```

### SMSGate Compatibility

✅ Uses the same webhook request structure and signing mechanism as [SMSGate webhooks](https://docs.sms-gate.app/features/webhooks/)

- Requests include `X-Signature` and `X-Timestamp`.
- `X-Signature` is hexadecimal HMAC-SHA256 over `body + timestamp`, using the app's webhook signing key; `X-Timestamp` is Unix time in seconds.
- Verify the signature against the **raw request body** before parsing JSON.
- Both CallGate and SMSGate use exponential backoff; retry-count settings are app-specific.

## 🔒 Security Best Practices

- Rotate credentials regularly
- Restrict to trusted networks
- Consider encryption for remote access

## 🛠️ Troubleshooting

### CORS Error Resolution

- **Issue:** CORS errors occur when making API calls directly from a web browser.
- **Root Cause:** CORS is disallowed by design for security reasons.
- **Solution:** Proxy API requests through a backend server (the only supported resolution path).
- **Note:** Direct web browser access to the CallGate API is not supported; backend proxying is required for web-based integrations.

## 🌐 Related Projects

✅ **SMSGate** - Complete SMS Management Solution  
[https://sms-gate.app/](https://sms-gate.app/)

## 📌 Project Status

The app is currently in **active development** and **not ready for production use**.

**Version Warning**  
⚠️ API may change in minor versions during 0.x phase

## 🗺️ Roadmap

USSD requests can change state on the operator's side (subscriptions, transfers), so a timed-out request must not lead to a duplicate operation. Planned:

- [ ] Configurable USSD timeout: globally in the app settings and per request (e.g. `?timeout=30`)
- [ ] Asynchronous USSD requests: client-generated request ID, stored result, and a `GET` endpoint to check the status
- [ ] Webhook events for USSD results
- [ ] Combined mode: answer synchronously when the reply arrives within the timeout, otherwise switch to asynchronous and return `202 Accepted`

## 🤝 Contributing

We welcome contributions! Please:

1. Fork the repository
2. Create your feature branch (`git checkout -b feature/amazing-feature`)
3. Commit changes (`git commit -m 'Add amazing feature'`)
4. Push to branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

**Areas for Contribution:**

- Interactive USSD sessions - The app returns the reply to single-shot USSD codes, but cannot answer menus or prompts. If you're interested in implementing this feature, your contributions would be greatly appreciated!
- Anything from the [Roadmap](#️-roadmap)

## 📜 License

Distributed under the Apache 2.0 License. See [LICENSE](LICENSE) for details.
