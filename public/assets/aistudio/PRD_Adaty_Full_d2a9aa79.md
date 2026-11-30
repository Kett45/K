<prd version="7.1" name="عاداتي (Adaty)">

<progress_tracker>
The builder keeps this list and every ❌ inside the phases up to date IN THIS FILE: flip ❌ to ✅ only after testing the item on the phone. Never delete items. If something is blocked, mark it ⚠️ with a one-line reason in simple words.
- ❌ Phase 1: الأساس والتصميم (Foundation and design system)
- ❌ Phase 2: العادات والشاشة الرئيسية (Habits and Home screen)
- ❌ Phase 3: الأهداف والخطوات (Goals and steps)
- ❌ Phase 4: الشهر والأسبوع واليوم (Month, Week, Day screens and notes)
- ❌ Phase 5: محرك المنبهات + تبويب المنبه (Alarm engine and Alarm tab)
- ❌ Phase 6: الصوت والصور والمؤقت والستوب واتش والساعة العالمية (Sounds, images, ringing screen, Timer, Stopwatch, World clock)
- ❌ Phase 7: الودجتس (Widgets)
- ❌ Phase 8: الصوت والكاميرا وشريط اليوم (Voice, quick camera and day timeline)
- ❌ Phase 9: الشعلة والشخصيات والحركة (Streak flame, characters, animation polish)
- ❌ Phase 10: التحليل والتصدير واللمسات الأخيرة (Stats, export, final polish)
</progress_tracker>

<phase_routine>
The user controls the order with short commands, for example: "ابدأ بالمرحلة 3", "كمّل المرحلة 4", "اشتغل من 5 لحد 7". Rules:
- Work ONLY on the phases he names. Never start a phase he did not name. If he says "continue", go to the next phase in order.
- If he names several phases (like 5 to 7), do them one after another: for each phase do the routine below, give a SHORT report, and continue to the next phase without waiting, unless something failed (then stop and tell him).
- If he names one phase, wait for his OK after it.
- Routine for EVERY phase:
  Before: (1) quickly test the main things from earlier phases and fix anything broken first; (2) write a short plan in simple words: what you will build, technology per need and why (one line each), and the branches you found, including ones he did not mention.
  After: (1) run the weak-animation review if the phase has animations and improve anything weak; (2) update the ❌/✅ markers in this file, PROJECT_MAP.md and DECISIONS.md; save a checkpoint; (3) report in plain words with ✅/❌ for every item and every done_when; (4) give numbered steps to install and test on his phone.
</phase_routine>

<how_to_work_with_the_user>
- The user does NOT understand code (vibe coding). NEVER show code, file names, logs, error traces or technical terms in replies to him unless he asks.
- Talk to him in simple Egyptian Arabic, short sentences, no filler. Explain what you did in plain words ("عملت شاشة الشهر"), not how.
- He works ONLY from a phone (no computer). Whenever something new is ready, give him simple numbered steps to install and test it on his phone.
- Ask questions as short choices (A / B / C), one topic at a time. Never ask technical questions; decide technical things yourself and report only the result.
- This file is the WHOLE project, split into TEN phases (a phase = a step). The user will tell you which phase(s) to work on. Work only on the phases he names (see phase_routine). Finish and test one phase fully before the next; report in plain words with ✅ (works) and ❌ (not done), then wait for his OK unless he told you to continue.
- Before each step, write a short plan in simple words: what you will build, which technology you use for each need and why (one line each), and the branches you found (see branches_rule).
- Do not invent features that are not in this file without asking. Where it says "be creative", show him your idea list in simple words first.
- ✅ = done, ❌ = not done. Every checklist item starts as ❌. Flip to ✅ only after testing.
</how_to_work_with_the_user>

<branches_rule>
"Branches" (التفريعات) means every variation, state, edge case and failure case of a feature, not only the happy path.
- Before building EACH step, list all branches of every feature in that step, including ones the user did not mention and probably never thought of. Handle all of them. Tell the user in simple words only the branches that need his decision, as short choices.
- Nothing may feel rigid, fake or broken: every state needs a sensible behavior (empty, loading, error, offline, first use, huge amounts of data, interrupted actions, denied permissions, odd dates and times).
- Weakness rule: if you notice any feature, screen, animation or flow that is weak, ugly, confusing or fragile, say so in simple words, list its branches, and improve it before reporting the step as done.
- A global list of known branches is at the end of this file (known_branches). It is a starting point, not a limit. Add your own.
</branches_rule>

<product>
<name>عاداتي (Adaty)</name>
<summary>Offline, local-only monthly habit tracker. Digital version of a printed monthly sheet (December 2026 first). Home-screen widgets in Google-Calendar style, a complete clock app (alarms with labels, images and sounds, world clock, stopwatch, timer) styled like the Samsung Clock, alarms linkable to habits, Telegram-style daily voice notes, a quick-photo camera button next to the mic, goals with steps (Google Keep style) for month/week/day, streak flames with characters, a day timeline with sleep hours, premium animations, monthly stats, and full data export (ZIP) for analysis by an external AI model.</summary>
<languages>Arabic (RTL) and German (LTR), switchable in settings. All UI text, dates and weekday names localized in both.</languages>
<platform>Android phone ONLY (no iOS, no web, no tablet layouts needed). Native Kotlin (see tech_architecture). Follow Android conventions: Material 3 / Material You, edge-to-edge screens, system back gesture, notification channels, runtime permissions, adaptive app icon.</platform>
<constraints>
- No backend server, no cloud, no account, no external database. All data stays on the phone.
- Offline first. No AI features inside the app. No biometric or PIN lock.
- Light on battery, works on a low-end phone.
</constraints>
</product>

