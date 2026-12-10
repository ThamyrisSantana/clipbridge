# ClipBridge protocol (v1)

The PC is the server, the phone is the client. Both run on the same local network; nothing
goes through the internet.

## Pairing

The PC shows a QR code that encodes a pairing URI:

```
clipbridge://pair?v=1&id=<deviceId>&name=<pcName>&port=<port>&fp=<fingerprint>&token=<token>&hosts=<ip1,ip2>
```

| Parameter | Meaning |
|-----------|---------|
| `v`       | Protocol version. Always `1`. |
| `id`      | Stable random id of the PC (hex, 16 chars). Also the mDNS instance suffix. |
| `name`    | Display name of the PC. |
| `port`    | TCP port of the TLS WebSocket server. |
| `fp`      | SHA-256 of the PC's TLS certificate (DER), base64url without padding. |
| `token`   | Shared secret (32 random bytes, base64url). Stays the same until the user unpairs the phone on the PC, which rotates it. |
| `hosts`   | IPv4 addresses of the PC when the code was made; a fallback when mDNS fails. |

Scanning the code is the whole trust ceremony: the phone pins `fp` and keeps `token`.

## Discovery

The PC advertises the DNS-SD service `clipbridge-<id>._clipbridge._tcp.local` over mDNS.
The phone resolves that exact instance and then tries the `hosts` from the QR code.

## Transport

- `wss://<host>:<port>/v1/ws`
- TLS with the PC's self-signed certificate. The phone accepts it only if its SHA-256 equals `fp`;
  the host name is not checked, since the pin already identifies the PC.
- The phone sends `Authorization: Bearer <token>` in the upgrade request. A wrong token gets
  HTTP 401.
- One phone at a time: a new connection replaces the previous one.
- Both sides send WebSocket pings every 15 s.

## Messages

UTF-8 JSON text frames, with a `type` discriminator. Unknown types are ignored, so either side
can add types without breaking the other.

```json
{ "type": "hello", "name": "Pixel 8" }
{ "type": "clip",  "text": "copied text" }
```

| Type    | Direction    | Meaning |
|---------|--------------|---------|
| `hello` | phone → PC   | First message after connecting, names the phone. |
| `clip`  | both         | New clipboard text. At most 1 MiB of UTF-8. |

## Echo suppression

When a side receives a `clip` it writes the text to its own clipboard, which fires its own
"clipboard changed" event. Each side remembers the last text it synced (sent or received) and
never sends that same text back.
