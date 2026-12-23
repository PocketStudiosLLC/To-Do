# To-Do

Android to-do list, reminders (including "text someone at a set time") and notes. See [spec.md](spec.md) for the full product spec.

## Build & run

Requires JDK 17 (pinned in `mise.toml`) and the Android SDK (`local.properties` → `sdk.dir`).

```sh
./gradlew assembleFullDebug     # sideload build, can send SMS by itself
./gradlew assemblePlayDebug     # Play Store build, no SEND_SMS; texts are tap-to-send
./gradlew installFullDebug      # install on a connected phone/emulator
```

## Code map

| Path | What |
|---|---|
| `data/` | Room entities + DAO (`TodoDatabase`), `Repository`, DataStore `SettingsStore` |
| `reminders/` | `Schedule` (repeat math), `Alarms` (AlarmManager), `Engine` (what happens when an alarm/action fires), `Sms`, `Notifier`, receivers |
| `ui/todo/` | Home screen: list chips, task tiles, check-off collapse into the Completed group, add/edit sheets |
| `ui/reminders/` | Reminders tab and the reminder editor (Notify / Send message) |
| `ui/calendar/` | Month grid with dots, day sheet |
| `ui/notes/` | Notes list/grid, editor with autosave and list syntax |
| `ui/settings/` | Theme (9 accents, Lavender default), messages, daily summary, permissions |
| `widget/` | Glance home-screen widget: today's to-dos with checkboxes |
| `design/icons/` | Icon masters; `scripts/gen_icons.py` regenerates them |
