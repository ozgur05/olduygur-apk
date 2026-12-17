# Ancient Uyghur Keyboard for Android (v1.0.0)

Native Android Input Method Editor (IME) and integrated offline PWA web editor for Classical/Ancient Uyghur, built with full desktop v1.2.1 mapping parity (`ozgur05/AncientUyghurKeyboard`) and the authentic `QochoOldUyghur-Regular v1.002` font (`ozgur05/QochoOldUyghur-regular`).

---

## 1. Authentic Font Integrity (`QochoOldUyghur-Regular v1.002`)

- **Source Release**: `QochoOldUyghur-Regular-v1.002.ttf` (latest stable release from `ozgur05/QochoOldUyghur-regular`)
- **File Size**: `25,768` bytes
- **SHA-256**: `ab004593f93dc41a275c18cfa09d2c29e97edd1f502abee708eee12c54fac232`
- **Glyph Inventory**: `109` glyphs, `1000` UPM, HarfBuzz `Ougr` OpenType RTL shaping (`init`, `medi`, `fina`, `rlig`, `liga`, `calt`, `mark`, `mkmk`)
- **Calibrated Inter-Word Spacing**: `U+0020` (`SPACE`) and `U+00A0` (`NO-BREAK SPACE`) = `145` font units (Müller 1908 *Uigurica [I]* parity)
- **Bundled Secondary Font**: `NotoSerifOldUyghur-Regular.ttf` (`77,940` bytes, SHA-256 `1c8743567bdfb936f325ff58630b60065f310e4dc8f0a0cd83f95f312fd261d4`) selectable in Settings & Web Editor
- **Offline Locations**:
  - Android Resources: `app/src/main/res/font/qocho_old_uyghur_regular.ttf`
  - Offline Web PWA: `app/src/main/assets/web/fonts/QochoOldUyghur-Regular.ttf`

---

## 2. Complete Desktop v1.2.1 Keyboard Mappings

Both verbatim desktop JSONC layouts are bundled unmodified in `app/src/main/assets/layouts/`:
- `old_uyghur.json` (**Old Uyghur Phonetic Complete**, v7)
- `old_uyghur_qwerty.json` (**Old Uyghur QWERTY Complete**, v4)

### Letters (`U+10F70` – `U+10F81`)

| Codepoint | Character Name | Phonetic Key | Shift / AltGr (Phonetic) | QWERTY Key | Mobile Long-Press Alternates |
|---|---|---|---|---|---|
| `U+10F70` | ALEPH | `A` | — | `Q` / `L` | `𐽰𐾄` (2↑), `𐽰𐾂` (1↑) |
| `U+10F71` | BETH | `V` / `W` | — | `W` / `Z` | — |
| `U+10F72` | GIMEL-HETH | `G` / `Q` | — | `E` / `X` | `𐽲𐾄` (q 2↑), `𐽲𐾂` (1↑), `𐽲𐾃` (1↓) |
| `U+10F73` | WAW | `O` / `U` | — | `R` / `C` | — |
| `U+10F74` | ZAYIN | `Z` | — | `T` / `V` | `𐽴𐾂` (ž 1↑), `𐽴𐾄` (2↑) |
| `U+10F75` | FINAL HETH | `H` | — | `Y` / `B` | — |
| `U+10F76` | YODH | `Y` / `I` / `E` | — | `U` / `N` | — |
| `U+10F77` | KAPH | `K` | — | `I` / `M` | `𐽷𐾁` (K+L lig), `𐽷𐽳` (K+O lig) |
| `U+10F78` | LAMEDH | `D` | — | `O` | — |
| `U+10F79` | MEM | `M` | AltGr: `U+10AF2` | `P` | `𐫲` (`U+10AF2`), `𐽹𐾁` (M+L lig) |
| `U+10F7A` | NUN | `N` | AltGr: `U+200C` (ZWNJ) | `A` | `ZWNJ`, `𐽺𐾂` (n 1↑) |
| `U+10F7B` | SAMEKH | `S` | Shift: `U+10F7F` (Shin) | `S` | `𐽿` (Shin), `𐽻𐾅` (2↓) |
| `U+10F7C` | PE | `P` / `B` / `F` | — | `D` | `𐽼𐾁` (P+L lig), `𐽼𐽳` (P+O lig) |
| `U+10F7D` | SADHE | `C` | — | `F` | — |
| `U+10F7E` | RESH | `R` | — | `G` | — |
| `U+10F7F` | SHIN | `X` / `Shift+S` | — | `H` | `𐽿𐾅` (2↓) |
| `U+10F80` | TAW | `T` | AltGr: `U+0640` (Tatweel) | `J` | `ـ` (Tatweel `U+0640`) |
| `U+10F81` | LESH | `L` | — | `K` | — |

