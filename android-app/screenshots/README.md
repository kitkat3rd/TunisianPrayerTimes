# Google Play screenshots

Each device group contains eight Arabic screenshots. The `phone` and `tablet-7inch` files are 1080 × 1920, and the `tablet` files are 2304 × 1296 for the 10-inch tablet section. The Play icon and feature graphic are in the parent directory.

| Upload order | Filename after the device prefix | Arabic alt text |
| --- | --- | --- |
| 1 | `main-screen.png` | مواقيت الصلاة في المدينة بتونس، مع موعد الصلاة القادمة. |
| 2 | `quran.png` | قراءة صفحة من المصحف مع خيارات الاستماع والبحث والمراجعة. |
| 3 | `onboarding-silence.png` | إعداد إسكات الهاتف حسب وقت الصلاة أو حسب الوقت وموقع المسجد. |
| 4 | `qibla.png` | بوصلة القبلة تعرض الاتجاه والمسافة إلى الكعبة. |
| 5 | `feature-wake-editor.png` | ضبط موعد منبه الفجر ودرجة إلحاحه. |
| 6 | `feature-timeline.png` | مخطط النهار والليل يبيّن مواقيت الصلاة وموضع الشمس. |
| 7 | `adhkar.png` | تبويب الأذكار اليومية. |
| 8 | `city-picker.png` | اختيار مدينة أو حيّ لضبط مواقيت الصلاة. |

## Recapture

Use a test device with the current app, the default light theme, and its normal Arabic text size. Set the sample location to the Medina in Tunis and finish the app's permission setup before capturing. For the Quran and Qibla, wait for the page and the direction to load.

`capture-screenshots.sh` can capture the silence offer, timetable, and Qibla in sequence. To capture a single image, open the relevant screen on the selected device and set `SCREENSHOT_SCENE` to the filename stem from the table. For example, from `android-app` in Bash run the following command.

```bash
PHONE_SERIAL=emulator-5554 CAPTURE_TABLET=0 SCREENSHOT_SCENE=quran ./capture-screenshots.sh
```

Use `capture-7inch.sh` for the 7-inch prefix. The script writes RGB PNGs and checks for visible permission review notices before saving.
