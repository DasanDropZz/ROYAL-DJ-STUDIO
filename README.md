# ROYAL DJ STUDIO

Android DJ mixing app starter.

## First milestone
- Dual Deck A/B playback
- Local audio picker
- Play/pause on each deck
- Crossfader
- Basic device Equalizer bass control

## Planned
- Auto Beat Sync and BPM detection
- Scratch / jog-wheel gestures
- Mixed-output recording
- Voice effects
- 5-stem separation (Vocals, Drums, Bass, Melody, Other)
- Broader codec support

## Formats
Playback uses Android Media3/platform decoders. Common formats such as MP3, M4A/AAC, WAV, OGG and FLAC may work depending on the Android device and codec. WMA, AIFF, AMR and less common codecs are not guaranteed. This initial project does not bundle FFmpeg.

## Build
The GitHub Actions workflow builds a debug APK and publishes it as a workflow artifact.