### Combining Marks, Punctuation & Shaping Controls

| Codepoint | Name | Desktop Trigger | Mobile Access |
|---|---|---|---|
| `U+10F82` | COMBINING DOT ABOVE (CCC 230) | `[` or `,` | Top Quick Strip / `?123` |
| `U+10F83` | COMBINING DOT BELOW (CCC 220) | `]` | Top Quick Strip / `?123` |
| `U+10F84` | COMBINING TWO DOTS ABOVE (CCC 230) | `Shift+[`, `.`, or Dead `` ` `` | Top Quick Strip / `?123` / `Dead ↑` |
| `U+10F85` | COMBINING TWO DOTS BELOW (CCC 220) | `Shift+]` or Dead `~` | Top Quick Strip / `?123` / `Dead ↓` |
| `U+10F86` | PUNCTUATION BAR | `\` | Bottom-right Punct key / Quick Strip |
| `U+10F87` | PUNCTUATION TWO BARS | `Shift+\` or `'` | Long-press Punct / Quick Strip / `?123` |
| `U+10F88` | PUNCTUATION TWO DOTS | `;` | Long-press Punct / `?123` |
| `U+10F89` | PUNCTUATION FOUR DOTS | `J` or `Shift+;` | `J` key (Phonetic) / Long-press Punct / `?123` |
| `U+10AF2` | MANICHAEAN DOUBLE DOT WITHIN DOT | `AltGr+M`, `AltGr+;`, `AltGr+/ M M` | Long-press `M`, `AltGr+M`, or `?123` |
| `U+0640` | ARABIC TATWEEL (KASHIDA) | `AltGr+T`, `AltGr+\`, `AltGr+/ T` | Long-press `T`, `AltGr+T`, or `?123` |
| `U+200D` | ZERO WIDTH JOINER (ZWJ) | `AltGr+J`, `AltGr+=`, `AltGr+/ J` | Long-press `J`, `AltGr+J`, or `?123` |
| `U+200C` | ZERO WIDTH NON-JOINER (ZWNJ) | `AltGr+N`, `AltGr+-`, `AltGr+/ N` | Long-press `N`, `AltGr+N`, or `?123` |
| `U+25CC` | DOTTED CIRCLE | `AltGr+[`, `AltGr+/ ;` | `?123` panel |
| `U+00A0` | NO-BREAK SPACE (145u) | `AltGr+Space` | Long-press Space / `AltGr+Space` / `?123` |

---

## 3. Installation & Activation Instructions

1. Transfer `release/AncientUyghurKeyboard-Android-v1.0.0.apk` to your Android device (Android 7.0 / API 24 or newer).
2. Tap the APK file and allow installation from your browser/file manager.
3. Open **Ancient Uyghur** from your app drawer.
4. On the **Studio** tab, tap **Enable Keyboard** → toggle **Ancient Uyghur Keyboard** ON in Android System Settings.
5. Return to the app and tap **Switch Keyboard** → choose **Ancient Uyghur (Old Uyghur Phonetic Complete)** or **QWERTY Complete**.

## 4. Typing in Google Chrome & Other Apps

1. Open Google Chrome (or Notes, Messages, Docs) and tap any address bar, search box, or web text field.
2. Tap the system keyboard switcher icon or the **🌐** key on the keyboard to switch between **Ancient Uyghur** and your standard Android keyboard (e.g., Gboard).
3. Type directly in Unicode Old Uyghur (`U+10F70–U+10F89`). Note that third-party web pages render Old Uyghur glyphs using Android's system Old Uyghur fallback font unless the page embeds `QochoOldUyghur-Regular`; inside this app's **Studio** scratchpad and **Web Editor (PWA)**, the bundled `QochoOldUyghur-Regular v1.002` font renders every glyph, ligature, and calibrated word space natively offline.

## 5. Offline Guarantee & Known Environment Notes

- **Zero Network Permissions**: `AndroidManifest.xml` intentionally omits `android.permission.INTERNET`, and the embedded offline Web Editor enforces `WebSettings.blockNetworkLoads = true` via `WebViewAssetLoader`.
- **Verification Environment**: Automated JVM/Robolectric regression tests verify the complete typing engine, font binary integrity (`QochoOldUyghur-Regular v1.002`), and offline asset packaging. Live on-device interactive tests (installing on a physical Android phone and typing in Chrome with Wi-Fi/mobile data off) should be performed using the signed APK deliverable in `release/AncientUyghurKeyboard-Android-v1.0.0.apk`.
