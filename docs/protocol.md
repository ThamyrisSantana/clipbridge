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

Text frames are UTF-8 JSON with a `type` discriminator. Unknown types are ignored, so either side
can add types without breaking the other.

```json
{ "type": "hello", "name": "Pixel 8" }
{ "type": "clip",  "text": "copied text" }
```

| Type    | Direction    | Meaning |
|---------|--------------|---------|
| `hello` | phone → PC   | First message after connecting, names the phone. |
| `clip`  | both         | New clipboard text. At most 1 MiB of UTF-8. |

A binary frame is a new clipboard image, in either direction: the bytes of a PNG or JPEG file, at
most 10 MiB (OkHttp, on the phone, queues at most 16 MiB). The format is told by the file signature;
binary frames in any other format are ignored. Senders keep PNG and JPEG as they are and re-encode
anything else.

## Echo suppression

When a side receives clipboard content it writes it to its own clipboard, which fires its own
"clipboard changed" event. Each side remembers a fingerprint of the last content it synced (sent
or received): the text itself, or the SHA-256 of the image bytes. It never sends content with that
fingerprint back. So that a received image reads back as the same bytes, the PC also stores them
under a private clipboard format, and the phone shares the file it saved.
