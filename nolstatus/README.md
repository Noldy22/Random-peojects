# NolStatus

Android app that prepares photos and videos so WhatsApp status keeps their quality.

- Pick a photo or video, or share one into the app from the gallery.
- Videos are re-encoded to H.264 at a chosen resolution and bitrate, optionally limited to 30 frames per second, and split into status-length parts.
- Photos are resized and saved as high-quality JPEG with correct rotation.
- Results are saved to the gallery (Pictures/NolStatus and Movies/NolStatus) and can be sent straight to WhatsApp or WhatsApp Business.

Every push to `main` builds a signed APK and publishes it under Releases.
