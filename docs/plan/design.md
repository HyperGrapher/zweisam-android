# Design

The web app's look, not Android's default one. [android.html](../mockups/android.html) has the screens that differ, [web/](../mockups/web/) all others. Behaviour, wording and small things that no mockup shows: the web app's code.

## Ideas to keep

- **Colour says who speaks.** Burak is turquoise, Susi is tulip red, on both phones. Your own messages are solid, the other person's are pale.
- **Your language is always the large text**, in every bubble, and always whole. Only the other language starts short.
- **One dock.** Speaking, fixing, translating and sending all happen at the bottom of the conversation.
- **One main button per state**, in the person's colour.

## Tokens

`ZweisamTheme` holds them. Material 3 gives behaviour, touch and accessibility, but its colours, shapes and text styles are replaced completely. No dynamic colours.

| Token | Light | Dark |
|---|---|---|
| background | `#fbfcfd` | `#0f151b` |
| foreground | `#17202b` | `#edf2f6` |
| card | `#ffffff` | `#182029` |
| muted | `#eef2f5` | `#1f2933` |
| mutedForeground | `#54606d` | `#a5b2be` |
| border | `#dbe2e8` | `#2c3844` |
| destructive, destructiveTint | `#a92318`, `#fdeeec` | `#ff9c8f`, `#3a1c19` |
| warnTint, warnInk | `#fdf3dc`, `#6b4a00` | `#352a10`, `#f5d58c` |
| turquoise, pale | `#0b6e79`, `#dcf0f1` | `#5cc4ce`, `#143a40` |
| tulip, pale | `#bf3c2c`, `#fbe7e3` | `#ff8f7d`, `#4a231d` |
| onPrimary | `#ffffff` | `#0f151b` |

`primary`, `primaryTint` and `partnerTint` follow the signed-in person. Before that: turquoise if the phone is in Turkish, otherwise tulip.

- **Font:** Figtree from the Google Fonts repository (`ofl/figtree`, the variable file) with its licence. It has the Turkish letters. The web uses weights in between, such as 650. If they look wrong on Android 8, use the static files.
- **Sizes** in `sp`, the same numbers as in the web's CSS in `px`: body 16, message 16.5, translation in the preview 19, page title 18, sign-in title 28, nothing under 13. Everything has to hold up at 1.3 times the font size.
- **Corners** in `dp`: buttons 14, fields and cards 16, bubbles 18 with one of 5 towards the speaker, dock and sheets 22.
- **Touch:** at least 48 `dp`, main buttons 48, microphone 56.
- **Icons and logo:** the paths in the web app's `icons.tsx` and `logo.tsx`, as vectors. App icon from `public/icon.svg`, adaptive, with a one-colour layer.
- **Motion:** as in the web app's `styles.css`: the dock rises in 200 ms, new messages in 320, the logo's two bubbles take turns while translating. Only position and opacity. No motion except the bars while recording or writing down. All of it off when the phone's animations are off.

## The small screen

The S7 Edge shows 360 × 640, and its left and right edges are curved. Keep 14 at both sides. The web mockups are 720 high, so look at every screen again at 640, above all with the keyboard open: `a3/typing-keyboard`, `a3/editor-keyboard`, `a1/sign-in-keyboard`.

The dock may take 86% of the height at most. Then the text in it scrolls, and its buttons stay.

## What the web app changed after its mockups

- The logo is drawn anew. `android.html` has the right one.
- The password field has an eye. The sign-in page has a soft glow in both colours.
- Pictures beside the last message of a row, 32 wide, with the first letter in the person's colour until there is a photo. So bubbles keep 40 free at that side.
- The download is 34 MB for the three files here. The mockups say 31.
- When the download is finished, the panel offers "Konuş". Recording never starts by itself.
- While translating, the logo's bubbles take turns instead of a ring.
- "Vazgeç" clears the text and offers to undo it.
- When you read older messages and a new one arrives, a button "Yeni mesaj" leads to it.
- When an engine is used up, "Karşılaştır" is hidden, and so is "Başka türlü" if that engine is Gemma.
- "Geri al", "Yükleniyor" and other small texts: `zweisam-stt/docs/plan/progress.md` lists them all.

## Text

`Copy.kt` is the web app's `src/lib/copy.ts` in Kotlin, with the same names, both languages and the functions for Turkish endings. Carry over its tests. The signed-in person decides the language, not the phone. Only the app's name and the channel's name are Android resources.

Leave out the texts about installing. New ones, worded for this plan:

| Name | Turkish | German |
|---|---|---|
| `micAllow` | Telefonun ayarlarından mikrofona izin ver ya da yazarak devam et. | Erlaube das Mikrofon in den Handy-Einstellungen oder schreib einfach. |
| `openSettings` | Ayarları aç | Einstellungen öffnen |
| `recordingKept` | Son konuşman yarım kaldı | Deine letzte Aufnahme ist noch da |
| `recordingKeptText` | 2:10 uzunluğundaki kaydın telefonda duruyor. | Sie ist 2:10 lang und nur auf dem Handy. |
| `writeDown` | Yazıya dök | Aufschreiben |
| `unsentLost` | Bekleyen mesajlar silinecek | Wartende Nachrichten werden gelöscht |
| `look`, `light`, `dark`, `auto` | Görünüm, Açık, Koyu, Otomatik | Aussehen, Hell, Dunkel, Automatisch |
| `version` | Sürüm | Version |
| `crashed` | Zweisam geçen sefer kapandı | Zweisam wurde letztes Mal beendet |
| `crashedText` | Ayrıntıları kopyalayıp geliştiren ajana gönderebilirsin. İçinde mesaj yok. | Du kannst die Details kopieren und weitergeben. Es stehen keine Nachrichten darin. |
| `copyDetails`, `close` | Ayrıntıları kopyala, Kapat | Details kopieren, Schließen |
| `channel` | Yeni mesajlar | Neue Nachrichten |
| `shared` (A7) | Gelen metin | Geteilter Text |
| `translateWith` (A7) | Zweisam ile çevir | Mit Zweisam übersetzen |
| `reply` (A7) | Cevap yaz | Antworten |
| `newVersion`, `download` (A7) | Yeni sürüm var: 0.1.13, İndir | Neue Version: 0.1.13, Laden |

## Accessibility

Every icon button has a name. Bubbles and previews carry their language, so a screen reader pronounces them right. "Kopyalandı", "Gönderildi" and errors are announced. A bubble offers its menu as custom actions.
