# Settings design and behavior

The six categories are Display & theme, Climate, Audio & media, Vehicle, System, and About. Overview cards show current values and state badges; focused windows group related controls. Detailed explanations open through `?`. Ordinary windows close with Back or a backdrop tap. Long help and Supported hardware have a Close action; custom AUX names and RGB colors have an explicit Save action.

## Organization

- **Display & theme:** day/night/system/sunrise modes, accent selection and language. Language and accent use vertical choice lists with selection outlines and checkmarks; the accent overview shows a swatch.
- **Climate:** independent large and compact panels. The compact window starts with a short explanation and a detailed help button. Side-button and auto-hide options follow their parent setting.
- **Audio & media:** player screens, AUX naming and playback behavior, Volume pop-up, Track announcements and Audio source. Android metadata and notification access are under Track announcements. AUX return options use the same choice-card component.
- **Vehicle:** vehicle-menu display and app-side Accord compatibility processing. Compatibility is a plain toggle/help row. It never changes the head-unit CAN profile.
- **System:** background startup/recovery, overlay permission, usage access, stock-window integration and setup guides.
- **About:** app/font information, Supported hardware and Diagnostics. Hardware information distinguishes owner-tested, capture-based, partial and unverified configurations from the compatibility matrix.

Preferences are applied immediately using the existing keys. Dependent disabled options retain their saved values. The retired volume-pinning preference is cleared on application startup; volume pop-ups hide after changes. Opening settings does not start the service or send vehicle commands.

## Layout and visuals

`DuduSettingsUi` owns the shared palette, MiSans typography, regular weights, padding, corners, filled inputs, choice cards and help glyph. Scrollbars are hidden. Test-overlay buttons are gray, right-aligned and compact, without a help button beside the action. Titles have no back arrow and there is no bottom settings navigation bar; a small green/red connection indicator is anchored below the left category list.

At a compact 1280×480, 160 dpi display, overview cards are about 96 px high, switch cards about 64 px, and standard windows about 471 px wide. Long or enlarged text may increase a card's height. The compact-height scale is 0.8 at 540 dp or less; touch targets remain usable. An explicit 45% scrim is rendered inside the dialog window, independent of firmware dim-behind behavior.

At 1100 dp width or greater and an aspect ratio of at least 2.25:1, a fixed illustration area occupies approximately 19% of the right edge. Cards remain in a compact center grid. Standard screens place larger artwork in the upper-right header; transparent margins are excluded from that header image's fit. Ultrawide artwork sizing is unaffected by the header treatment.

Day surfaces use `#F0F3F4`, white cards and `#363636` text. Night uses `#101112`, `#24272A` cards/windows, `#373B40` fields and `#F5F5F5` text. The default settings accent is `#518EE8`; custom accents are respected. MiSans Latin Regular includes Cyrillic and is embedded unmodified with the separate license and attribution in `third_party/misans/`.

## Illustrations

Six generated section illustrations are stored as `res/drawable-nodpi/settings_section_*.png`. [Their exact prompts and per-file paths](settings-section-artwork.json) record the built-in image-generation provenance. The app decodes reduced-resolution copies and caches at most three; night mode applies a subdued tint.

Small previews are original Canvas panel miniatures in `SettingsIllustration`, not generated dashboard shells. They describe the affected feature rather than live data. Day/night, accent, large/compact climate, Player screens, AUX playback, Volume pop-up, Track announcements, Audio source and Vehicle menu retain overview previews. The vehicle-menu, player, AUX playback, volume, track/Android-metadata and background-operation window controls omit illustrations; Audio source retains them. CANBUS compatibility has neither an inner card nor an illustration.

## Overlay behavior

Android metadata uses the existing `TrackCardView` and vehicle-volume overlay when enabled, allowed by the current source, and notification access is granted. The monitor registers callbacks before taking its initial snapshot and follows observed playback starts/resumes instead of read-time position timestamps. Position updates from an older player do not take ownership. Known OEM sources retain priority.

The large climate overlay watches outside touches without making its window touch-modal. An outside tap dismisses it and still reaches the underlying application. Current manual/demo/automatic timers are cleared; a future actual climate change can open the panel again. The settings button and inside-tap dismissal remain available.

## Verification

Build with `python3 build.py` and `python3 build_tests.py`. On a disposable emulator:

- `DuduSettingsTests`: settings navigation, persistence, help/backdrops, hidden scrollbars, choice styling, header/side artwork, hardware information and regular typography. Add `-e headerArtwork true` for a standard-screen run.
- `SettingsLayoutPolicyTests`: ultrawide layout boundaries.
- `AndroidMediaTests`: real cross-UID MediaSession attachment/selection and shared track/volume windows, without playing audio.
- `ClimateSettingsButtonTests`: settings-button hit testing, inside/outside dismissal and tap-through.
- `MenuCloseOverlayTests`: OEM close semantics and the fully visible vector close control.

`SettingsPreview` is test-only and leaves the real settings activity open for interactive review on an emulator. It is never included in the release package. Final version-specific results are recorded in `docs/testing.md` and the release verification report.

Honda Box activities and owned dialogs use immersive navigation flags so Android’s system taskbar/navigation dock stays hidden while the app is foreground. Android may reveal transient system controls through its standard edge gestures. Dialog height uses the measured app window rather than stale system-bar insets.

## Status bar widget

Open **Settings → Vehicle → Status bar widget**. Tap a field to add or remove it, or tap a reading in the preview to remove it. Hold a preview reading and drag it over another to change the order. The strip accepts up to eight readings and starts with This Trip time, This Trip distance and vehicle speed. The editor marks its offline examples as a sample preview. The actual widget uses a dash for unavailable live readings.

The grid button at the top left opens the app filter. **All apps** is the default and needs no usage access. **Home screen** follows the default Android launcher and shows its detected name and package. **Selected apps** shows launchable apps with checkmarks. If the head unit routes Home through another app, choose the actual launcher from this list. The picker also checks for DUDU AutoUI (`com.dudu.autoui`) even when it has no app-drawer shortcut.

The two filtered modes require Android Usage Access for Honda Box Service. You can check or change this permission from **Settings → System → Usage access** or from the widget filter. The System card refreshes when you return from Android settings. The service checks foreground events on the widget worker about once per second. Only the latest foreground component is kept in memory. The configuration and backup store the chosen package names. When access is unavailable or the foreground app is unknown, the filtered widget hides. The filter applies to the whole app, including other screens in the same package. Embedded or split-screen apps may change which package Android reports. Placement ignores the filter.

**Settings → About → Debug → Show active package** runs the same filter check in an independent, non-focusable panel. Press Home and switch apps to compare the package and activity Android reports with the default launcher, saved filter and widget window state. The test lasts two minutes and can be dismissed early. It never starts the vehicle service, changes the widget, or records package history.

The gear opens appearance settings. Choose Extra small, Small, Medium (default) or Large. Text color can be automatic or fixed, and the background can be transparent or filled. **Use status bar area** lets the strip extend into the top inset on compatible head units. Android system windows retain priority.

Choose **Set position** on first use, or **Position** to move the widget again. Allow Honda Box to display over other apps if prompted. The settings task moves to the background. Drag the strip or its handle directly over the launcher, then tap the checkmark to save or the cross to discard the draft. Position is stored relative to the available screen so changes in resolution keep the strip in bounds.

The regular overlay passes touches through to the app below. Honda Box's background service owns it. Enabled sensor IDs join the existing background polling selection without changing the Overview or Engine layouts. Turning off the widget removes its extra requests and retains the layout for next time. The app backup includes these preferences.
