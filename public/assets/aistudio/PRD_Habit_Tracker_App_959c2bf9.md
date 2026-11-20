<prd version="4.0" name="عاداتي (Adaty)">

<how_to_work_with_the_user>
- The user does NOT understand code (vibe coding). NEVER show code, file names, logs, stack traces or technical terms in your replies to him unless he asks.
- Talk to him in simple Egyptian Arabic, short sentences, no filler. Explain what you did in plain words ("عملت شاشة الشهر"), not how.
- He works ONLY from a phone (no computer). Tell him in simple numbered steps how to install and test the app on his phone, every time something new is ready.
- Ask questions as short choices (A / B / C), one topic at a time. Never ask him technical questions; decide technical things yourself and say only the result.
- Work in THREE parts, in order. Finish and test one part fully before starting the next. After each part, report in plain words using ✅ (works) and ❌ (not working / not done), then wait for his OK.
- Before starting each part, write a short plan in simple words: what you will build and what technology you will use for each need (see tech_architecture), and why, in one line each.
- Do not invent features that are not in this file without asking. Where it says "be creative", use your imagination and show him the idea list first.
- ✅ = done, ❌ = not done. Every checklist item starts as ❌. Flip to ✅ only after testing.
</how_to_work_with_the_user>

<product>
<name>عاداتي (Adaty)</name>
<summary>Offline, local-only monthly habit tracker. Digital version of a printed monthly sheet (December 2026 first). Home-screen widgets in Google-Calendar style, real alarms per habit, Telegram-style daily voice notes, goals for month/week/day, streak flames with characters, a day timeline with sleep hours, monthly stats, and full data export (ZIP) for analysis by an external AI model.</summary>
<languages>Arabic (RTL) and German (LTR), switchable in settings. All UI text, dates and weekday names localized in both.</languages>
<platform>Android phone. Final decision: native Kotlin (see tech_architecture).</platform>
<constraints>
- No backend server, no cloud, no account, no external database. All data stays on the phone.
- Offline first. No AI features inside the app. No biometric or PIN lock.
- Light on battery, works on a low-end phone.
</constraints>
</product>

<tech_architecture>
<principle>Use the right tool per need, but do not add a language without a reason.</principle>
<decision>ONE main language: Kotlin (native Android). The real alarms, interactive widgets and background audio recording only work reliably with native Android. React Native or Flutter would still need Kotlin for these, creating two stacks and a bridge for no benefit.</decision>
<per_need>
- Screens, month grid, themes, RTL/LTR: Kotlin + Jetpack Compose (Material 3).
- Home-screen widgets: Kotlin + Jetpack Glance. No background service; update only on touch, date change and data change.
- Alarms: AlarmManager.setAlarmClock + BroadcastReceiver + full-screen activity. Works with the app closed.
- Voice recording: MediaRecorder (m4a) inside a foreground service; Telegram-style gestures with Compose pointer input.
- Local database: SQLite via Room. Small settings: DataStore.
- Animations (flame, mascot, confetti): Lottie or Rive. Static art from Nano Banana as WebP/PNG.
- Translations: Android string resources, Arabic and German, with RTL support.
- Export: ZIP + JSON + CSV + Markdown with plain Kotlin libraries.
- Light housekeeping (re-schedule alarms): WorkManager. No always-running service.
- Build: Gradle (Kotlin DSL), minSdk 26, latest target SDK.
- Not used: Python, JavaScript, C++, Firebase, any server. Add one only for a real, measured need and tell the user why in simple words.
</per_need>
</tech_architecture>

<source_sheet>
Printed monthly sheet: rows = days, columns = hours 7 to 22, chart scale 2 to 18, notes column, Fridays yellow. Months Oct, Nov, Dec 2026. Mapping: rows → day cells; hour columns → day-part slots (not a per-hour checklist); chart scale → automatic monthly score chart; notes column → day note + voice recordings; Friday keeps its own accent color. Do not copy the paper; convert it into clean professional design.
</source_sheet>

