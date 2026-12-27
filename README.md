# SweepClean — Android Storage & Gallery Cleaner

A native Android storage cleaner built with **Kotlin**, **Jetpack Compose**, and **Material 3**.

Created by **[@decode_with_amit](https://www.instagram.com/decode_with_amit/)** on Instagram.

## Features
- **Storage Dashboard**: Live device storage arc gauge (`StatFs`), quick metrics for Large Files (>50 MB), APKs, and PDFs, and category usage breakdown bars.
- **Files Tree Size Explorer**: Recursive directory tree with computed folder sizes, breadcrumbs, proportional size bars, and one-tap open / move-to-bin actions.
- **Interactive Size Map (Treemap)**: Custom Compose `Canvas` squarified treemap to visualize storage consumption and zoom into subfolders.
- **Sort & Filter by File Type**: Dedicated filtering for **PDF, APK, Videos, Images, Audio, Docs, Archives, Large >50 MB, Other**, plus search, sorting (Largest, Smallest, Newest, Oldest, Name A–Z), and multi-select batch move-to-bin.
- **Multi-Media Tinder Swiper (Photos, Videos, Audio, PDFs)**: Swipe **right to keep** and **left to move to bin**, with **auto-play** looping video previews (mute/pause controls), **auto-play** audio player (equalizer animation + seek slider), live **PDF page 1 preview** (with page count), **Sort By** dropdown (Largest, Smallest, Newest, Oldest, Name A–Z), album/folder filter chips, **persistent Seen Record** (already-sorted items never reappear!), and Undo stack.
- **Duplicate File Finder**: Fast size + partial MD5 hash detection with one-tap "Keep Newest, Bin Others" cleanup.
- **Empty Folders Cleaner**: Detects and removes leftover empty directories in one tap.
- **Smart Back Navigation**: Hardware/gesture back button navigates up folders in Tree & Size Map, clears search/selection, closes overlays, and returns to Home before exiting.
- **Persistent Trash Bin**: Review queued photos/files across app restarts, restore individual or all items, and permanently empty the bin (supports `MediaStore.createDeleteRequest` on Android 11+).

## Download APK
Download the latest build from the **[Releases](../../releases)** page.

## Build From Source
```bash
./gradlew assembleDebug
```

## Permissions
- **Media Access** (`READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE`): Required for gallery swipe cleaner and media categorization.
- **All Files Access** (`MANAGE_EXTERNAL_STORAGE`, optional): Unlocks full folder tree exploration, treemap size map, and complete PDF/APK scanning on Android 11+.