<tech_architecture>
<principle>Use the best language for each need. Speed comes mainly from good structure, but specialized languages are used where they truly help on Android. Every extra language must have a clear job (listed below) and must be measured, not guessed.</principle>
<languages>
- Kotlin (about 90 percent): all app logic, screens (Jetpack Compose, Material 3), widgets (Jetpack Glance), services, alarms, database access.
- XML: Android resources (strings in Arabic and German, colors, widget previews and manifest). Mandatory part of Android.
- SQL (through Room, on SQLite): the local database and its queries and migrations.
- AGSL (Android shader language, GPU): visual effects such as flame glow, confetti, soft shadows, background motion. Needs Android 13 or newer; on older phones fall back to a lighter effect or static image automatically.
- C++ (Android NDK): only for audio and heavy number work: waveform extraction from recordings, audio decoding/trimming helpers, volume ramp, and fast packing of large exports, if measurement shows Kotlin is too slow for them. Keep it small, behind a clean interface, with a Kotlin fallback.
- Gradle Kotlin DSL: build configuration.
- Not used: Rust, Python, JavaScript, Flutter, React Native, Firebase, any server. Add one only for a real, measured need and tell the user why in simple words.
</languages>
<decision>Native Android is final. Real alarms, interactive widgets and background audio recording only work reliably with native Android.</decision>
<per_need>
- Screens, themes, RTL/LTR: Kotlin + Jetpack Compose.
- Widgets: Kotlin + Jetpack Glance. No background service; update only on touch, date change and data change.
- Alarms, timers: AlarmManager.setAlarmClock + BroadcastReceiver + full-screen activity; stopwatch and timers stored as timestamps.
- Voice recording: MediaRecorder (m4a) in a foreground service; Telegram-style gestures with Compose pointer input; waveform via C++ if needed.
- Database: Room (SQLite). Small settings: DataStore.
- Animations: Compose animation APIs (springs, shared elements, animated content); Lottie or Rive for characters; AGSL for GPU effects; Nano Banana art as WebP/PNG.
- Translations: Android string resources, Arabic and German, with RTL support.
- Export: ZIP + JSON + CSV + Markdown with standard libraries.
- Light housekeeping (re-schedule alarms): WorkManager. No always-running service.
- Build: Gradle (Kotlin DSL), minSdk 26, latest target SDK.
</per_need>
<speed_rules>
- Fast cold start: use Baseline Profiles, shrink with R8, avoid heavy work at startup, load only what the first screen needs.
- No database or file work on the main thread; load lists lazily and keep scrolling smooth.
- Cache computed values (day scores, streaks) and recompute only what changed.
- Keep memory low: reuse images, size images to the screen, limit running animations.
- Measure before and after: report to the user in simple words (opens in X seconds, scrolling smooth or not).
</speed_rules>
</tech_architecture>

<project_structure>
<purpose>A fixed map so the project stays clean and nothing breaks while building step by step.</purpose>
<layout>
- app/core: design system (colors, fonts, spacing, components), animation system, language and RTL helpers, date and time helpers (ONE shared place for all date, week, timezone logic), small utilities.
- app/data: database (tables, queries, migrations), repositories, backup and restore. One source of truth for all data.
- app/platform: alarm and timer scheduling, services, receivers, notifications, permissions, boot handling.
- app/feature/home, habits, goals, calendar (month, week, day), clock (alarm, world clock, stopwatch, timer), voice, widgets, streak, stats, export, settings: each feature in its own folder with its own screens, logic and tests.
- app/resources: strings (Arabic, German), art, animation files, sounds.
- native: the small C++ audio code (only if used).
</layout>
<rules>
- Screens never touch the database directly: screen → logic layer → repository → database.
- All visible text comes from the string files (Arabic and German). No hard-coded text.
- All colors, sizes and fonts come from the design system. No one-off styling.
- No copy-pasted logic: dates, weeks, streaks, scores and alarm times each live in ONE place and everything else uses it.
- Every database change comes with a migration so existing data is never lost.
- Do not rewrite or rename working parts without a reason. Change only what the current step needs. Small edits, not full rewrites.
- Keep a file PROJECT_MAP.md in the project: list of features, which step built them, where they live, current status (✅/❌). Read it at the start of every step and update it at the end.
- Keep a file DECISIONS.md: every choice the user made (first day of week, number style, etc.) so nothing is asked twice.
- Regression rule: at the start of each step quickly test the main things from earlier steps; if anything broke, fix it first and tell the user in simple words.
- Save a checkpoint (version label) at the end of each step so it is always possible to go back.
</rules>
</project_structure>

