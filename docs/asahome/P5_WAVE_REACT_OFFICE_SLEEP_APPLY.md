# P5 wave / react / office sleep — integration ready, not approved

> **Applied 2026-11-18 (Asia/Bangkok):** art approved by the user (t274u) and integrated on `feature/asahome` (STATUS V22-30…32). The notes below are historical.

Local branch: `wip/p5-wave-react-officesleep` (unpushed), stacked on `feature/asahome` (`c202b62`).
Do not merge, push, or pack until the user approves the art.

Source (not in this repo): `/workspace/asa-iso/asa_sheets_p5_v3.json` and
- `asa_default_wave_{E,S,W,N}_8f_144.webp` (8fps, loop false)
- `asa_default_react_{E,S,W,N}_6f_144.webp` (6fps, loop false)
- `asa_office_sleep_{E,S,W,N}_4f_144.webp` (2fps, loop true, sortBias 1)

Commits (apply in order; stop after any prefix):

1. `AsaHome P1-03: default wave art integration (unapproved, local only)`
2. `AsaHome P1-04: default react art integration (unapproved, local only)`
3. `AsaHome P1-02: office sleep art integration (unapproved, local only)`

Patches: `/workspace/asahome-int-preview/0001-AsaHome-P1-03-default-wave-…patch` (and 0002, 0003).

```
git checkout wip/p5-wave-react-officesleep
# or, from feature/asahome:
git am /workspace/asahome-int-preview/0001-*.patch   # wave only
git am /workspace/asahome-int-preview/0001-*.patch /workspace/asahome-int-preview/0002-*.patch  # wave+react
git am /workspace/asahome-int-preview/0001-*.patch /workspace/asahome-int-preview/0002-*.patch /workspace/asahome-int-preview/0003-*.patch  # all
```

Engine already plays greet wave, tap react, and office sleep (which used to fall back to default sleep).

In-room previews (not packed): `/workspace/asahome-int-preview/vc22_p5_*.png` and `.gif`.
