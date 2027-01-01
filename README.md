# Walker PKM — Personal Knowledge Manager (your second brain)

Voice notes with live dictation, Gemini transcription, on-device/cloud
summaries, and full-text search — plus a separate Calls section for
Walker Call Answer recordings with the same features and no importing.

## Features

- **Voice notes**: record in-app (pull down to record), with live
  SpeechRecognizer dictation while recording.
- **Transcribe**: Gemini cloud transcription returning title, transcript,
  summary and action items (model is editable; auto-detected defaults).
- **Summarize**: Gemini Nano on-device first, then Gemini cloud, then an
  extractive fallback — with the source labeled.
- **Search**: ranked full-text search (title, summary, actions,
  transcript) with snippets, date groups and filters.
- **Organize**: archive, trash (3-day retention, Undo), multi-select,
  swipe gestures, sync-free local storage.
- **Calls**: browse Walker Call Answer recordings with caller and
  Call Valet filter labels; tap to play, transcribe and summarize in a
  separate call detail — calls never mix into your notes.
- **Export**: Joplin (JEX) and Markdown ZIP via the share sheet.
- **Seasonal overlay**: gentle falling snow/petals/sun motes/leaves by
  season over the app background (Settings toggle).
- Suite-standard About (full-screen portrait, sibling-app links) and
  in-app GitHub updater; Shizuku Grant-all for the Walker suite.

Part of the Walker app suite (Climate, Capsule, FrigDroid, Call Valet,
Walker Call Answer). No accounts, ads or analytics; recordings stay on
the device except what you transcribe/export yourself.

## Building

Requires JDK 21 and the latest stable Android Studio.

```bash
./gradlew :app:assembleRelease
```