<source_sheet>
Printed monthly sheet: rows = days, columns = hours 7 to 22, chart scale 2 to 18, notes column, Fridays yellow. Months Oct, Nov, Dec 2026. Mapping: rows → day cells; hour columns → day-part slots (not a per-hour checklist); chart scale → automatic monthly score chart; notes column → day note + voice recordings; Friday keeps its own accent color. Do not copy the paper; convert it into clean professional design.
</source_sheet>

<day_structure>
- A day has ordered slots. Defaults: Start of day (about 07:00), Midday (about 12:00), End of day (evening). Names and times editable; slots can be added, renamed, reordered, deleted.
- Every habit belongs to a slot. The user can add a new habit to any slot at any time, even mid-month, choosing: (a) this day only, (b) from today onward, (c) every day of the month. Past days stay unchanged.
- Order of habits inside a slot is set by the user (drag).
</day_structure>

<design>
- Style: playful, childlike, game-like, with a premium finish: rounded shapes, friendly bright colors, mascot, haptic and optional sound feedback. Professional and polished. Goals and lists stay compact and small: playful in art and motion, not in oversized layout.
- BOTH dark and light themes (plus follow-system), designed separately, not auto-inverted.
- Clear, good-looking fonts supporting Arabic and German, for habit names and month names.
- Friday has a distinct accent color.
- Art: use the Nano Banana image model (Gemini image generation) for all illustrations and aesthetic assets (mascot poses, flame levels, icons, backgrounds, empty states, alarm backgrounds). Generate at build time and bundle in the app so it works offline. Provide dark and light variants where needed. If the builder cannot generate images, ask the user.
</design>

<animation_system>
<goal>Professional, premium motion across the whole app. Not simple fade-ins and "good enough" tweaks. Motion must explain what is happening, feel physical, and never get in the way.</goal>
<principles>
- Physics-based springs for movement, not linear tweens. Short and snappy: most UI motion 150–350 ms; celebrations longer (1–2.5 s).
- Every animation has a purpose: confirm an action, show a change of state, guide attention, or reward.
- 60 fps on a mid-range phone. Budget: no dropped frames when scrolling a month with all marks visible.
- Data is saved immediately; animation is only cosmetic and must never delay or block saving.
- Everything is interruptible: a fast second tap, an undo mid-animation, a back gesture or a screen rotation must leave a correct, consistent state (no stuck or half-drawn states).
- Direction follows language: in Arabic (RTL) slides, swipes and progress move mirrored.
</principles>
<catalog>
- ❌ Check a habit: fill spreads from the tap point, check mark draws itself, small bounce, haptic tick; undo plays a quick reverse.
- ❌ Number chooser: numbers fan out under the tapped number with spring motion; chosen number flies into the cell.
- ❌ Day score ring/bar: smooth count-up; "perfect day" triggers a short confetti burst (no rapid flashing).
- ❌ Month screen: month change slides with direction (mirrored in RTL); today cell has a gentle pulse; good/mixed/bad states fade in with a tiny stagger.
- ❌ Screen transitions: shared-element transitions (day cell grows into the day screen, goal card into the goal editor), predictive back animation.
- ❌ Lists: items enter with a light stagger, reorder by drag lifts the row with shadow and makes room smoothly, delete by swipe collapses the row.
- ❌ Goal editor: steps indent/outdent with a smooth slide, ticking a step strikes the text with a drawn line, completing all steps animates the goal bar to full.
- ❌ Fixed day-progress bar: moves smoothly, tiny shimmer on the leading edge, arrow glides along the timeline.
- ❌ Mic button (Telegram-style): grows while pressed, pulsing ring, live waveform, lock arrow slides up and snaps into a lock icon, slide-to-cancel shows the mic shrinking into a trash can.
- ❌ Camera button: soft shutter flash (never a harsh strobe), the photo shrinks and flies into the "Day files" row, thumbnail pops in.
- ❌ Alarm ringing screen: background image with slow subtle motion, big buttons with press feedback, snooze countdown ring.
- ❌ Streak flame and characters: see streak_system; includes idle loops, reactions, transitions between levels, freeze/melt, milestone celebrations.
- ❌ Empty states and first-run guide: short friendly character animations.
- ❌ Theme and language switch: smooth cross-fade, no flash of the wrong colors.
- ❌ Widgets: static images only; tapping updates instantly (no animation possible), but the app's matching animation plays when the app is opened next.
</catalog>
<animation_branches>
- Reduce-motion branch: if the phone's "remove animations" setting is on, or the user turns on "calm mode" in settings, replace motion with instant or simple fades and keep full information.
- Performance tiers: Full (default), Lite (low-end phone or battery saver: fewer particles, no idle loops, lighter transitions), Off. Detect automatically and let the user override in settings.
- Background: stop all animations when the app is not visible; no infinite loops off-screen; limit how many Lottie/Rive animations run at once on one screen.
- Failure branch: if an animation file fails to load or is too heavy, show the static image instead; never show an empty hole or crash.
- Weak-animation review: at the end of steps 2, 3, 8 and 9 the builder reviews every animation built so far, rates it (strong / ok / weak) in simple words, and improves the weak ones before reporting.
- Safety: no flashing faster than 3 times per second (confetti, flames, alarm) for photosensitive users.
- RTL branch: all directional animations are mirrored in Arabic.
- Dark/light branch: art and effects have versions that look right in both themes.
- App size branch: keep art and animation files optimized so the app stays reasonably small; tell the user in simple words if size becomes large.
</animation_branches>
</animation_system>

