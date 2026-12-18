# Ancient Uyghur Keyboard for Android

A 100% offline **native Android System Keyboard (IME)** and **embedded offline Web Keyboard / PWA** for Classical/Ancient Uyghur, ported with full desktop v1.2.1 mapping parity from [`ozgur05/AncientUyghurKeyboard`](https://github.com/ozgur05/AncientUyghurKeyboard) and bundled with the authentic **`QochoOldUyghur-Regular v1.002`** font from [`ozgur05/QochoOldUyghur-regular`](https://github.com/ozgur05/QochoOldUyghur-regular).

## Download APK

Download the latest installable `.apk` directly from the **[Releases](../../releases/latest)** page (built and published automatically via GitHub Actions on every push to `main`).

## Features

- **Native Android Input Method Editor (`InputMethodService`)**: Works system-wide in Google Chrome, messaging apps, notes, and documents without root.
- **Desktop v1.2.1 Mapping Parity**: Bundles verbatim `old_uyghur.json` (Phonetic Complete) and `old_uyghur_qwerty.json` (QWERTY Complete), including all 32 Qocho codepoints, dead keys, Compose sequences, NFC canonical mark ordering, and surrogate-pair safe deletion.
- **Authentic Bundled Font**: Includes `QochoOldUyghur-Regular v1.002` (`25,768` bytes, `109` glyphs, `145u` Müller 1908 word spacing) plus optional `NotoSerifOldUyghur-Regular`.
- **Horizontal RTL & Vertical Manuscript Preview**: Native RTL typing with traditional top-to-bottom Qocho vertical manuscript column preview.
- **Offline Web Editor & PWA**: Bundled locally with Service Worker caching, Undo/Redo, font switcher, and clipboard support—zero `INTERNET` permission declared.
- **Standalone HTML Text Editor**: Included at [`web/old_uyghur_text_editor.html`](web/old_uyghur_text_editor.html) (and accessible inside the app's **Web Editor** tab) with Light/Sepia/Dark themes, horizontal/vertical modes, saved notes archive, `.txt`/JSON backup, and high-DPI PNG export.

See [`docs/ANDROID_GUIDE_AND_MAPPINGS.md`](docs/ANDROID_GUIDE_AND_MAPPINGS.md) for the complete character mapping table and setup guide.
