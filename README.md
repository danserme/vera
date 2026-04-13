# Vera - On-Device Private Transcription

Vera is a modern, privacy-first Android application that provides high-quality speech-to-text transcription directly on your device. Powered by [whisper.cpp](https://github.com/ggerganov/whisper.cpp), Vera ensures that your voice never leaves your phone, offering a secure and offline alternative to cloud-based transcription services.

## ✨ Features

- **100% Offline**: All processing happens locally. No internet connection required.
- **Privacy-First**: No audio data or transcriptions are ever sent to a server.
- **Optimized for Android**: Leverages ARM64 NEON SIMD instructions and Dot Product (if available) for fast inference.
- **Quantized Models**: Supports Q5_0, Q8_0, and other quantized `.bin` models for a balance between speed and accuracy.
- **Modern UI**: Built with Jetpack Compose and Material 3, following an elegant "Google Translate" inspired layout.
- **Italian Optimized**: Default settings tuned for Italian language commands and transcription.

## 🏗️ Architecture

The app follows a robust three-layer architecture:
1.  **C++/JNI Layer**: A native wrapper around `whisper.cpp` and `ggml`. It manages the model context and performs the heavy lifting of audio inference.
2.  **Kotlin Engine (`WhisperEngine`)**: Manages the lifecycle of the native context, handles model asset copying from the APK to internal storage, and provides a coroutine-friendly API for transcriptions.
3.  **UI Layer (Jetpack Compose)**: A reactive UI that handles audio recording (16kHz Mono 16-bit PCM), normalization, and real-time state visualization.

## 🚀 Performance Optimizations

To achieve fast transcription on mobile hardware, Vera implements:
- **Fast Greedy Sampling**: Optimized parameters to reduce latency for short commands.
- **Multi-threading**: Intelligently uses 4 threads to target the high-performance cores of modern ARM processors.
- **Compiler Optimizations**: Native code is compiled with `-O3` and `-march=armv8.2-a` flags to leverage hardware acceleration.
- **PCM Normalization**: Real-time audio normalization in Kotlin to ensure the model receives signals in the optimal [-1.0, 1.0] float range.

## 🛠️ Getting Started

### Prerequisites
- Android Studio Ladybug or newer.
- Android NDK (r26+ recommended).
- A Whisper model in `.bin` format (e.g., `ggml-model-q8_0.bin`).

### Setup
1.  Clone the repository.
2.  Place your Whisper model file in `app/src/main/assets/`.
3.  In `WhisperLib.kt`, ensure the `modelName` matches your file name.
4.  Sync Gradle and run the app.

## 📜 Privacy Policy
Vera does not collect, store, or share any personal data. Audio recordings are processed in-memory or stored temporarily in the app's private cache and deleted after transcription.

## 🤝 Contributing
Contributions are welcome! Whether it's improving the JNI bridge, adding new languages, or refining the UI, feel free to open a Pull Request.

---
*Built with ❤️ for Privacy and Speed.*
