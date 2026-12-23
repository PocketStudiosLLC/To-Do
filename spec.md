# To-Do — Product & Technical Spec

> **Status:** v0.4 · round-2 feedback built (see §11 and §13) · **Platform:** Android · **Name:** "To-Do"
>
> Anything marked **[ASSUMPTION]** has not been confirmed yet. See [§12 Open Questions](#12-open-questions).
> Look, theme system and tech stack follow PocketStudiosLLC's **Gym** app so the two feel like one family.

---

## 1. Overview

To-Do is an offline-first Android app with three sections:

1. **To-Do list** (home screen): tasks shown as tiles, each with a checkbox. When you complete a task, its tile collapses up into a "Completed" group at the top of the screen. Tasks can have **due dates**, and you can keep **multiple lists** (Home, Work, Groceries…).
2. **Reminders**: time-based reminders. A reminder can either **notify you**, or **send a text message to someone at a set time** (for example "Remind wife to grab breakfast" sends her that text at 7:30 AM).
3. **Notes**: quick free-form notes.

A **Calendar** button is always in the top bar. It opens a month view. Tapping a day shows that day's reminders and tasks due that day, and lets you add a new reminder for that date. A **home-screen widget** and an optional **daily summary** notification are also part of v1.

### 1.1 Goals
- Adding a task takes as few taps as possible: open the app, type, done.
- Checking off a task is satisfying and gets it out of the way at once.
- Reminders fire on time, including after the phone reboots, and message reminders actually reach the other person.
- Planning a day ahead is easy from the calendar.
- Data is portable through export and import, as in Gym.

### 1.2 Non-Goals (v1)
- Accounts, cloud sync, sharing lists with other people.
- Syncing with Google Calendar or other calendars.
- Messaging through WhatsApp, Signal and similar apps. v1 uses SMS only (see §12).
- Rich-text notes, images in notes, or note folders.
- Wear OS, tablet layouts.

---

## 2. Glossary

| Term | Meaning |
|---|---|
| **List** | A named group of tasks, e.g. "Home", "Work" or "Groceries". There is always at least one list, "My To-Dos". |
| **Task** | One item in a list: an objective (title), an optional detail line, an optional due date and a done state. |
| **Completed group** | The collapsible section at the top of the To-Do list that holds the tasks you've checked off. |
| **Reminder** | Something scheduled for a date and time. Its type is **Notify** or **Message**. |
| **Notify reminder** | Shows a notification on this phone at the set time. |
| **Message reminder** | Sends an SMS to a chosen contact at the set time. |
| **Recipient** | The contact a message reminder goes to (name and phone number). |
| **Note** | A title plus body text. Saved automatically. |

---

## 3. Navigation & Screen Map

```
App launch
  └── To-Do List (home)
        Top bar:  [My To-Dos ▾]                [📅 Calendar] [⚙ Settings]
        List chips: (My To-Dos) (Home) (Work) (Groceries) (+)
        Body:     ▸ Completed (3)          ← collapsed group, pinned to top
                  ☐ Buy groceries
                  ☐ Call the plumber
                  ☐ Renew registration
        FAB (+):  New task
        Bottom nav:  [✓ To-Do]  [⏰ Reminders]  [📝 Notes]

  ├── Reminders tab
  │     ├── Today / Upcoming / Past groups
  │     └── FAB (+) → New Reminder sheet (Notify | Message)
  ├── Notes tab
  │     ├── Note list (pinned first), search
  │     └── FAB (+) → Note editor
  ├── Calendar (from top bar on every tab)
  │     ├── Month grid, swipe for prev/next month
  │     └── Tap day → Day sheet: that day's reminders + "Add reminder"
  └── Settings (from top bar)
        └── Theme, accent color, lists, daily summary, export/import, message defaults
  └── Home-screen widget (outside the app): today's to-dos with checkboxes
```

**[ASSUMPTION]** The bottom navigation has 3 tabs and the Calendar sits in the top bar, so it can be reached from every tab, as the brief asks for "a calendar button".

---

## 4. Screens

### 4.1 To-Do List (Home)

The app always opens here, on the list you used last.

**Lists**
- A row of chips under the top bar switches between lists. The title in the top bar ("My To-Dos ▾") opens the same switcher as a menu.
- **(+)** creates a list. Long-press a chip to rename, reorder or delete the list. Deleting a list asks for confirmation and deletes its tasks.
- **[ASSUMPTION]** Each list can have its own color dot, picked from the 8 accent presets. Every list gets the same Completed group behavior.
- **[ASSUMPTION]** There is no "All lists" view in v1. The calendar and the widget combine tasks from every list.

**Task tile**
- A full-width rounded card (Material 3 `surfaceContainer`) holding:
  - a **checkbox** on the left (48dp touch target),
  - the **objective** text (1–2 lines, then truncated with an ellipsis),
  - an optional second line in smaller, muted text showing the detail and/or **due date**, shown only when set. The due date reads "Today", "Tomorrow", "Fri" or "Jan 4", and turns **red when the task is overdue**.
- Tap the tile body to open Edit Task. Tap the checkbox to complete the task.

**Completing a task (core interaction)**
1. You tap the checkbox. It fills with the accent color and a check draws in (~150 ms). The title gets a strikethrough.
2. After a short beat (~350 ms, long enough to undo by tapping again), the tile **shrinks in height and slides up** into the **Completed group** at the top of the list. The remaining tiles move up to close the gap (Compose `animateItem()`).
3. The Completed group header updates its count: `▸ Completed (4)`.
4. A snackbar shows **"Task completed · Undo"** for 4 seconds.

**Completed group**
- It is always the first item in the list. It is **collapsed by default** and shows only its header with the count.
- Tap the header to expand it and see the completed tasks (struck through, muted, newest first). Tap again to collapse it.
- Unchecking a completed task moves it back to the active list, in its original position.
- **Completed tasks are cleared automatically every day at midnight** (local time). The clearing job is a WorkManager periodic job, plus a check when the app starts in case the job was missed. Cleared tasks are deleted.
- The group's overflow menu also has **"Clear completed now"**.
- **[ASSUMPTION]** Undo is still available until midnight: uncheck a task in the Completed group to bring it back.
- The group is hidden when nothing is completed.

**Active tasks**
- Order is manual. Long-press and drag a tile to reorder it. New tasks go to the bottom.
- **[ASSUMPTION]** An overflow option, "Sort by due date", puts overdue tasks first, then tasks due today, then later dates, then tasks with no date.
- Swipe a tile left to delete it, with an Undo snackbar.

**Adding a task**
- The FAB opens a bottom sheet with one text field already focused and the keyboard up. Press **Enter** to save, and the sheet stays open for the next task, so you can add several in a row. Swipe down to close it.
- The sheet has a **"📅 Due"** chip (Today / Tomorrow / pick a date) and a **"⏰"** chip. The ⏰ chip turns the task into a reminder too: it creates a linked Notify reminder at a time you pick.
- The task is added to whichever list is showing.

**Empty state:** a centered illustration of the app glyph, with "Nothing to do. Tap + to add a task."

### 4.2 Edit Task (bottom sheet)
- Objective (required), detail (optional), due date (optional), and which list it belongs to (move it between lists).
- Delete button.
- If the task has a linked reminder, it shows as a chip. Tap the chip to edit the reminder.

### 4.3 Reminders Tab

**List**
- Grouped as **Today**, **Upcoming** (by date) and **Past** (collapsed, last 30 days).
- Each row shows the time, the title, and a type icon: 🔔 Notify or 💬 Message. Message rows also show the recipient's name, e.g. "→ Wife".
- A failed message shows a red ⚠ and a **Retry** action (see §7.3).
- Swipe left to delete. Tap a row to edit it.

**New / Edit Reminder sheet**

| Field | Notes |
|---|---|
| Type | Segmented button: **Notify me** · **Send message** |
| Title | E.g. "Grab breakfast". For Message reminders, the title is the default message text. |
| Date | Defaults to today, or to the day tapped in the Calendar. |
| Time | Material 3 time picker. |
| Repeat | None · Daily · Weekdays · Weekly · Monthly · **[ASSUMPTION]** Custom days of the week |
| *Message only:* Recipient | Pick from Contacts (`ACTION_PICK`) or type a number. **[ASSUMPTION]** The 5 most recent recipients are shown as chips, e.g. "Wife". |
| *Message only:* Message text | Pre-filled from the title, editable, with a live SMS character counter. |
| *Message only:* Delivery | **Send automatically** or **Ask me first** (see §7.2). The default comes from Settings. If the SMS permission isn't granted, "Send automatically" is greyed out, with a "Grant permission" link. |

**Example:** Type = Send message · Recipient = Wife · Text = "Don't forget to grab breakfast ❤️" · 7:30 AM · Weekdays.

### 4.4 Notes Tab
- A list of note cards showing the title, a 2-line preview of the body and when it was last edited. Pinned notes come first.
- **[ASSUMPTION]** A list layout by default, with a list/grid toggle in the top bar.
- A search field at the top filters by title and body.
- **Editor:** full screen, with a title field and a body field. **Autosaves** on every change (debounced 500 ms) and when you leave the screen, so there is no Save button. The overflow menu has Pin, Delete and Share (an Android share sheet with the text).
- **[ASSUMPTION]** Typing `- ` or `[ ] ` at the start of a line turns it into a bullet or a checklist line (plain-text markdown-lite).

### 4.5 Calendar
- Opened from the 📅 button in the top bar. It is a full screen with a back arrow.
- A **month grid** with a header such as "December 2026" and ‹ › arrows. You can also swipe horizontally to change months (`HorizontalPager`).
- Today is ringed in the accent color.
- Days that have reminders show **dots** under the number: an accent dot for Notify reminders and a secondary-color dot for Message reminders, up to 3 dots.
- Days with tasks due (from any list) show a dot in a neutral color, alongside the reminder dots.
- **Tap a day** to open a **Day sheet** listing that day's reminders and the tasks due that day (with checkboxes, labelled by list). It has two buttons: **"+ Add reminder"**, which opens §4.3 with the date pre-filled, and **"+ Add task"**, which adds a task due that day.
- A "Today" button jumps back to the current month.

### 4.6 Settings
- **Appearance:** Dark (default) or Light mode, and **8 accent colors**, using the same presets as Gym (Blue default, Teal, Green, Orange, Red, Pink, Purple, Amber).
- **Messages:** the default delivery mode (Auto / Ask me first) and an optional signature, e.g. "— sent by To-Do". The signature is off by default.
- **Lists:** rename, reorder, set colors, delete.
- **Daily summary:** on/off (**[ASSUMPTION]** off by default), and the time (default 7:00 AM).
- **Notifications:** a shortcut to the system notification settings, and status checks for the exact-alarm and SMS permissions.
- **Data:** Export and Import (§8).
- About: the version number.

### 4.7 Home-Screen Widget
- Built with **Jetpack Glance**, and resizable from 2×2 up to 4×4.
- It shows **today's to-dos**: tasks due today or overdue from every list, followed by tasks with no due date from the list you last used. The header reads "Today · 5".
- Each row has a working **checkbox**. Tapping it completes the task without opening the app (a Glance `ActionCallback`), and the task disappears from the widget.
- Tapping a task title opens the app on that task's list. A **(+)** button in the header opens the app's Add Task sheet.
- **[ASSUMPTION]** The widget's style follows the app theme (dark or light, accent color). It updates whenever tasks change, and at midnight after the auto-clear.

### 4.8 Daily Summary Notification
- Once a day at the time you choose, a notification like this appears: **"Good morning: 4 to-dos (1 overdue) and 2 reminders today."**
- Expanded, it lists up to 5 items. Tapping it opens the To-Do list.
- It is skipped on days when nothing is due and no reminders are scheduled.
- It uses an exact alarm like other reminders (§7.1), with its own notification channel so it can be muted on its own.

---

## 5. Theming
- Built with Material 3 and a hand-built color scheme. **The tonal values are copied from Gym's `Theme.kt`** so both apps match exactly.
- The dark background is `#121212`, the same as Gym's `windowBackground`, and there is a light mode option.
- **Decided:** the default accent is the **icon's lavender `#8B85FF`**. It is a 9th preset, "Lavender", and in dark mode it is the primary color itself, so the app matches its icon. The 8 Gym presets remain available.
- **[ASSUMPTION]** System font (Roboto). Large titles on each tab, 16dp gutters, 12dp tile corner radius.
- Motion: the completion collapse in §4.1 is the app's signature animation and needs to be smooth at 120 Hz.

---

## 6. Data

### 6.1 Data Model (Room)

```kotlin
@Entity data class TaskList(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: ThemeColor? = null,
    val position: Int,
)

@Entity(foreignKeys = [ForeignKey(TaskList::class, ["id"], ["listId"], onDelete = CASCADE)])
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    val title: String,
    val detail: String? = null,
    val dueDate: LocalDate? = null,       // stored as epochDay
    val position: Int,                    // manual sort order of active tasks
    val completedAt: Instant? = null,     // null = active
    val reminderId: Long? = null,
    val createdAt: Instant,
)

enum class ReminderType { NOTIFY, MESSAGE }
enum class Repeat { NONE, DAILY, WEEKDAYS, WEEKLY, MONTHLY, CUSTOM }
enum class Delivery { AUTO, CONFIRM }
enum class SendStatus { PENDING, SENT, DELIVERED, FAILED, CANCELLED }

@Entity data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: ReminderType,
    val title: String,
    val triggerAt: LocalDateTime,         // next fire time, local wall clock
    val zoneId: String,                   // so time-zone changes keep "7:30 AM local"
    val repeat: Repeat = Repeat.NONE,
    val customDays: Int = 0,              // bitmask Mon..Sun for CUSTOM
    val recipientName: String? = null,
    val recipientPhone: String? = null,   // E.164 when possible
    val messageText: String? = null,
    val delivery: Delivery = Delivery.AUTO,
    val enabled: Boolean = true,
)

@Entity data class ReminderLog(           // one row per firing, powers "Past" + retry
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reminderId: Long,
    val firedAt: Instant,
    val status: SendStatus,
    val error: String? = null,
)

@Entity data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val pinned: Boolean = false,
    val updatedAt: Instant,
)
```

Notes get a full-text index (FTS4) for search.

### 6.2 Preferences (DataStore)
`themeMode`, `themeColor`, `defaultDelivery`, `messageSignature`, `completedExpanded` (whether the Completed group was last left open), `notesLayout`, `lastListId`, `dailySummaryEnabled`, `dailySummaryTime`, `lastAutoClearDate`.

---

## 7. Reminders, Notifications & Messaging

### 7.1 Scheduling
- Uses `AlarmManager.setExactAndAllowWhileIdle()` (and `setAlarmClock()` for Message reminders, so Doze cannot delay them).
- Permissions: `POST_NOTIFICATIONS` (Android 13+) and `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`. The app asks for these the first time you create a reminder, and explains why before asking.
- A `BOOT_COMPLETED` and `TIME_SET` / `TIMEZONE_CHANGED` receiver reschedules every enabled reminder.
- Repeating reminders work out their next `triggerAt` after each firing.

### 7.2 Message reminders: how sending works

**Decision: both modes are supported.** Each message reminder sends automatically when possible, and falls back to tap-to-send when it isn't.

| Mode | What happens at the set time | Trade-off |
|---|---|---|
| **Auto-send** (default) | `SmsManager.sendTextMessage()` sends the text in the background. You get a quiet notification: "Sent to Wife: Don't forget to grab breakfast ❤️". | Needs the `SEND_SMS` permission. **The Google Play Store only allows that permission for default SMS apps**, so this mode is fine for a sideloaded or personal build but would block a Play Store release. |
| **Ask me first** | A high-priority notification: "Text Wife: Don't forget…" with **[Send]** and **[Snooze 10m]** buttons. Send uses `SmsManager` (if granted) or opens the SMS app with the text pre-filled (`ACTION_SENDTO smsto:`). | Allowed on the Play Store and needs one tap. |

**How this is implemented:** two build flavors.
- **`full`** (sideloaded or personal): declares `SEND_SMS`. Auto-send is the default. If you deny the permission at runtime, every reminder falls back to Ask me first, and Settings shows a "Grant SMS permission" banner.
- **`play`** (Play Store): has no `SEND_SMS` in its manifest, so it passes Play policy. Only **Ask me first** is offered, and the Send button opens the SMS app pre-filled.

Shared code checks `hasSmsPermission()` when the reminder fires, so a reminder that was set to Auto still works, as Ask me first, if the permission has been revoked since.

### 7.3 Delivery feedback
- Sent and delivered `PendingIntent`s update `ReminderLog.status`.
- If sending fails (no signal, airplane mode), the app shows a notification: "Couldn't text Wife. Retry?" It also retries automatically once after 5 minutes, using WorkManager with a network constraint.

---

## 8. Export & Import
- Same approach as Gym: a `.zip` holding `todo.json` (tasks, reminders, notes, preferences) and a schema version, saved through the Storage Access Framework.
- Import offers **Replace** or **Merge**. After import, all reminders are rescheduled.
- Android Auto Backup is on as a fallback.

---

## 9. Technical Stack

| Area | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Navigation | Navigation Compose, bottom `NavigationBar`, `HorizontalPager` for calendar months |
| Lists / animation | `LazyColumn` with `animateItem()`; custom collapse with `AnimatedVisibility` and `animateContentSize` |
| Persistence | Room (SQLite, FTS4 for notes) + DataStore Preferences |
| Scheduling | AlarmManager (exact) + WorkManager (retries, midnight auto-clear) |
| Widget | Jetpack Glance (`GlanceAppWidget`) |
| Build flavors | `full` (with `SEND_SMS`) and `play` (without it), see §7.2 |
| Messaging | `SmsManager`; `ACTION_SENDTO` fallback; Contacts picker (no `READ_CONTACTS` needed) |
| Calendar grid | Hand-built Compose grid using `java.time` (no library) |
| Min / Target SDK | minSdk 26 (Android 8.0) / targetSdk latest stable, the same as Gym |
| Build | Gradle, JDK 17 pinned in `mise.toml`, the same as Gym |

Package: **[ASSUMPTION]** `com.pocketstudios.todo`.

---

## 10. App Icon

**Reference:** the icon Gym actually uses is `iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png` on Gym's `ios` branch. The blue `#1E88E5` XML on `main` is a placeholder. The real icon's style, measured from that file:

| Property | Value |
|---|---|
| Background | Dark navy **`#1F1D3A`**, full bleed |
| Glyph color | Lavender **`#8B85FF`** |
| Line style | Outlined shapes with a uniform stroke of **~42px on a 1024 canvas** (~4%), rounded corners, round joins |
| Glyph size | About 65% of the icon width, centered |

The glyph is **4 bullet points on the left and a checkmark on the right**, built from version **A (Blocks)** of the first round. **Chosen: A1 (Solid)**, now in `app/src/main/res/drawable/ic_launcher_foreground.xml`, which is also used as the Android 13+ themed (monochrome) icon. There are three variations for feedback, in `design/icons/`:

| | Variation | Description |
|---|---|---|
| **A1** | Solid (`icon-a1-solid`) | 4 solid rounded-square bullets and a bold checkmark drawn as a single line. Reads best at small sizes. |
| **A2** | Outline (`icon-a2-outline`) | Hollow bullets and a **hollow checkmark**, both drawn with Gym's 42px outline stroke. The closest match to the hollow dumbbell plates. |
| **A3** | Mixed (`icon-a3-mixed`) | Hollow bullets like A2, with a checkmark drawn as a single line like A1. The bullets read as "boxes", and the check is the strong focal point. |

Files:
- `icon-*.svg` / `icon-*.png`: 1024px masters, full bleed, usable directly as the iOS `AppIcon.png`.
- `ic_launcher_foreground_*.xml` + `ic_launcher_background.xml`: Android adaptive-icon layers. The glyph is scaled to 70% to fit inside the 66dp safe zone.
- `icon-comparison.png`: the three variations next to Gym's icon (iOS mask). `icon-comparison-android.png`: the three on a circular Android mask.
- `v1-blue/`: the first round (A/B/C on blue), kept for reference.
- To regenerate after changing the geometry: `python3 scripts/gen_icons.py design/icons`.

---

## 11. Milestones & Build Status

| # | Milestone | Status |
|---|---|---|
| M1 | To-Do list: lists, tasks with due dates, completion collapse animation, Completed group, midnight auto-clear, undo | ✅ Built. **Drag-to-reorder not yet built.** New tasks go to the bottom; "Sort by due date" is in Settings. |
| M2 | Reminders (Notify): CRUD, exact alarms, reschedule on boot/time change, repeats | ✅ Built and tested on an emulator (fires on time, one-shot switches off). |
| M3 | Message reminders: contact picker, SMS, delivery status, Ask-me-first, retry | ✅ Built. Auto-send tested on an emulator: Sent, then Delivered; the weekday repeat moved to the next day. Retry is manual (notification or list); the automatic 5-minute retry is not built yet. |
| M4 | Calendar: month grid, dots, Day sheet, add reminder/task for a day | ✅ Built. |
| M5 | Notes: list/grid, editor with autosave, search, pin, list syntax | ✅ Built. Search uses `LIKE` rather than FTS4 (fine at personal scale). |
| M6 | Widget & daily summary | ✅ Built. The Glance widget compiles but **hasn't been placed on a home screen yet**. |
| M7 | Settings & data: theming, export/import, icon, `full`/`play` flavors | ✅ Theming, icon and flavors built (the `play` APK has no `SEND_SMS`, verified). **Export/import not built yet.** |

How it differs from the text above:
- The midnight auto-clear uses an AlarmManager alarm plus a check when the app starts, not WorkManager.

---

## 13. Round 2 changes (2026-12-22)

These change the earlier sections where they disagree.

- **Tabs swipe** (HorizontalPager): finger left → next tab (To-Do → Reminders → Notes), finger right → back. To-Do is first. Same direction as Gym. The bottom bar still works.
- **No swipe-to-delete**, since horizontal swipes change tabs. Long-press a task or reminder for a menu (Edit, Mark done/not done, Delete). Delete keeps its Undo snackbar.
- **The + button** opens a menu on every tab: **To-Do**, **Reminder**, **Note**. Tap the scrim or press Back to close it.
- **Calendar** is a grid of boxes. Each day box lists up to 3 items as colored labels (lavender for reminders, teal for messages, gray for tasks), then "+N more". Future dates of repeating tasks are included. Today's number is filled with the accent color.
- **Day sheet buttons** are both filled, the same size, and read "+ Reminder" and "+ Task".
- **Repeats** for reminders *and tasks*: Doesn't repeat · Daily · Every weekday · Weekly on ‹that weekday› · Monthly on the ‹that date› · **Every X days** (2–365, with − / + buttons) · Custom days of the week. Wording follows the chosen start day, so adding from the calendar reads "Weekly on Friday".
- **Repeating tasks**: the rule starts from the due date. Picking a repeat without a due date starts it today. Checking one off moves it to Completed and creates the next occurrence (after its due date and after today) in its place. Unchecking or Undo removes that next occurrence again.
- **Note categories**: a chip row under the search field (All · categories · + Category) filters the list. **Long-press a note and drag it onto a category** to file it; dropping on "All" removes its category. Long-press a category to rename or delete it (its notes are kept). The note editor's top bar has a category picker, so a category can be set when the note is created.
- **Background → Transparent** (Settings › Appearance) is the **default**, ported from Gym: the window shows the phone's wallpaper (`FLAG_SHOW_WALLPAPER`, no permission needed), page backgrounds go clear, and cards, bars and sheets turn see-through (55–92% opacity). The app clears its own background each frame to avoid ghosting on some devices. Unlike Gym, there's no "upload a picture" option.
- **To-Do order** (always on; the "Sort by due date" setting is gone): **Today** (due today, plus overdue in red) first, then **Upcoming** (future dates, soonest first), then a divider line and **No deadline** (tasks without a date, in the order added). Section labels only appear when more than one section has tasks. Within a section, earlier dates come first, then the order added.
- **Database v2** migration adds `task.repeat/customDays/interval/followUpId`, `reminder.interval`, `note.categoryId` and the `note_category` table. Existing data is kept (tested by upgrading a v1 database).

## 14. Round 3 changes (2026-12-22)

These change the earlier sections where they disagree.

- **To-Do and Reminders are one tab.** There are now two tabs, **To-Do** and **Notes**, and swiping still switches between them. The To-Do list shows reminders alongside tasks. Reminders aren't tied to a list, so every list shows them.
  - **Today:** today's reminders by time, then tasks due today or overdue.
  - **Upcoming:** future reminders and dated tasks together, by date; on the same day, reminders (by time) come before tasks.
  - **No deadline:** tasks without a date, below a divider line.
  - **Past reminders:** a collapsed group at the bottom (last 30 days).
  - Reminder rows keep their send status (Sent / Delivered / Retry) and the long-press menu.
- **The + button** on To-Do opens **To-Do** and **Reminder**. On Notes it starts a new note right away, with no menu.
- Notification taps open the To-Do tab.
- **Calendar:** past days are grayed like the blank boxes before the 1st, and dimmed, but they still open their day sheet. The grid ends on the last day of the month, with no boxes after it.

## 12. Open Questions

### Decided (round 1)
- ✅ **SMS:** support both. Auto-send in the `full` flavor, tap-to-send in the `play` flavor and as the fallback (§7.2).
- ✅ **Completed tasks:** auto-cleared daily at midnight (§4.1).
- ✅ **v1 extras:** due dates, multiple lists, home-screen widget, daily summary (§4.1, §4.7, §4.8).
- ✅ **Icon direction:** A (Blocks), restyled to match Gym's real purple icon. Three variations, A1–A3 (§10).

- ✅ **Icon:** A1 (Solid). **Default accent:** Lavender (round 2).

### Still open
1. Should **"Send message"** also offer WhatsApp and other apps (tap to send through the share sheet only)?
2. Should message reminders support **more than one recipient**?
3. **Notes:** plain text, or the light checklist syntax in §4.4? Do you want note colors?
4. Should the **widget** show only today's and overdue tasks, or let you pick one list per widget?
5. Should the **daily summary** be on by default?
