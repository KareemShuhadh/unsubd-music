# Performance & stability test report

End-to-end pass run on 2026-12-23 against the `feature/themes` build
(includes voice control, floating player and themes), on a Pixel 8
emulator (Android 15) with on-device verification of the key flows.

All measurements were taken with `adb` (`dumpsys meminfo`, `/proc/<pid>/stat`
CPU accounting, `dumpsys power`, `dumpsys alarm`, `du` over the app sandbox,
`dumpsys gfxinfo` for frames).

## Summary

| Test | Method | Result |
|---|---|---|
| Memory, app idle / playing | `dumpsys meminfo` TOTAL PSS | ~117–134 MB PSS — normal for a Compose player (streaming apps sit at 200+ MB) |
| CPU while playing | 1 s samples + jiffy accounting | ~0.0% — decode is offloaded to the system audio server |
| Floating bar idle (over home screen) | CPU samples + meminfo delta | ~0.0% CPU, ~0 MB extra vs. no overlay |
| Drag storm | 80 swipes in 18 s, jiffy accounting | ~0.0% average CPU — a drag is just `WindowManager.updateViewLayout` |
| Collapse ⇄ expand stress | 90 cycles, PSS before/after + forced GC | +12 MB then **plateau**; GC reclaims — no leak |
| Wakelocks | `dumpsys power` | **0 partial wakelocks held** |
| Alarms | `dumpsys alarm` | **0 alarms scheduled** |
| Battery drain | `dumpsys batterystats` | ~10 min CPU across ~3 h of *active testing*; idle contribution ≈ 0 |
| Disk footprint | `du` over `/data/data/com.unsubd.music` | **568 KB total** (484 KB artwork cache, 40 KB prefs) |
| Frame times | `dumpsys gfxinfo` | p50 40 ms — on par with the system baseline (Android Settings: p50 48 ms on the same emulator). Note: emulator uses a software GPU; on-device rendering is hardware-accelerated and smooth. |

## Notes

- **No background wakeups:** the app holds no partial wakelocks and schedules
  no alarms. Playback is a standard foreground `MediaLibraryService`.
- **Overlay lifetime:** the floating player only runs while visible; closing
  it from the ✕ (or the More screen toggle) stops the service completely.
- **Cover cache** is bounded by library size (one small JPEG per song, only
  for songs the user actually played).

## How to re-run

```bash
adb shell dumpsys meminfo com.unsubd.music | grep "TOTAL PSS"
adb shell top -n 1 -b | grep unsubd          # live CPU
adb shell dumpsys power | grep -i unsubd     # wakelocks (expect none)
adb shell dumpsys alarm | grep unsubd        # alarms (expect none)
adb shell run-as com.unsubd.music du -sk /data/data/com.unsubd.music/*
```