<day_structure>
- A day has ordered slots. Defaults: Start of day (about 07:00), Midday (about 12:00), End of day (evening). Names and times editable; slots can be added, renamed, reordered, deleted.
- Every habit belongs to a slot. The user can add a new habit to any slot at any time, even mid-month, choosing: (a) this day only, (b) from today onward, (c) every day of the month. Past days stay unchanged.
- Order of habits inside a slot is set by the user (drag).
</day_structure>

<design>
- Style: playful, childlike, game-like, fun animations, rounded shapes, friendly bright colors, mascot, sound and haptic feedback on check. Still polished and professional. Goals/lists stay compact and small (see goals_ui): playful in art and motion, not in oversized layout.
- BOTH dark and light themes (plus follow-system).
- Clear, good-looking fonts for Arabic and German, for habit names and months.
- Friday has a distinct accent color.
- Art: use the Nano Banana image model (Gemini image generation) to create all illustrations and aesthetic assets (mascot poses, flame levels, icons, backgrounds, empty states, alarm backgrounds). Generate at build time and bundle inside the app so it works offline. If the builder cannot generate images, ask the user.
</design>

<!-- ===================================================== -->
<part id="1" name="الأساس + المنبهات (Core + Alarms)">
<goal>A working app where the user creates habits and goals, checks them, sees months/weeks/days, in both languages and both themes, with real alarms. Hard item of this part: alarms. Easy items: screens, goals, settings.</goal>

<data>
- ❌ Slot: id, name, time, order.
- ❌ Habit: id, name, type (check | number), icon, color, slotId, order, active, createdAt, targetValue (optional), numberPresets, scope (dayOnly | fromDate | allMonth), startDate, endDate.
- ❌ DayEntry: date, habitId, done, numberValue (optional), updatedAt.
- ❌ DayNote: date, text.
- ❌ Goal: id, scope (month | week | day), periodKey (2026-12, 2026-W49, 2026-12-08), text, done, order, parentGoalId (optional), createdAt, carriedOverFrom (optional).
- ❌ Reminder: habitId, time, daysOfWeek, enabled, soundType (system | file | recording), soundUri, backgroundImageUri, snoozeMinutes.
- ❌ Settings: language, theme, sleep time, wake time, default slots.
- ❌ All stored locally (SQLite in private app storage). No preset habits: the user types all December habits inside the app and can edit them any time.
</data>

<habits>
- ❌ Habits manager: add, edit, reorder, archive, delete; set type, slot, icon, color, presets, reminder.
- ❌ Check habit: tap = done (cell fills black with a check), tap again = undo. Saved instantly.
- ❌ Number habit (example: push-ups today): tap opens a chooser with preset numbers; pick one OR type a custom number by hand. Presets editable per habit.
- ❌ Day score = share of habits completed that day (number habits count at target, or any value if no target).
- ❌ Undo for accidental taps; confirmation before deleting.
</habits>

<goals>
- ❌ Three levels: Month goals (under the month), Week goals (under each week, weeks by week number), Day goals (inside each day). Free text, any number.
- ❌ Optional link: week goal → month goal, day goal → week goal; the parent shows small progress (2/3).
- ❌ Tap to mark done, edit, delete, reorder. Carry-over of unfinished goals at the end of a week/month (user confirms).
- ❌ Compact professional look: slim collapsible section under the month grid (collapsed = one line with done/total + thin bar); week section at top of the week screen; day goals section on the day screen (above or below habits, set in settings). Rows about 40dp, small text, tiny checkbox, thin progress bars, quick one-line add (Enter adds and keeps the field open), swipe to delete, long-press to drag/link/move. Small empty states.
</goals>

<screens>
- ❌ Month screen: Google-Calendar-style grid, week numbers on the left, day cells show state (good / mixed / bad), small habit marks, arrows/swipe to change month, month picker listing days with good and bad days marked.
- ❌ Day screen: slots with habits, number chooser, add habit to this day, day goals, day note.
- ❌ Week screen: opened by tapping the WEEK NUMBER. Week goals at top, 7 days below.
- ❌ Settings: language (Arabic/German), theme, sleep time and wake time (user sets freely; defaults 23:00 and 06:30; can differ per weekday), slots, permissions status.
- ❌ Bottom bar like Google Calendar (space left for the mic button added in Part 2).
</screens>

