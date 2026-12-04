# Video Studio Pro (Android)

Native Android application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Firebase AI Logic**, **Room**, and **MediaCodec / MediaMuxer**.

## Features

- **Home & Live Notices**: Breaking-news marquee ticker from bundled notice files (`বিজ্ঞপ্তি.txt`, `বিজ্ঞপ্তি-2.txt`), animated motion hero banner, image slider (`Slider_01.png`–`Slider_03.png`), quick stats, and studio shortcuts.
- **Slideshow Studio**: Extract up to 300 frames from any device video via Android Photo Picker, remove/renumber frames, choose aspect ratio (`16:9`, `9:16`, `1:1`, `4:5`), transitions, Ken Burns animations, live canvas preview, thumbnail JPEG & `.srt` subtitle export, and native MP4 rendering.
- **Voice-Over Modes**:
  - **No voice** (visuals + background music)
  - **Audio file** (auto-adjusts slide timing)
  - **Auto AI voice-over** (extracts video audio, transcribes & translates into 16+ languages via Firebase AI Logic `gemini-4-hydrogen` / `gemini-3.5-flash-lite`, editable per-slide scripts, synthesized with Android `TextToSpeech`)
  - **Live Microphone** (runtime `RECORD_AUDIO` permission with 3-second countdown)
- **Gemini AI Voice-Over**: Generate studio voice-overs directly from scripts using `gemini-3.1-flash-tts-preview` via Firebase AI Logic & App Check (no API key needed).
- **Auto Clip Cut**: Split videos into custom-length clips, toggle/shuffle clips, and render with transitions, filters, branding, and mixed audio.
- **Channel Branding & Effects**: Lower-third overlay (channel name, tagline, logo, theme color, delay/duration), corner watermark, 10 color filters, and background music mixing.
- **SEO & Growth Tools**: Bilingual (`বাংলা` / `English`) Title Analyzer, Tags & Hashtags generator, Description template, Subscriber Goal & Earnings estimators, Video Idea generator, and persisted Channel Checklist.
- **Local History**: Rendered MP4 videos saved locally with Room + search, inline playback, Movies gallery export, and `FileProvider` sharing.
