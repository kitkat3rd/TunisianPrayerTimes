# Qaloon voice contributions

This Cloudflare Worker stores contributed recordings in the `qaloon-contributions` R2 bucket.

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/contribute` | Upload a WAV recording and verse metadata |
| GET | `/api/contribute/stats` | Read contribution totals |
| GET | `/api/contribute/list` | List recordings and their metadata |
| GET | `/api/contribute/download?key=...` | Download a recording |

Run `npm ci` in this directory before using `npm run dev` or `npm run deploy`.
The Wrangler configuration keeps the existing Worker name so deployed clients can use the same URL.
