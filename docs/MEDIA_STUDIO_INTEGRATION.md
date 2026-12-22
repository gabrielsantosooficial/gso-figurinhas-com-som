# Shared GSO Media Studio integration

The app opens the same hosted conversion page used by the planned GSO WhatsApp panel:
https://gso-figurinhas-staging-git-main-gabriel-santosofcs-projects.vercel.app/media-studio.html

## Import flow
1. Open GSO Media Studio from the app.
2. Select a video you own or are authorized to use.
3. Convert a clip up to 10 seconds.
4. Download the animated WebP and matching OPUS file.
5. Return to GSO Figurinhas and select the **Vídeos com som** pack.
6. Import the animated WebP, select it, and associate its matching OPUS/M4A audio.
7. Add the separate animated pack to WhatsApp.

The static pack and animated pack are separate because WhatsApp sticker packs cannot mix static and animated sticker media. The provider exposes the sound filename through `sticker_sound_file_name`.

## Limitations
- The Media Studio MVP processes local files or CORS-enabled direct HTTPS media URLs.
- It does not scrape TikTok/Instagram/YouTube pages or bypass platform restrictions.
- FFmpeg WebAssembly codec availability, memory use, and WhatsApp import must be tested on a real device.
- Do not consider sound sticker export verified until the generated pack is accepted by the target WhatsApp version.
