# Aqara TV — RTSP playback client

This Android TV app plays an RTSP stream on the TV. Aqara G4 does not expose a plain RTSP endpoint itself. Its video must first be paired and decrypted by a HomeKit camera bridge on another device on the same LAN.

## Current app functionality

- Android TV landscape/full-screen interface.
- RTSP playback using AndroidX Media3.
- RTSP URL saved on the TV.
- RTP interleaved over TCP enabled.
- Playback errors shown on screen.

## Aqara G4 video bridge

A working bridge route is Scrypted with the community **HomeKit Accessory Cameras** plugin and **Rebroadcast**:

- Plugin: https://github.com/Alexays/scrypted-homekit-camera
- Scrypted: https://docs.scrypted.app/

The bridge must run on a computer or home server that stays powered on and is on the same LAN as the G4 and TV. Pairing is done by the bridge, not by this APK. HomeKit cameras generally allow only one controller at a time; check the current Apple Home pairing before attempting a new pairing. Do not remove an existing pairing unless you are ready to move the camera to the bridge.

After pairing the camera in Scrypted:
1. Install/enable Scrypted Rebroadcast for the camera.
2. Open the camera's Rebroadcast settings and copy its **RTSP Rebroadcast URL**. Scrypted shows the actual port and stream path; do not guess them.
3. On the TV, open Aqara TV → Settings → paste that RTSP URL → Open.

Replace `localhost` in the URL with the bridge computer's LAN IP. The path and port must be copied from Scrypted.

## Doorbell press automation

The HomeKit camera plugin can send a webhook for `ring` and `motion` events. This build is the playback foundation; it does not yet implement the ring-event receiver or automatic pop-up.
