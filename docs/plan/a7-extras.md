# A7: Android extras, optional

Don't build any of these before Burak has picked them. Each is its own small pull request, and none needs the others or a change in the backend. In the order of what they bring:

| | What | How |
|---|---|---|
| 1 | **Translate from other apps.** Mark German text anywhere, "Zweisam ile çevir", and read it in Turkish. Sharing a text to Zweisam does the same | `ACTION_PROCESS_TEXT` and `ACTION_SEND` for `text/plain`, page `a7/shared`, `translate:run` with `direction = "check"`. Up to 16,000 characters. Nothing is stored |
| 2 | **New version.** A line in the conversation when there is a newer APK | Once a day `https://api.github.com/repos/HyperGrapher/zweisam-android/releases/latest`, compare versions, open the page in the browser. `a7/update` |
| 3 | **Waiting messages go out by themselves**, also when the app is closed | WorkManager with a network condition, one worker that empties the outbox |
| 4 | **Speak from the notification shade.** A tile that opens the app with the recording running | `TileService`, available since Android 7 |
| 5 | **Keep recording with the screen off** | A foreground service for the microphone. It needs a visible notification |

Not worth it here: a home-screen widget, replies inside the notification (the text has to be translated and checked first), and the Play Store.