<!-- ===================================================== -->
<!-- ===================================================== -->
<steps>

<step id="1" name="الأساس والتصميم (Foundation and design system)">
<tasks>
- ❌ Create the app with the structure from tech_architecture; local database with all tables listed in data_model_summary.
- ❌ Settings storage; Arabic + German with live switching and correct RTL/LTR.
- ❌ Light and dark themes, design system: colors, fonts, spacing, shapes, icon style, component set (buttons, checkboxes, chips, cards, bottom bar, sliders, empty states).
- ❌ Navigation skeleton: bottom bar (Home, Month, Goals, More) with center space for the mic button; fixed top bar placeholder.
- ❌ Ask the user the "decisions to ask in step 1" (see end of file) as short choices.
- ❌ Animation foundation: motion constants, springs, the Full/Lite/Off tiers, reduce-motion handling, screen transitions.
- ❌ First-run welcome (simple, in both languages) and app icon.
</tasks>
<done_when>
- ❌ App installs and opens on the phone; switching language and theme updates everything instantly and correctly.
- ❌ Data survives closing the app.
</done_when>
<decisions_to_ask_in_step_1>
Ask these as short choices, one at a time, before building:
1. First day of the week: Saturday / Sunday / Monday.
2. Numbers style: Western (1 2 3) / Arabic-Indic (١ ٢ ٣) / follow language.
3. Allow checking and editing days in the past? Allow checking future days?
4. Time format: 12-hour / 24-hour / follow phone.
5. Motion style default: Full / Lite (can change later).
6. Optional 5th widget (month grid + goals): yes / no (asked again in step 7).
Defaults if he does not care: Saturday, follow language, past days editable and future days locked, follow phone, Full, no.
</decisions_to_ask_in_step_1>
</step>

<step id="2" name="العادات والشاشة الرئيسية (Habits and Home screen)">
<tasks>
- ❌ Slots (start of day, midday, end of day by default; editable, orderable).
- ❌ Habits manager: add, edit, reorder (drag), archive, delete; type, slot, icon, color, number presets, scope (this day only / from today / every day of the month).
- ❌ Check habit: tap = done (cell fills black with a check), tap again = undo.
- ❌ Number habit (example: push-ups today): tap opens chooser with preset numbers; pick one OR type a custom number. Presets editable.
- ❌ Day score = share of habits completed (number habits count at target, or any value if no target).
- ❌ HOME screen (opens first): fixed bar area on top, then today's habits grouped by slot, then goals area, then notes area (the goals and notes parts get filled in later steps; leave tidy placeholders).
- ❌ Undo for accidental taps; confirmation before deleting.
- ❌ Animation: check, number chooser, day score, list motion, empty states (see animation_system catalog). Then the weak-animation review.
</tasks>
<done_when>
- ❌ Create habits in all 3 slots, check them, change the date, restart: everything is saved correctly.
- ❌ Adding a habit mid-month with each of the 3 scopes behaves correctly and past days stay unchanged.
</done_when>
</step>

<step id="3" name="الأهداف والخطوات (Goals and steps)">
<tasks>
- ❌ Flexible goals: add a goal at ANY time for ANY month, week or day (past, current, future), or as an "open" goal with no date that can later be assigned to a period. Move goals between periods any time.
- ❌ Levels: Month goals (under the month), Week goals (under each week by week number), Day goals, Open goals.
- ❌ Goal editor, copied from the user's Google Keep reference screenshot (dark theme, clean): top bar with back arrow and small rounded buttons (pin, set period, archive); large title field; checklist rows each with a six-dot drag handle, an empty square checkbox and text; indented sub-steps one level deep; last row "+ Add item / عنصر جديد"; bottom bar with small round buttons (add, color palette, text style, more menu: delete, copy, move to another period, convert steps to goals). Drag by handle to reorder; drag sideways (or indent/outdent action) to nest. Same editor mirrored in Arabic.
- ❌ Ticking all steps offers to complete the goal; goals with steps show progress (3/5) as a thin bar.
- ❌ Optional link: week goal → month goal, day goal → week goal; parent shows small progress.
- ❌ Carry-over of unfinished goals at the end of a week/month (user confirms).
- ❌ Compact professional look: slim collapsible section under the month grid (collapsed = one line with done/total + thin bar), week goals section on the week screen, goals block on Home. Rows about 40dp, small text, quick one-line add, swipe to delete, long-press to drag/link/move.
- ❌ Animation: goal editor motion, step indent/outdent, strike-through draw, shared-element goal → editor. Weak-animation review.
</tasks>
<done_when>
- ❌ Create a big goal with sub-steps, reorder and nest them, tick them, close and reopen: all saved.
- ❌ A goal moved from one week to another and an open goal assigned to a month both appear in the right places.
</done_when>
</step>

