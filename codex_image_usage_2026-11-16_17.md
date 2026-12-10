# Codex image-generation requests, 16–17 November 2026

Time zone: local time, Paris (CET, UTC+1).

## How this was measured

- All requests went through the Codex app-server (client name "mushaf_img_call", Codex 0.162.1), signed in with
  ChatGPT. The app-server logs show `"authMode": "chatgpt"` and `"planType": "promax"`. No API key was used.
- Each successful image request writes one result image. The table counts result images by the hour their file was
  last written. A request that failed, or a result that was written again later, is not counted. So these numbers
  are a lower limit.
- Total counted: 36,282 image results on 16–17 November.

## Image results per hour

| Hour (UTC+1) | Image results |
|---|---|
| 16 Nov 00:00 | 7 |
| 16 Nov 05:00 | 299 |
| 16 Nov 06:00 | 608 |
| 16 Nov 07:00 | 380 |
| 16 Nov 08:00 | 785 |
| 16 Nov 09:00 | 715 |
| 16 Nov 10:00 | 998 |
| 16 Nov 11:00 | 1,255 |
| 16 Nov 12:00 | 1,184 |
| 16 Nov 13:00 | 342 |
| 16 Nov 14:00 | 2 |
| 16 Nov 15:00 | 669 |
| 16 Nov 16:00 | 1,484 |
| 16 Nov 17:00 | 1,494 |
| 16 Nov 18:00 | 1,409 |
| 16 Nov 19:00 | 871 |
| 16 Nov 20:00 | 120 |
| 16 Nov 21:00 | 267 |
| 16 Nov 22:00 | 2,262 |
| 16 Nov 23:00 | 3,585 |
| 17 Nov 00:00 | 3,331 |
| 17 Nov 01:00 | 3,769 |
| 17 Nov 02:00 | 3,872 |
| 17 Nov 03:00 | 3,431 |
| 17 Nov 04:00 | 2,866 |
| 17 Nov 05:00 | 3 |
| 17 Nov 06:00 | 36 |
| 17 Nov 09:00 | 4 |
| 17 Nov 11:00 | 3 |
| 17 Nov 12:00 | 164 |
| 17 Nov 13:00 | 24 |
| 17 Nov 16:00 | 13 |
| 17 Nov 17:00 | 30 |

Busiest period: 16 Nov 22:00 to 17 Nov 05:00, about 23,000 images in 7 hours, with up to 100 requests at once.

## Other Codex use on 17 November (text, not images)

From about 20:00 to 23:00 (UTC+1), a few Codex sessions used the model gpt-6.2-astra. Some of them used the
"ultrafast" service tier.