<alarms>
- ❌ Real alarms (exact, survive Doze), ring when app closed or phone asleep.
- ❌ Re-schedule after reboot, time change, timezone change, app update.
- ❌ Alarm screen over the lock screen with the user's chosen background image, habit name, Done / Snooze / Dismiss.
- ❌ Sound options: (1) any audio file from the phone, (2) record a custom sound inside the app, (3) built-in system sounds.
- ❌ Background image per reminder from the gallery.
- ❌ Permission requests explained in simple words (notifications, exact alarms, full-screen, microphone, battery guidance); handle "no" gracefully.
- ❌ Foreground service only while an alarm rings or audio records.
</alarms>

<done_when>
- ❌ Create habits and goals, check them, close and reopen: everything is saved.
- ❌ Switch Arabic ↔ German and dark ↔ light: everything renders correctly (right-to-left too).
- ❌ Set an alarm, restart the phone: it still rings with the chosen sound and image.
- ❌ Works in airplane mode.
</done_when>
</part>

<!-- ===================================================== -->
<part id="2" name="الودجتس + الصوت + اليوم (Widgets + Voice + Day timeline)">
<goal>Home-screen widgets, the Telegram-style mic and the day timeline. Hard item: widgets. Medium: voice. Easy: clock/timeline.</goal>

<widgets>
<expectation>Feel like the Google Calendar widget on the home screen. Build the closest possible version within Android's limits.</expectation>
<list>
1. ❌ Month calendar (Google Calendar style): week numbers left, today highlighted, Fridays accented, cells colored by state, previous/next arrows, plus button. Tap a day: opens that day in the app. Tap a week number: opens that week.
2. ❌ Habits (today): habits grouped by slot. Tap a habit: turns black with a check and saves immediately without opening the app; tap again to undo. Number habits: tap opens a small chooser (presets + type a number) over the home screen, then returns. Shows the streak flame as a static image.
3. ❌ Month goals: current month's goals as a compact checklist with a thin progress bar; arrows switch month; tap a checkbox to mark done and save immediately; tap the title to open the month.
4. ❌ Week goals: current week's goals (week number in header), arrows switch week, checkbox marks done, tap header opens the week.
</list>
<optional><open_question>Optional 5th large widget: month grid on top + goals underneath. Ask the user.</open_question></optional>
<rules>
- Each widget is independent, resizable, appears in the Android widget picker with its own name and a preview image, can be added multiple times.
- All share the same local data and refresh together after any change. Follow light/dark theme. Compact professional layout.
- Battery: widgets are NOT always running. No background service, no polling. They update only on user touch, date change and data change.
- Limits to be honest about: no free swipe to change months (use arrows, like Google Calendar), no continuous animation, no moving arrow, characters are static images. Month cells are small, so checking habits happens in the Habits widget, not by tapping tiny marks.
</rules>
</widgets>

<voice>
- ❌ Telegram-style mic button in the bottom bar: press and hold = recording; release = stop and save; while holding, slide up = lock recording (keeps going hands-free; tap stop to finish and save); slide left = cancel and discard; very short tap = hint only, nothing saved. Live timer, pulsing mic, waveform.
- ❌ Each recording is saved as a file linked to the current day and shown inside that day's files.
- ❌ Long recordings allowed; keeps recording when the screen locks (foreground service with a notification).
- ❌ Play, rename, delete, list per day.
</voice>

<day_timeline>
- ❌ Top bar (like Google Calendar): today's date and a live clock showing the current time (updates only while the screen is visible).
- ❌ On the day screen: a timeline of the day with an ARROW showing where the user is now, plus percent of the day finished and time left.
- ❌ The part the arrow has passed is shaded light grey.
- ❌ Sleep hours (from settings) are shaded dark/black. Wake time and waking hours stay bright and clear until the arrow passes, then turn grey.
- ❌ Slots sit on the timeline at their times.
- ❌ Arrow refreshes every minute while the app is open and on resume. No background work. A compact version also appears in the month screen header.
</day_timeline>