<step id="4" name="الشهر والأسبوع واليوم (Month, Week, Day screens and notes)">
<tasks>
- ❌ Month screen: Google-Calendar-style grid, week numbers on the left, day cells with state (good / mixed / bad) and small habit marks, arrows/swipe to change month, month picker listing days with good and bad days marked, month goals section under the grid. Today highlighted, Fridays accented.
- ❌ Day screen for any date: slots with habits, number chooser, add habit to this day, day goals, day note.
- ❌ Week screen: opened by tapping the WEEK NUMBER; week goals on top, 7 days below.
- ❌ Notes: a text note per day (shown on Home and Day screen). A "Day files" section on the Day screen (empty for now) will hold voice recordings and photos, filled in phase 8.
- ❌ Editing rules for past and future days as decided in step 1.
- ❌ Animation: month change, shared-element day cell → day screen, state fade-ins.
</tasks>
<done_when>
- ❌ Browse months, weeks and days; good/bad day marks match the checked habits.
- ❌ Months of 28, 29, 30, 31 days and weeks crossing months or years show correctly.
</done_when>
</step>

<step id="5" name="محرك المنبهات + تبويب المنبه (Alarm engine and Alarm tab)">
<reference>The user's reference screenshots are the Samsung Clock app (German UI): tabs at the bottom (Alarm / World clock / Stopwatch / Timer). Build a COMPLETE clock app with all four tabs, in our own playful style, plus our extras (alarm images, sounds, linking to habits).</reference>
<tasks>
- ❌ Clock hub screen, opened by tapping the clock in the fixed top bar and from the More menu. Bottom tabs: Alarm | World clock | Stopwatch | Timer (the last three are filled in step 6; show tidy placeholders now).
- ❌ Alarm tab header like the screenshot: big centered text "Next alarm in 5 hours 42 minutes" with the date and time of that alarm under it in smaller grey text; a friendly empty state ("No alarms") when none are on.
- ❌ Alarm cards (rounded, stacked list), each showing: large time with small AM/PM (or 24h per setting), an optional label above it with an emoji or icon (example: shower emoji, sleep emoji), the repeat text ("Daily", "Once", "Weekdays", "Weekends") or a row of day letters with the active days highlighted and a small dot above each, and an on/off toggle at the end. Order by next ring time.
- ❌ Top row actions: "+" to add, "⋮" menu (sort, delete several, alarm settings). Swipe or long-press to select and delete; undo after delete.
- ❌ Alarm editor: time wheels, repeat day chips (order follows the first day of week setting), label with emoji picker, optional link to a habit (Done marks that habit done today), snooze (length and count), vibration on/off, gradual volume, volume level, "skip next ring", delete. Standalone alarms (no habit) and habit alarms both supported.
- ❌ Alarm engine: real alarms (exact, survive Doze), ring when the app is closed or the phone is asleep. Re-schedule after reboot, time change, timezone change, daylight-saving change, app update.
- ❌ Basic ringing behavior (polished design comes in step 6): full-screen over the lock screen, correct volume stream, vibration, gradual volume rise, snooze, auto-stop after a limit, Done / Snooze / Dismiss.
- ❌ Permissions: notifications, exact alarms, full-screen intent, battery optimization; explain in simple words, handle denial, warn clearly when an alarm cannot ring reliably.
- ❌ Foreground service only while an alarm rings or audio records.
- ❌ Branches: phone on silent or do-not-disturb, call in progress, two alarms at the same minute, alarm for a deleted or archived habit, phone off at alarm time (ring on next start if sensible), manufacturer battery killers (Samsung, Xiaomi, Huawei, Oppo): detect and guide with simple steps, "Once" alarms that already passed, alarms near midnight, alarm created at the exact minute it should ring, many alarms (50+), label with long text or emoji only, 12h/24h switch, language switch while alarms exist.
- ❌ Animation: card enter and delete, toggle, header number change, time wheel feel (see animation_system).
</tasks>
<done_when>
- ❌ Create several alarms (labelled, repeating on chosen days, one linked to a habit); header shows the correct "next alarm in" text and updates.
- ❌ Set an alarm 2 minutes ahead with the app closed: it rings. Restart the phone and test again: it rings.
- ❌ Snooze, Done (marks the habit) and Dismiss behave correctly.
</done_when>
</step>

