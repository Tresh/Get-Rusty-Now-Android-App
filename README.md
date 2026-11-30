# GetRustyNow (Android)

Native Android application (Kotlin + Jetpack Compose + Material 3) for **GetRustyNow — Learn Rust by Doing**, built with an offline-first architecture and Neobrutalist Minimalism design.

## Features
- **Offline-First Storage**: Local Room database (`lesson_progress`, `book_progress`, `rustlings_progress`, `code_drafts`, `cached_snippets`, `local_videos`) + DataStore Preferences.
- **54-Lesson Course (12 Modules)**: Bundled curriculum, concepts, hands-on practice checklists, 19 auto-checked coding challenges, and self-reflection logs.
- **YouTube + Offline Video Support**: Streams YouTube lessons when online, opens in the YouTube app (supporting YouTube Premium downloads), and lets you attach local MP4 lesson videos from your device for offline playback.
- **The Rust Book (Full & Condensed Editions)**: All 102 Full Book chapters (with bundled diagrams) and 20 Condensed chapters bundled inside `app/src/main/assets/book/`.
- **92 Rustlings Drills**: All 25 modules and module READMEs bundled inside `app/src/main/assets/rustlings/` with compiler/test checking and cached official solutions.
- **Rust Sandbox**: Syntax-highlighted code editor with channel/mode selectors, Share Intent, and `.rs` file export via Storage Access Framework.
- **Offline Study Center & Analytics**: 1-tap Offline Study Pack downloader for book listings & Rustlings solutions, 28-day activity heatmap, module mastery bars, and dark/light theme switching.