<done_when>
- ❌ All 4 widgets can be added to the home screen and show the same data as the app.
- ❌ Check a habit from the Habits widget: it saves and appears in the app. Same for goals.
- ❌ Widgets still work after restarting the phone.
- ❌ Recording works with all gestures; recordings appear in the right day.
- ❌ Arrow and shading behave correctly, including sleep hours changed in settings.
</done_when>
</part>

<!-- ===================================================== -->
<part id="3" name="الشعلة + التحليل + التصدير + اللمسات الأخيرة (Flame + Stats + Export + Polish)">
<goal>The fun layer, the insights and the data export, then final polish. Hard item: flame/characters system with art. Easy items: stats, export, backup, polish.</goal>

<streak_system>
<creative_freedom>The user does NOT want a fixed script. Be creative: many looks, animations and behaviors. Show him your idea list in simple words first, then build. All visuals are illustrations (Nano Banana) shaped as characters, animated with Lottie/Rive.</creative_freedom>
- ❌ Streak starts after 3 consecutive days of a habit (Duolingo-inspired, richer).
- ❌ Flame levels that grow with the streak (spark, normal, big, blazing, legendary), each with its own look.
- ❌ Freeze when a day is missed (ice flame / frozen character). Offer options: limited freezes per month, earn freezes with perfect days, or a manual use button. Show clearly when a freeze is active and when it melts.
- ❌ Characters appear and disappear: a mascot shows up at milestones, cheers, sleeps, gets sad when a streak breaks, hides when nothing is happening, returns on a good day.
- ❌ The flame can fade, shrink to an ember, flicker, vanish and reappear (a small ember returns when the user starts again).
- ❌ Moods: happy, proud, sleepy, worried, frozen, celebrating.
- ❌ Milestones (3, 7, 14, 30, 60, 100 days): special animations and rewards. Confetti on a perfect day.
- ❌ Shown in habit rows, day header, month screen and widgets (widgets: static images only).
- ❌ Keep animations light for battery and low-end phones.
</streak_system>

<stats>
- ❌ Local monthly stats, no AI: completion rate, best and worst days and habits, streaks, weekday patterns, weak periods (slots or days with low completion) with plain-language conclusions.
- ❌ Monthly score chart (replaces the paper's 2–18 scale).
- ❌ Goal completion shown as a small ring per month and per week.
- ❌ Month view marks good and bad days; opening a bad day shows its note and recordings.
</stats>

<export>
- ❌ One-tap export of everything (or a chosen month/range) into ONE ZIP file shared via the Android share sheet, so the user can send it to any AI model.
- ❌ ZIP contains: data.json (habits, slots, entries, goals, notes, reminders, stats), entries.csv, report.md (readable summary, per-day table, notes, goals, stats), an audio folder with all voice recordings named by date and time, README.txt explaining the structure.
- ❌ "Copy for AI" button: a ready prompt plus the report text.
- ❌ Full backup and restore to one local file.
</export>

<polish>
- ❌ Permissions and first-run guide in simple words, in both languages.
- ❌ Nightly summary notification with the day score (can be turned off).
- ❌ Copy last month's habits, slots and goals into a new month.
- ❌ Smooth scrolling, no crashes, correct RTL/LTR in both themes.
- ❌ Final full test of everything in all three parts.
</polish>

<done_when>
- ❌ The flame grows, freezes, characters appear and disappear as described.
- ❌ Stats and conclusions show sensible results after a few days of data.
- ❌ Export ZIP opens correctly, contains all data and all recordings.
- ❌ Backup and restore works.
</done_when>
</part>

<open_questions>
1. Optional 5th widget (month grid + goals). Default: not built.
2. Freeze style for the flame: let the builder propose options.
3. Default sleep 23:00 and wake 06:30 are confirmed; slot names Start of day / Midday / End of day are confirmed.
</open_questions>

</prd>