<step id="6" name="الصوت والصور والمؤقت والستوب واتش والساعة العالمية (Sounds, images, ringing screen, Timer, Stopwatch, World clock)">
<tasks>
- ❌ Sound picker with three tabs: phone files, record your own, built-in system sounds; preview play; separate sound per alarm and per timer.
- ❌ Background image picker per alarm: gallery, crop to fit, live preview of the ringing screen.
- ❌ Polished ringing screen: chosen background image with subtle motion, label and emoji, large time, big Done / Snooze / Dismiss, snooze countdown ring. Notification with the same action buttons. Permissions helper that opens the right settings pages in simple words. "Test alarm" button.
- ❌ TIMER tab like the second screenshot: three wheel columns (hours, minutes, seconds) with the chosen value large and the neighbors faded; row of round preset chips under the wheels (recent or saved timers like 00:10:00, with a ring around the selected one, scrolls sideways, long-press to delete, option to save the current time as a preset); a large rounded "Start" button; "+" and "⋮" on top.
- ❌ Running timers: several timers at once, each as a card with a countdown ring, pause/resume, +1 minute, delete. Timer end rings like an alarm (sound, vibration, optional image). Ongoing notification with controls. Works when the app is closed (end time stored as a timestamp and scheduled exactly), survives reboot.
- ❌ STOPWATCH tab: big time with hundredths, Start / Stop / Lap / Reset, lap list with lap time and total, best and worst lap highlighted. Keeps running with the app closed (based on a start timestamp, not on counting ticks) with an ongoing notification and controls.
- ❌ WORLD CLOCK tab: list of cities with local time, day difference ("Tomorrow", "Yesterday"), UTC offset and a day/night icon; your own time zone first; add a city by searching (works offline using the phone's time zone data); reorder and delete; digital or analog display.
- ❌ Branches: chosen audio file deleted later, image deleted later, recording failed, very long audio file, no sounds available (fallback sound), unsupported file type, storage full; timer set to 00:00:00 (disable Start), timer longer than 99 hours, timer ends during a call or silent mode, phone date or timezone changed while a timer or stopwatch runs, 100+ laps, stopwatch running for days, many saved presets, cities with half-hour offsets or daylight-saving changes, searching a city that does not exist.
- ❌ Animation: wheel scrolling feel with haptic ticks, preset chip selection, timer ring, lap insertion, world clock reorder, Start button press (see animation_system). Weak-animation review.
</tasks>
<done_when>
- ❌ Create an alarm with a gallery image and a recorded sound; it rings correctly with both. If the sound file is removed later it still rings with a fallback sound and the user is told.
- ❌ Start a 1-minute timer, close the app: it rings on time. Stopwatch keeps the right time after the app was closed for a few minutes.
- ❌ Add three cities; times and day differences are correct.
</done_when>
</step>

<step id="7" name="الودجتس (Widgets)">
<expectation>Feel like the Google Calendar widget on the home screen, within Android's limits. All widgets are independent, resizable, appear in the widget picker with their own name and a preview image, can be added multiple times, follow light/dark theme, and refresh together from the same local data.</expectation>
<tasks>
1. ❌ Month calendar: week numbers left, today highlighted, Fridays accented, cells colored by state, previous/next arrows, plus button. Tap a day: opens that day. Tap a week number: opens that week.
2. ❌ Habits (today): habits grouped by slot. Tap a habit: turns black with a check and saves immediately without opening the app; tap again to undo. Number habits: tap opens a small chooser over the home screen, then returns. Static streak flame image.
3. ❌ Month goals: compact checklist with a thin progress bar (goals with steps show 3/5 and steps in larger sizes); arrows switch month; tap a checkbox to mark done; tap the title to open the month.
4. ❌ Week goals: same for the current week (week number in header), arrows switch week.
- Optional 5th large widget: month grid + goals underneath. <open_question>Ask the user.</open_question>
- ❌ Battery: widgets are NOT always running. No background service, no polling. They update only on touch, date change and data change.
- ❌ Honest limits: no free swipe to change months (use arrows), no continuous animation, characters are static images, month cells are small so habit checking happens in the Habits widget.
- ❌ Branches: no data yet (friendly empty widget), very small and very large sizes, widget added before the app is ever opened, language or theme changed while widgets exist, midnight rollover, app updated, data restored from a backup, many widgets at once, different launchers.
</tasks>
<done_when>
- ❌ All 4 widgets can be added and show the same data as the app.
- ❌ Check a habit and a goal from widgets: it saves and shows in the app. Widgets work after a phone restart.
</done_when>
</step>

<step id="8" name="الصوت والكاميرا وشريط اليوم (Voice, quick camera and day timeline)">
<tasks>
- ❌ Telegram-style mic button in the bottom bar: press and hold = recording; release = stop and save; while holding, slide up = lock (hands-free; tap stop to finish); slide left = cancel and discard; very short tap = hint only. Live timer, pulsing mic, waveform.
- ❌ Each recording is saved as a file linked to the current day and listed in that day's files; play, rename, delete.
- ❌ Rule for both mic and camera: the recording or photo is attached to the day currently open on screen (if the user is on a Day screen for another date, that date); on any other screen it goes to today. Show a small label of the target day while recording or shooting.
- ❌ QUICK CAMERA button, placed right next to the mic button in the bottom bar (mic stays the main center button, camera smaller beside it): one tap opens a minimal full-screen camera, one tap on the shutter takes the photo, it is saved and the user returns right where he was (option: stay in camera to take several photos in a row, with a counter).
- ❌ Quick means fast and light: opens in under a second, saves a compressed photo (default medium quality, long side about 1600 px, small file size) instead of the highest quality. Photos are saved privately inside the app and linked to the day, listed in that day's files next to the voice recordings (grid of small thumbnails); tap to view full screen, swipe between photos, delete, share, add a short caption.
- ❌ Camera settings, available inside the app (settings and a small quick panel in the camera screen): quality (Low / Medium / High), default camera (back / front), flash (auto / on / off), grid lines, sound of the shutter on/off, "also save a copy to the phone gallery" (off by default). Also an option "use the phone's own camera app instead" so the user can use his device camera's own settings; the photo returned is then compressed and attached to the day the same way.
- ❌ Camera branches: camera permission denied (explain simply, offer the phone's camera app as alternative), camera busy or used by another app, phone call in progress, low storage, app interrupted while shooting, rotation and correct photo orientation, front camera mirroring, very dark photo, many photos in one day (50+, lazy-load thumbnails), shooting around midnight (day is decided by the target-day rule, not by the clock), deleting a photo that is being exported, restoring photos from a backup.
- ❌ Voice and photos together: the Day files section shows recordings and photos, newest first, with filters (All / Voice / Photos) and a count.
- ❌ Long recordings allowed; keeps recording when the screen locks (foreground service with notification).
- ❌ Branches: microphone permission denied, phone call or another app takes the microphone, low storage, recording stopped by the system, app killed mid-recording (keep what was recorded), headset connected or removed, very long recordings, playback while an alarm rings.
- ❌ FIXED top bar on every main screen (never scrolls away): today's date, a live clock, and a thin day-progress bar showing the percent of the day that has passed (for example 62%).
- ❌ Day timeline on the Day screen with an ARROW showing where the user is now, percent finished and time left. The passed part is shaded light grey. Sleep hours (set by the user in settings; defaults 23:00 and 06:30; can differ per weekday) are shaded dark/black. Wake time and waking hours stay bright until the arrow passes, then turn grey. Slots sit on the timeline at their times.
- ❌ Refresh every minute while the app is open and on resume. No background work.
- ❌ Branches: sleep time crossing midnight, wake time before bedtime logic, midnight rollover while the app is open, daylight-saving days (23 or 25 hours), phone time changed manually, 12h/24h format.
- ❌ Animation: mic gestures, progress bar, arrow glide. Weak-animation review.
</tasks>
<done_when>
- ❌ Take photos with the quick camera button; they appear under the right day, open full screen and are small in size.
- ❌ Record with each gesture; recordings appear under the right day and play back.
- ❌ The arrow and shading behave correctly, including after changing sleep hours in settings.
</done_when>
</step>

<step id="9" name="الشعلة والشخصيات والحركة (Streak flame, characters, animation polish)">
<streak_system>
<creative_freedom>The user does NOT want a fixed script. Be creative: many looks, animations and behaviors. Show him your idea list in simple words first, then build. All visuals are Nano Banana illustrations shaped as characters, animated with Lottie/Rive.</creative_freedom>
- ❌ Streak starts after 3 consecutive days of a habit (Duolingo-inspired, richer).
- ❌ Flame levels that grow with the streak (spark, normal, big, blazing, legendary), each with its own look.
- ❌ Freeze when a day is missed (ice flame / frozen character). Offer: limited freezes per month, earn freezes with perfect days, or a manual use button. Show clearly when a freeze is active and when it melts.
- ❌ Characters appear and disappear: a mascot shows up at milestones, cheers, sleeps, gets sad when a streak breaks, hides when nothing is happening, returns on a good day.
- ❌ The flame can fade, shrink to an ember, flicker, vanish and reappear (a small ember returns when the user starts again).
- ❌ Moods: happy, proud, sleepy, worried, frozen, celebrating.
- ❌ Milestones (3, 7, 14, 30, 60, 100 days): special animations and rewards. Confetti on a perfect day.
- ❌ Shown in habit rows, day header, month screen and widgets (widgets: static images only).
- ❌ Branches: streak across month and year boundaries, habit added mid-streak, habit deleted or archived, habit scheduled only on some days (missed day vs not-scheduled day), editing a past day that changes a streak (recalculate and animate sensibly), phone date changed, number habit reaching target late, several habits at the same milestone at once (queue celebrations, never stack them), many characters on screen (limit), freeze used twice in a row.
</streak_system>
<tasks>
- ❌ Build the flame/character system above with all art from Nano Banana (dark/light variants).
- ❌ Full animation pass over the whole app against the animation_system catalog and animation_branches; every animation rated in simple words (strong / ok / weak); weak ones rebuilt and reported.
- ❌ Test the Full / Lite / Off tiers and reduce-motion on the phone.
</tasks>
<done_when>
- ❌ Flame grows, freezes and melts; characters appear and disappear as described.
- ❌ App stays smooth in Full mode and still looks good in Lite mode.
</done_when>
</step>

<step id="10" name="التحليل والتصدير واللمسات الأخيرة (Stats, export, final polish)">
<tasks>
- ❌ Local monthly stats, no AI: completion rate, best and worst days and habits, streaks, weekday patterns, weak periods (slots or days with low completion) with plain-language conclusions in both languages.
- ❌ Monthly score chart (replaces the paper's 2–18 scale); goal completion shown as a small ring per month and per week.
- ❌ Month view marks good and bad days; opening a bad day shows its note and recordings.
- ❌ FLEXIBLE EXPORT screen: the user can export ANY period, as many times as he wants, each time with a different choice: today, a chosen day, a week (by week number), a month (pick any month), the whole year, a custom date range (from date to date), or everything. Quick presets plus a date-range picker. Also "pick specific days" (select days on a calendar).
- ❌ Choose what goes inside (all on by default): habits and checks, goals with steps, day notes, alarms and timers settings, stats, voice recordings, photos. Show an estimate of the file size before exporting, and a "light version without audio and photos" switch (text only) for AI models that cannot take big files.
- ❌ The export is ONE ZIP, shared via the Android share sheet (or saved to the phone), always complete for the chosen period: every day in the range includes ALL its material (notes, habits, goals, all voice recordings, all photos). Folder structure inside the ZIP: README.txt (explains everything in simple words), report.md (readable summary of the whole range: per-day table, notes, goals, stats, list of media per day), data.json (all structured data for the range), entries.csv, and a folder per day: days/2026-12-08/ containing note.md, audio/ (recordings named by time) and photos/ (named by time). Media names also appear inside data.json and report.md so an AI model can match them.
- ❌ Export history: a small list of previous exports (period, size, date) with re-share and delete; exports never change the app's data.
- ❌ Large exports: show progress with cancel, work in the background without freezing the app, split into several ZIP parts if the size is very large (user can choose the part size), and never lose data if cancelled.
- ❌ "Copy for AI" button: a ready prompt plus the report text.
- ❌ Full backup and restore to one local file (including recordings), and restore on another phone.
- ❌ Nightly summary notification with the day score (can be turned off).
- ❌ Copy last month's habits, slots and goals into a new month.
- ❌ Final full test of every step, every branch in known_branches, both languages, both themes, all animation tiers.
- ❌ Branches: empty period, range with only some days having data, huge export (many recordings and photos; show progress and size), export while recording or shooting, date range where start is after end, exporting a period that includes days that were edited just now, month with 28-31 days, a photo or audio file missing on disk (note it in the report, do not fail), duplicate file names, very long ZIP names, share target that cannot take big files, restore of a corrupted or older-version file, not enough storage, month with no data, stats with only a few days of data (say "not enough data yet" instead of fake conclusions).
</tasks>
<done_when>
- ❌ Export a single day, a week, a month and a custom range: each ZIP opens correctly and contains ALL notes, recordings and photos of every day in that period, with the right folder structure. Backup restores everything.
- ❌ Stats show sensible results after a few days of data and honest messages when data is thin.
</done_when>
</step>

</steps>

<data_model_summary>
Slot (id, name, time, order). Habit (id, name, type check|number, icon, color, slotId, order, active, createdAt, targetValue, numberPresets, scope dayOnly|fromDate|allMonth, startDate, endDate). DayEntry (date, habitId, done, numberValue, updatedAt). DayNote (date, text). Goal (id, scope month|week|day|open, periodKey, text, done, order, parentGoalId, pinned, color, archived, createdAt, carriedOverFrom). GoalStep (id, goalId, text, done, order, indent 0|1). Alarm (id, time, daysOfWeek or once, label, emoji, habitId optional, enabled, soundType system|file|recording, soundUri, backgroundImageUri, snoozeMinutes, snoozeCount, vibration, volume, gradualVolume, skipNext). Timer (id, durationMs, endTimestamp, state, soundUri, imageUri) and TimerPreset (durationMs). Stopwatch (startTimestamp, elapsedMs, running) and Lap (index, lapMs, totalMs). City (name, timeZoneId, order). VoiceNote (id, date, filePath, durationMs, createdAt). Photo (id, date, filePath, caption, width, height, sizeBytes, createdAt). Settings (camera quality, default camera, flash, shutter sound, save copy to gallery, use phone camera app, language, theme, motion tier, sleep time, wake time per weekday, first day of week, default slots). Streak is computed, not stored. All in private app storage; no preset habits: the user types all habits in the app.
</data_model_summary>

<known_branches>
- Calendar and time: first day of the week (Saturday / Sunday / Monday), week numbering rule, weeks crossing months and years, 28/29/30/31-day months, leap years, daylight-saving changes, timezone change while traveling, phone date changed manually, midnight while the app is open, 12h/24h, Western vs Arabic-Indic digits.
- Habits: habit deleted or archived with history, type changed from check to number, scope changes mid-month, same habit in two slots, very long names, 50+ habits, edit past days, check future days (allowed or locked), habits scheduled only on certain weekdays.
- Goals: very long goals, 100+ steps, nested depth beyond one level (limit to one, say so), goal moved between periods, carry-over twice, deleting a parent goal that has linked children, pinned and archived goals.
- Alarms and clock: silent/DND mode, calls, two alarms at once, battery killers, deleted sound or image, phone off, permission revoked later, alarm for archived habit, timers and stopwatch across reboot, time or timezone changed manually, daylight-saving days, cities with odd offsets.
- Camera and photos: permission, camera busy, low storage, orientation, front camera mirroring, many photos, midnight target-day rule, photos in backup and export.
- Audio: microphone permission, interruptions, low storage, app killed mid-recording, many recordings, large exports.
- Widgets: empty data, tiny/huge sizes, many widgets, language/theme change, restore from backup, launcher differences, widget added before first app launch.
- Screen and system: rotation (lock portrait is allowed), large font size and display zoom, small screens, foldables, dark/light switch while open, language switch while open, TalkBack and screen reader labels, color contrast, one-hand reach for main buttons, back gesture everywhere, app killed and restored by Android, update from an older version of the app (database migration without losing data).
- Data safety: crash during save, full storage, corrupt database (offer restore from backup), backup file from an older or newer version.
- Animation: see animation_branches.
</known_branches>

</prd>
