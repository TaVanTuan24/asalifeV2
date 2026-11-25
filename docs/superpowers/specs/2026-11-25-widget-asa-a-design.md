# Widget "Asa hôm nay" — bản A (Asa chào)

Owner approved 2026-11-25. Mockups: https://claude.ai/artifact/KaY45yNHGJ7GZDCELbkjwF (board "A · Asa chào" and "Asa đổi dáng").

## Why

The launcher widget from #50 is plain text (tasks, next alarm, xu). The owner wants it prettier, with a tappable Asa, and without xu.

## Goals

- Redesign the existing widget to mockup A: Asa on the left in a lavender tile with a chat badge; on the right a speech bubble, a "Việc nhỏ x/y" progress bar and the next-alarm line.
- Tap Asa → open the app with the chat sheet open (no prefilled draft). Tap anywhere else → open the app (as today).
- Asa's pose follows the moment:
  - default (day, tasks left) → wave
  - all tasks done → celebrate, progress bar turns success green
  - 22:00–04:59 → pajama
  - no data (locked before first unlock / no profile) → idle, text "Mở AsaLife để bắt đầu"
- Greeting line follows the day part (sáng / chiều / tối / khuya) plus remaining tasks or praise when all are done.
- Remove xu from the widget.

## Non-goals

- Completing a task from the widget; animation; extra widget sizes/variants (B/C/D).

## Anti-goals

- Showing alarm labels on the launcher (privacy rule from #50 stays).
- A new dependency (Glance) for a 1-layout widget.

## Constraints

- RemoteViews only: static images, no Live2D.
- Dark mode follows the system via existing `values-night/colors.xml` (owner OK'd this instead of the mockup's night-dark board).
- Pose changes can lag up to 30 min (existing `updatePeriodMillis`).

## Approaches

1. **Rework the existing RemoteViews widget (picked).** Reuses `TodayWidgetProvider`, its refresh hooks (`MainActivity.onStop`, `AsaLifeApplication`, every 30 min) and `TodayWidgetTest`.
2. Jetpack Glance — new dependency and a full rewrite for no user-visible gain.
3. Ship A as a second widget next to the old one — the owner asked to replace it.

## Decisions

- Chat open: new `WidgetIntents.EXTRA_OPEN_CHAT` boolean on the MainActivity intent; `MainActivity.deliverChat` sets `chatOpens = ChatOpenRequest(token, draft = null)`. `AppNavGraph` already routes to Home when `chatOpens != null`; `applyNudgeDraft(null)` is a no-op.
- Asa art: 4 single frames cut from `art/asalife_assets_v3/master/anim` (`chibi_default_wave`, `chibi_default_celebrate`, `chibi_pajama_blink`, `chibi_default_idle`), trimmed, ~240 px tall, WebP in `androidApp/src/main/res/drawable-nodpi/`.
- Pose/greeting choice is a pure function of `(TodayGlance?, local hour)` so it is unit-tested without the launcher.

## Left to the builder

- Exact greeting copy (Vietnamese, short enough for two lines at 13sp).
- Layout behaviour at narrow widths / large font (hide the bubble before clipping the progress line).
