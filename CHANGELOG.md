# Changelog

All notable changes to Caulis are written down here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow
[Semantic Versioning](https://semver.org/) (while the version starts with 0, a minor or even a
patch release may change the API; such changes are marked **Breaking** below).

Caulis is published as `io.github.aristarkhkenebas:caulis-*`. 0.1.0 to 0.1.2 are on Maven
Central; from 0.1.3 on every release is also in Caulis' own Maven repository on GitHub Pages,
`https://aristarkhkenebas.github.io/caulis/maven` (the same coordinates and signatures), because
Central's free monthly limit can be used up and a new version may reach it later.

The entries up to 0.1.4 were written afterwards from the Git history and the release notes;
0.1.0 and 0.1.1 have no Git tags, so their exact contents are a best reconstruction.

## [Unreleased]

## [0.1.13] - 2026-12-03

### Added
- Virtual keyboards (`zwp_virtual_keyboard_v1`, as wtype, wvkbd and other on-screen keyboards use), so a program can type exact text whatever the layout. It types with its own keymap, which only the program that has the keyboard is given; that program gets the real keymap back before the next real key and when the keyboard moves on. Typed keys go straight to the window: no binding of the compositor or of newm sees them. Nothing is typed while the screen is locked, and keys a virtual keyboard holds are let go when the window loses the keyboard, the screen locks or the program closes. A keymap is copied out of the program's file (at most 1 MiB), compiled with xkbcommon only once the program may type, and programs are sent Caulis' own sealed copy. The new permission `virtual-keyboard` decides who may type: unless a rule or default says `allow` or `deny`, the person is asked the first time a program makes a virtual keyboard, and keys sent before the answer are dropped.
- X11 windows have `_NET_FRAME_EXTENTS` (all 0: the compositor's title bars are drawn outside X), set when they are mapped and when a program asks (`_NET_REQUEST_FRAME_EXTENTS`, as Java's and GTK's do before showing a window); both are in `_NET_SUPPORTED`.

### Fixed
- A D-Bus message was kept whole however big it was (the bus lets one be 128 MiB), so one sandboxed program allowed to send notifications could run the compositor out of memory. A message over 24 MiB is now dropped as it comes in, never kept: a call gets `org.freedesktop.DBus.Error.LimitsExceeded` back, a reply reaches its caller as that error, and the connection goes on.
- Any program on the session bus could cut Caulis off the bus for good by sending it a message with more than 28 file descriptors: the bus connection now takes as many as the kernel lets one message carry (253, `UnixSocket.MOST_FDS`).
- Every program started natively (`Processes.start`: `wpctl`, `brightnessctl`, sounds, autostart) left up to three pipe descriptors open for good unless its caller closed each stream, so a long session ran out of descriptors. As Java's own processes do, a pipe is now closed when it reaches its end, and once the program has ended what is still waiting in its output is kept in memory and its pipes are closed.
- A key held in a key mode kept repeating for good when the keys were bound again meanwhile (a reload of the configuration, a binding added or removed): the old bindings of each mode are now let go first.
- `repeatRate` and `repeatDelayMillis` allowed values the seat then refused (0 to 1000 a second, 1 to 10000 ms), which stopped the start or left a reload half done. Both now take what programs can be told: 0 to 100 a second and 100 to 2000 ms (`Seat.REPEAT_RATES`, `Seat.REPEAT_DELAYS`).
- Quitting could crash in libxkbcommon: input still queued by the input thread was handed to the compositor's key handling after the keyboard state had been freed. The input devices are now detached first when the compositor closes, and what is still queued is dropped.
- The watchdog ended the session after a 10-second stall even when the main loop had already come back while the crash report was being written: it now checks again after the report and only stops a loop that is still stuck. While the kernel reports memory pressure (`/proc/pressure/memory`), it waits up to 60 seconds, since a swapping system stalls every program for a while. The report no longer says the compositor ended itself when it did not.
- A volume or brightness key held down queued a run of `wpctl` (or `brightnessctl`) for each of its 30 repeats a second, one after another, so the level went on changing long after the key was let go. Steps that come while one is being applied are added up and applied together.
- An X11 program that asked to be minimized when that was not done (a rule's `ignore(WindowRequest.MINIMIZE)`, or a `WindowDirector` without minimizing, as newm's) was never answered. Wine waits for that answer: its window stayed minimized for the program for good, so the game in it stopped drawing (it looked frozen, or gone), took no keys and never followed a new size of its window. The program is now told its window is shown (WM_STATE stays NormalState), and Wine brings it back at once. Old games ask this whenever they lose the keyboard.
- An X11 program's `_NET_WM_STATE` request (fullscreen, maximized, hidden) that changed nothing — refused, left to a `WindowDirector`, or so already — was sometimes not answered, and Wine then took no new size or state of its window from the compositor. Every such request is now answered with the states as they are.
- A tiled, maximized or fullscreen X11 window whose program answers every size it is given by asking for its own again (an old game keeping 800x600) went round with the compositor as fast as both could, and froze. After ten such requests with less than a second between them, the program is answered at most twice a second, until it stops for a second.

## [0.1.12] - 2026-11-01

### Fixed
- A moving part drawn live after a kept one read `movingKept` as true.

### Added

- A wallpaper shader's `seed` (`float seed`, 0..1, in its code): `.with(seed = 42)`, config.json `"seed": 42` or `"seed": "random"`, another picture of the same shader, chosen once per run.
- `MovingParts`: small things moving over a wallpaper shader's picture drawn once and kept. The shader runs only over each part's own pixels, a part that did not change costs nothing, and a `kept` part is drawn once into a small picture and then only moved and faded. `FixedMovingParts` and config.json's `movingParts`, `movingPartsFps`, `movingPartsEvery` give places that stay.
- `Renderer.drawShadedParts` and `Renderer.clipNow`.

### Changed

- A frame is drawn in up to 24 separate parts before they become one box (it was 8): small changes far apart stay small.

## [0.1.11] - 2026-11-01

### Added
- `MovingArea(keptSeconds, settleSeconds, maxKeptSize)`: how long a wallpaper shader's kept picture stays while nothing draws it (600 s), how long a new size stands still before it is drawn again (0.3 s), and its most, times the monitor's pixels each way (2). JSON/Lua: `background.movingKeptSeconds`, `movingSettleSeconds`, `movingMaxKeptSize`. They were fixed numbers.

### Changed
- A wallpaper shader's kept picture stays ten minutes unseen instead of 30 seconds: drawing it again stalled the next animation.

### Added

- Wallpaper shaders can say which part of them moves: `WallpaperShader.with(movingArea = MovingArea(x, y, width, height, restFps, burstEvery, burstFor, quietArea))` (JSON/Lua: `background.movingArea`, `movingRestFps`, `movingBurst`, `movingQuietArea`). The whole picture is drawn once into one screen-sized picture kept on the GPU (4 bytes a pixel, drawn again when its size, colours or values change, let go 30 s after it stops being drawn); each frame draws only that part anew, damages only that part, and none are asked for while it is under windows or off the monitor. The shader reads `movingFade(at, width)`, `movingDeclared`, `movingWhole` and `movingSince` to keep still outside it and to leave out pixels that did not change. Without one nothing changes and nothing is kept. Shaders using these names for themselves must rename them.
- `Renderer.redrawShadedInto`: a shader drawn into a part of a target, replacing what is there.
- `Desktop.wallpaperShadersClock`: reads or sets the `time` wallpaper shaders see.
- `WallpaperShader.source()` is public.
### Added
- `Curve.SETTLE` ("settle"): a spring without a bounce fitted into an animation's time. `Curve.springRatio(dampingRatio, stiffness)`: a spring as niri and Compose say it.
- `Curve.carried`: what a speed a thing already had adds to an animation along the curve, for turning back without a corner.
- `WindowDirector.closing`: a director's closing window can leave its last picture going away as an animation (`WindowClosing`), with its corners, clip and fade as last drawn.
- `AnimationSettings.slowdown`: every animation of a tree this many times as long.

### Changed
- `Curve.spring` is worked out by its law instead of a table of ten thousand numbers per spring.
### Added
- Crash reports: an exception nothing caught on any thread, a start that failed and a main loop stuck until the watchdog ends the program each write a file to `~/.local/state/<configName>/crashes` with versions (Caulis, JDK, kernel, GPU and driver), the configuration's folder, what failed, every thread's stack when stuck, the state and the last lines of the log. The next start shows a card with its path. Settings: `crashReports`, `crashReportFolder`, `crashReportLines`, `crashReportsKept`, `crashNotice`, `onCrashReport`; API: `CrashReports`.
- `Redactor` takes secrets, your home folder, user and computer names, mail and network addresses, window titles and Wi-Fi names out of text to be shared. Crash reports go through it.
- The log file has a size limit (`logFileLimitBytes`, 16 MB by default) and moves aside when full (`logFileKeep`, 2 files); `logFileLevel` gives the file more than the console (what happened before a crash stays on disk).
- `stallWarnMillis` (1 s): the main loop busy that long is said as a problem at level 1, not only at level 2. A slow frame is named by its monitor, with how much it had to draw.

### Changed
- Level 3 of `input` no longer names typing keys, only shortcuts' keys (with Ctrl, Alt or Super held) and keys that type nothing. Level 3 of `wayland` no longer shows what input methods and virtual keyboards type.
- A problem kept in the black box (`Log.recent()`) has the first steps of its stack with it.
### Added
- `Widget.takesPointerAt` and `ComposeWidget.pointerShape`: a widget says which part of its area takes the pointer; elsewhere the pointer and clicks go on to what is below, its picture staying where it is. For a dock whose icons grow, or any shape not square.

## [0.1.10] - 2026-10-31

### Fixed
- A window with a turned buffer (`wl_surface.set_buffer_transform`) is drawn turned while its workspace fades too; a change of the turn alone counts as a change of the picture.
- `onPointerButton` handlers hear the release of every press they saw, whatever opened in between (a screenshot chooser, a lock): one holding a button no longer thinks it is held for good.
- A window's new title now reaches its title bar and your rules at once; before, it waited for the program's next commit.

### Changed
- `Caulis.every` timers of a second or more keep to a common beat: ten once-a-second timers wake the processor once a second. Their first turn still comes after a whole period at least.
- Following a bus name (`onSignal` with a well-known `sender`) asks the bus only for that name's owner changes, not for every program coming and going: the program is not woken for them. New overload of `DBusConnection.onSignal` / `DBusScope.onSignal` with `arg0`.
- With several monitors, something moving builds one scene per moment instead of one per monitor's refresh: a 60 Hz monitor no longer pays for a 144 Hz monitor's animation.
- An event loop at rest wakes once a second, not ten times (the main loop, the X11 router, the input thread's); `stop()` wakes it at once.
- A program's shared-memory picture is copied to the GPU part by part: only the rectangles it said changed, not the band of whole rows around them all. A blinking cursor in a wide window and a status line at the bottom of a terminal no longer copy all of it. New: `GpuTexture.uploadPart`; a compositor with a `GpuTexture` of its own needs a rebuild. The render log's "Frames in the last" line says how much was copied.
- A program drawing no longer makes the desktop work out its whole scene again. A commit that changes only pixels (same size, same regions, same place) marks what changed and asks for a frame; everything else builds a new scene as before. `CAULIS_FULL_REDRAW=1` (`Desktop.fullRedraw`) also turns this off, to compare. At `CAULIS_LOG=render=2` the "Frames in the last" line also says how many scenes were built.
- Input devices (`InputDevices`) are a module of their own, `caulis-libinput`. Nothing changes for users: `caulis-core` depends on it (as an `api` dependency), and the packages and classes are the same.
- The login session (`Session`, `Logind`) is a module of its own, `caulis-session`. Nothing changes for users: `caulis-core` depends on it (as an `api` dependency), and the packages and classes are the same.
- The plain input types (`InputSettings`, `Gesture`, `Scroll`, `EarlyPointer`, the tablet value types) are a module of their own, `caulis-input`. Nothing changes for users: `caulis-core` depends on it (as an `api` dependency), and the packages and classes are the same.
### Added
- `Window.setSuspended`: tells a program (`xdg_toplevel` state `suspended`, xdg-shell 6) that its window cannot be seen for a while, so it may stop drawing. The compositor decides when.
- `WindowDirector.onScreen`: a director says a window of a hidden workspace is not on screen, and it is not placed in that scene (the cost of a scene no longer grows with the windows nobody sees).
- `OverlayCanvas.onlyOn(monitor)`: what is drawn from then on shows on that monitor only, for a window's decorations (a border around a window sliding off its monitor no longer shows on the neighbour).
- `PointerBindings` (`caulis.pointerBindings`): the mouse beyond a plain press. Any button by name or code (`BTN_TASK`, `ThumbBack`, `mouse:0x115`) and the wheel all four ways, with any modifiers; per binding whether the press is taken or also passed to the program, a cooldown (for fast side wheels), clicks, long presses, holds, and a button held and moved in a direction as its own kind of binding. `PointerBindings.describe(code)` names a button for tools. `caulis.simulateSideScroll` for tests.
- Plugins. `caulis-plugins`, a new module that knows nothing of a desktop, finds plugins in a folder, reads their manifests (id, version, API version, dependencies), loads each jar in a class loader of its own, enables, disables, unloads and hot-reloads them. A plugin that throws is disabled with a notice; one that holds up the compositor's thread is reported with its stack, interrupted, and left off at the next start; a new jar that does not work leaves the old one running; everything a plugin registered is taken away, and a test loads and unloads again and again and checks the class loaders are collected. `caulis-wm` brings it, on by default with the folder `plugins` in the configuration's folder: `PluginApi` for jar plugins gives every hook (window events, input interception, drawings, widgets, shaders, effects, layouts, keys, actions, IPC commands, timers, Wayland globals), `plugins { }` and `"plugins"` in config.json and config.lua are the settings, `--plugin list|enable|disable|reload` and the action `plugin ...` the commands. `caulis-lua` adds Lua plugins: sandboxed, reload on save. **A jar plugin runs with your rights and is not sandboxed.** See `docs/plugins.md`; templates of each kind in `templates/plugins/`. With no plugins this costs one thread waiting in the kernel, nothing per frame. New in the log areas: `plugins`, `plugin-<id>`.
- `maxRenderMillis` (in code and in config.json's `performance`, 0 by default: off): on a real screen, frames are begun this long before the next refresh, up to one refresh less delay; a frame that takes longer shows a refresh later.
- `waitForClientGpu` (in code and in config.json's `performance`, off by default): a program's picture its GPU still draws waits for it (the kernel's sync file, Linux 6.0), the one before staying on screen, so one slow program does not make every window miss the screen's refresh.
- `ComposeScenes.keepPixelsSeconds` (2): a Compose scene not drawn for this long lets go of its pixels in memory, the GPU keeps the picture. `0`: kept, as before.
- More project templates: `templates/new-compositor.sh --template <name>` with `tiling` (like i3), `floating`
  (like Openbox), `scrolling` (like niri), `kiosk` (one program, fullscreen), `desktop` (a bar of your own in
  Compose) and `lua` (only a `config.lua`); `--list` shows them. Each is a small commented project with the
  same small-heap G1 settings. `ci/check-templates.sh` builds them all against your checkout (`--run` also
  starts each, headless), and `ci/build.sh` runs it.

## [0.1.9] - 2026-10-31

### Added
- `SpecialWorkspaces.look` (`SpecialLook`: fade, scale, rise): how a special workspace comes and
  goes. The dim behind it fades with it; hiding for the lock is always at once.
- `Desktop.lockBackdrop` (`LockBackdrop`: wallpaper, blur, dim): the desktop's own wallpaper behind
  the compositor's lock screen with `hideDesktop = true`, never a window or a program's picture.

### Changed
- The starter template, the examples and the getting-started guide now start Java with a small
  G1 heap (-Xmx256m, aiming at 48 MB) instead of ZGC: an idle compositor takes ~220 MB, not ~300.
  Existing projects keep what their build file says. `./gradlew run` gets 1 GB, for hot reload.
- The desktop's background (picture, gradient, colour or shader) is no longer drawn under opaque windows,
  in any frame: fewer pixels drawn for the same picture. `fullRedraw` draws everything, as before. A program
  whose opaque region is not really opaque now shows the plain colour there instead of the wallpaper.

### Fixed
- A scratchpad or special workspace going away: the window that had the focus keeps its border and glow
  while it fades, instead of losing them as the fade starts.
- A special workspace: the shadow or glow of a window no longer falls over the windows beside it.
- CI on GitHub runners with a /dev/dri but no usable GPU: the GPU tests failed there instead
  of being skipped, because they only looked whether /dev/dri exists (the runners now have
  one, with a virtual display card and no render node). Every GPU test, and the test servers
  and compositor harnesses that draw, now ask `assumeGpu()` (caulis-render's test fixtures),
  which really makes a renderer (with a render node) once per test run and skips with "no
  usable GPU: <why>" when it cannot. Where a GPU works, the tests run as before.

## [0.1.8] - 2026-10-30

### Added
- `Desktop.panelsShowWhileLocked` (default false): whether the compositor's own lock screen
  (`lockInternally` without `hideDesktop`) shows programs' panels (a bar, a notification
  daemon's pop-ups), menus and tooltips, and X11's unmanaged windows behind it. Surfaces the
  lock's `allowSurface` lets in are drawn either way.
- Wallpaper shaders that answer the mouse and match a look: besides `pointer` they read
  `pointerPixels`, `pointerVelocity` (smoothed, in `at` units a second), the last four presses
  `clicks[0..3]` (place, time, button) and `clickCount`, colours handed to them (`colors[0..7]`,
  `colorCount`) and settings of their own by name (`WallpaperShader.with(colors, values,
  fallback, framesPerSecond)`; config.json `background.colors`, `background.values`,
  `background.fallback`). One that does not compile shows its `fallback` colour.
- `OverlayCanvas.wallpaper(shader, rect, alpha, view)`: a drawing shows a wallpaper shader over
  any rectangle (bigger than the monitor for a wallpaper moving with a view), paced and resting
  under fullscreen windows like the background.
- `wallpaperShadersPaused` and `wallpaperFpsLimit` (Caulis DSL, `Desktop`, config.json
  `background.paused` and `background.fpsLimit`): every wallpaper shader stands still, or is
  drawn at most so many times a second (a dimmed screen, a laptop on battery).
- `WallpaperShader.with(resolution = 0.5f)` (config.json `background.resolution`): a wallpaper
  shader drawn smaller into a picture of its own and stretched, a quarter of the GPU's work at
  0.5, and kept — the shader runs only for its own frames, not again for each part of the
  screen drawn anew. Underneath: `Renderer.drawShadedInto(target, ...)`.
- `movingPaintsFps` (Caulis DSL, `Desktop`, config.json `performance.movingPaintsFps`; 0, the
  default: every frame as before): borders and shadows that move by themselves are drawn anew at
  most so many times a second — an animated focus border at 30 costs half on a 60 Hz screen.
- `WindowDirector.workMonitor()`: a compositor that places windows itself can say which
  monitor the person works on; special workspaces and scratchpads then show there (and a
  window opening while one is shown there joins it). The default (null) keeps the desktop's
  focused monitor. Logged (layout, info) when that monitor changes.

### Changed
- Behind the compositor's own lock screen (`lockInternally` without `hideDesktop`) programs'
  panels, notification pop-ups, menus and X11's unmanaged windows are now hidden: what they show
  may be private. **To keep them drawn** as before, set `desktop.panelsShowWhileLocked = true`.
  (`hideDesktop` and locker programs showed none of them already.)
- A wallpaper shader that follows only the pointer (no `time`) is drawn anew only while the
  pointer moves or a click is fresh, not `framesPerSecond` times a second all the time.
- A moving wallpaper shader redraws only what windows leave of it: the opaque windows over it
  are cut out of what a frame redraws, and a blurred bar beside it no longer turns a strip of
  wallpaper into a whole screen redrawn — a blur's reach is redrawn first as a part of its own
  (fresh before the blur reads it), the other parts stay apart.
- A moving wallpaper shader keeps its pace: the next frame is asked for one frame's time after
  the last one, not after the scene was drawn (30 frames a second came out as about 20). The
  render log's report (`CAULIS_LOG=render=2`) names "wallpaper shader" among what keeps a screen
  drawn.
- The D-Bus client (`dev.caulis.core.dbus`) is a module of its own, `caulis-dbus`, for code
  that wants the bus without the whole compositor. Nothing changes for users: `caulis-core`
  depends on it (as an `api` dependency), the package and classes are the same, and
  `rethrowIfFatal` moved to `caulis-log` with its package unchanged.
- Cursor themes (`dev.caulis.core.cursor`: `CursorTheme`, `XCursor`, `CursorThemeProvider` and
  the built-in "Caulis" themes) are a module of their own, `caulis-cursor`, plain Kotlin with
  no native code. Nothing changes for users: `caulis-core` depends on it (as an `api`
  dependency), and the package, classes and resources are the same.

### Fixed
- CI on GitHub: the "CI" and "Release" workflows failed in "Build and test" since 0.1.3. A
  test handed descriptors numbered 10 and above to `sh`, which on Ubuntu is dash and cannot
  redirect to them ("Bad fd number"); it uses bash now. A test name with a non-ASCII character
  stopped the test compile where the locale is not UTF-8. The CI scripts install dbus-daemon
  (so the tests' own session bus runs there too) and keep going after a failure to show every
  failing module at once.
- A task that posts itself again (a Compose coroutine that yields, a configuration's
  `post { again() }`) no longer freezes the compositor: the event loop runs only the tasks posted
  before it started on them, then goes on to input, programs and frames (before, it never left them
  and the watchdog ended the session after 10 s).
- With input on its own thread, a mouse reporting faster than the compositor handles its
  movements no longer holds back what programs are sent and the frames: each turn of the loop
  handles the events that were waiting when it began. A movement whose handling failed no longer
  leaves the cursor on the cursor plane jumping back after every warp.
- `ScreenShader.file(path)` no longer adds a file watch each time it is made (each
  configuration reload): every save of the shader read it once per reload since the start.
- A Compose widget that is placed but hidden by its look (a popup waiting to be measured)
  keeps its scene: it was let go after `keepHiddenSeconds` and composed anew at once, again every
  minute, on the compositor's thread.
- D-Bus: a big message (a notification's picture sent along, megabytes) and bursts of
  messages are read without copying what came after each message again; byte arrays (`ay`) are
  kept as bytes, not as a boxed number each (a 2048x2048 picture made millions of objects on the
  compositor's thread). They are still a `List` of numbers 0 to 255 for your code.
- Pasting a big text or picture copied in an X11 program into a Wayland program no longer
  stalls the desktop: it is written into the pipe a piece at a time instead of copying all that
  is left again for every write (a 64 MB answer cost about 128 MB of copying per write).
- Screen capture refuses a buffer whose rows are far longer than the picture (more than 4 KB
  over): its rows were read back into the compositor's own memory at that length and kept, up to
  the 2 GB a pool may have.
- `log("appearance", 2)` (as the guide shows), `log("compose", …)` and the other areas
  Caulis logs in (keyboard, keys, monitors, overlay, idle, dbus, permissions, ipc, loop, lua, script,
  screenshot) are known areas now: the call stopped the compositor at its start ("there is no log
  area"), and `CAULIS_LOG=appearance=2` warned first. The guide lists them all.
- Guide and examples: the pavucontrol rule matches pavucontrol 6 (`program("pavucontrol")`;
  its app id is org.pulseaudio.pavucontrol now), `caulisctl` (which does not exist) is
  `my-compositor --do` and where that script comes from is said, the troubleshooting messages are
  quoted as the compositor prints them, `keyboard-layout` is in the actions table, the config.json
  key example no longer lands on another key (Super+W), step numbers and the starter's "quits at
  any time" are right.
- Compose scenes no longer compose on two threads at once (the compositor's and a warm-up's
  at the start): Compose keeps shared bookkeeping in plain maps, and composing in parallel could
  corrupt them — a lookup then went round forever, holding the compositor's thread (a frozen
  desktop at start) and three more cores. Scenes now compose, lay out and take input one at a
  time; drawing what is laid out stays on any thread.

### Security
- A program can no longer freeze the compositor by sending a named pipe (FIFO) as its
  shared memory (`wl_shm.create_pool`): only plain files are mapped, anything else is refused at
  once. Before, opening it waited for a writer for ever on the compositor's thread.
- The lock key (`keys.lock`, Super+L) locks the screen even while a window keeps the
  compositor's keys (keyboard-shortcuts-inhibit, which any program may ask for): before, it went to
  the program and the screen stayed open. `keys { lockWhileInhibited = false }` (config.json
  `keys.lockWhileInhibited`) gives it to the window as before.
- A window hidden from capture (`hiddenFromCapture`, a password manager) is a black box when
  shared alone too (a portal's or OBS's window source, ext-foreign-toplevel image capture);
  before, only screenshots and screen sharing blacked it out. `Desktop.captureWindow` draws it
  black for every caller.
- Clipboard formats offered to programs are capped (64, each short enough to send),
  whoever put them on the clipboard: an X11 program could offer thousands of names or one of
  kilobytes, and each program it was offered to (the focused one, clipboard managers, Xwayland
  itself) lost its connection.
- An X11 program can no longer take over a drag you started elsewhere: its move or resize
  request (`_NET_WM_MOVERESIZE`) counts only while the button is held in a window of the same
  client, and your `WindowDirector` is asked first, as for Wayland programs.
- X11 programs can no longer read the clipboard or replace it while the screen is locked
  (as Wayland programs cannot), and no X11 program can start pastes without end (each held a pipe
  and asked the copying program, a password manager, again).
- xdg-activation: a token a program asked for is good only while that program still has
  the keyboard (`activationTokensNeedFocus`, on; config.json `activationTokensNeedFocus`; `Activation.tokensNeedFocus` for caulis-core alone). A program could ask for tokens while you
  used it and take the focus back up to 30 s after you moved to another window (in the middle of a
  password typed there). Programs asking for many tokens no longer push out the ones the
  compositor gave programs it started.

## [0.1.7] - 2026-10-30

### Added
- The screenshot chooser offers the part chosen last again (as on a Mac): open it, and the same
  part is there — Enter or Capture takes it at once, or move and resize it. It is dropped when
  the monitors change, and clamped to its monitor. A new toolbar button (`ChooserButton.CLEAR`,
  its tip `ScreenshotWords.clearSelection`) clears it; it shows only while there is a part.
  Settings: `ChooserBehaviour.rememberSelection` (on), `ChooserBehaviour.rememberAcrossRestarts`
  (off; kept in `Screenshots.selectionFile`, by default
  `~/.local/state/<configName>/screenshot-selection`) and `ChooserBehaviour.escapeClearsSelection`.
- `KeyInput.layoutKeysym`: the key's symbol in the layout in use ("Cyrillic_ve"), beside
  `keysym`, which stays Latin whatever the layout ("d"); for bindings on another script's letters.
- `KeyBindings.keyOf` and `Seat.bindingKeyOf`: which key of the combinations a pressed key is
  (by default the physical key; `seat::bindingKeyOf` follows the layout, see below).
- `Desktop.moveOutOfSpecialWorkspace()` (no window): the focused window if it is in a special
  workspace, else the one focused last in the special workspace shown (or used last, even
  hidden) moves out — `Caulis.moveOutOfSpecialWorkspace(null)` and the action
  `move-out-of-special` use it, so the key works with the special workspace hidden too.
- Windows of a shown special workspace can be dragged (Super+drag, `Desktop.beginMove`): dropped
  on the dimmed workspace around it they move out onto that workspace, dropped inside they go
  back to their tile. For a window manager's own drag: `Desktop.dragInSpecialWorkspace`,
  `Desktop.dropFromSpecialWorkspace` and `Desktop.specialWorkspaceArea`.
- `EarlyPointer.caughtUp(count)`: several movements handled as one (by default `caughtUp()` that
  many times).

### Changed
- In the screenshot chooser the first Escape clears a part shown (it is not offered again) and a
  second one closes. `ChooserBehaviour(escapeClearsSelection = false)` brings back one Escape
  that closes (now forgetting the part). The close button and a right click still close at once.
- A toolbar listing its buttons itself (`ChooserBehaviour(buttons = ...)`) gets the clear button
  only when `ChooserButton.CLEAR` is added to the list; the default list has it.
- Letters and punctuation in bindings now follow the keyboard layout, as in GNOME and KDE:
  `Super+Z` is the key printed Z on a German keyboard, and on a layout of another script
  (Russian, Ukrainian, Greek, Hebrew) the key that types the letter in the first Latin layout
  of `keyboardLayouts` — Super+D, Super+Shift+M and Ctrl+Alt+T work on every layout of "us,ru"
  or "us,ua,gr". With "us,ru" and the like nothing changes. The row of digits, F-keys and arrows
  stay physical. New setting `bindingsUseFirstLatinLayout` (Kotlin, config.json, Lua, Nix;
  default true); **to keep the old physical keys** on a non-US Latin layout (Dvorak, AZERTY,
  QWERTZ), set it to false.
- Pointer movements waiting for the compositor's thread are merged: consecutive relative
  movements are summed, absolute ones keep the last place (keys and buttons between them keep
  their order). A busy moment no longer leaves thousands of movements to be handled one by one
  afterwards. Over 1000 input events waiting is logged once.
- With `focusFollowsMouse`, the pointer passing over the dimmed windows behind a shown special
  workspace no longer takes the focus away from it (when `clickOutsideHides`, the default: a
  click there hides it, as before). A key meant for the special workspace's window — moving it
  out — went to the window behind.

### Fixed
- The screenshots' settings could go back to their defaults after a while when nothing but the
  `screenshot` action used them (they were held weakly only); they now live as long as their
  configuration.
- The cursor plane's quick move (on every pointer movement) makes no objects any more.

## [0.1.6] - 2026-10-30

### Added
- `inputThread` (on; config.json `performance.inputThread`): with monitors driven directly,
  keyboards, mice and touchpads are read on a thread of their own. A busy moment of the main
  loop no longer holds input back, the events reach the loop in the same order, and the cursor
  on a cursor plane keeps moving meanwhile — moved straight from that thread with the legacy
  cursor call, which the next frame agrees with. Safe across terminal switches (nothing moves
  while another session has the screen), hot-plugged devices (opened through the loop's
  session) and the lock screen. Underneath: `InputDevices.ownThread`,
  `InputDevices.earlyPointer`, the `EarlyPointer` interface, `Desktop.earlyPointer` and
  `Desktop.earlyCursorMoves`.
- `mallocMapAboveKb` (256; `performance.mallocMapAboveKb`, `NativeMemory.mapBlocksAbove`):
  malloc blocks that big or bigger go back to the system the moment they are freed. glibc
  raised this limit by itself and kept the pictures Skia and the GPU driver make each frame:
  headless with four terminals, 30-60 MB more within minutes. 0 keeps glibc's own.
- `glVendorByDriver` (on; `performance.glVendorByDriver`, `GlesRenderer.vendorByDriver`): only
  the EGL driver made for the GPU in use is loaded — NVIDIA's for nvidia-drm, Mesa's for amdgpu,
  i915, nouveau and the others. With both installed, libglvnd loaded NVIDIA's EGL on an AMD
  laptop just to hear "no": ~35 MB of memory for nothing. A `__EGL_VENDOR_LIBRARY_FILENAMES`
  you set yourself is kept as it is; programs started later never see Caulis's choice.
- `ComposeWidget.keepHiddenSeconds` and `ComposeScenes.keepHiddenSeconds` (60): a Compose
  scene not shown for that long (a closed menu, notification cards that went) gives its memory
  back — pixels, composition, icons — and is made anew when it shows again. 0 keeps it.
- `ComposeWarmup.draw(width, height, frames, content)`: draws content ahead on the calling
  thread (a compositor's own menus, one after another on a thread of its own).
- `ComposeWidget.prepareAhead(monitor, width, height)` (and `ComposeHandle.prepareAhead`): a
  widget's first scene made — composed and drawn — on a thread of your own and handed over; the
  compositor's thread then only shows its pixels instead of holding the pointer for the first
  composition (a bar's: ~0.2-0.3 s at the start).

### Changed
- `trimMemoryEveryMinutes` is 2 by default (was 10): with programs drawing, glibc's pools held
  30-60 MB more within minutes. Giving it back takes a few milliseconds on a thread of its own.
  Set it back to 10 if you prefer.

- The starter template, the getting-started guide and caulis-reload's page declare the
  `development` configuration with `configurations.create("development")`: Gradle 9.6
  deprecated `val development by configurations.creating` (it goes in Gradle 10). Builds made
  from the old template keep working until then; change that line the same way.

## [0.1.5] - 2026-10-29

Work in progress, not described yet. Every change people would notice gets a line here
in the same change.

### Added
- `inhibitIdle(reason, pid)`: keeps the computer from counting as idle (no `onIdle`, no
  ext-idle-notify "idled") for inhibitors that come another way than Wayland — D-Bus, logind;
  with a pid only while a window of that process shows. `idleInhibitedBy` says in words what
  keeps the computer awake now (for a bar). `idleInhibitors = false` (config.json too) ignores
  programs' idle-inhibit. Underneath: `Idle.hold`, `Idle.inhibitedBy`, `Idle.protocolInhibitors`.
- `capsLockOn` and `keyText(evdevCode, shift, layout)` (the character a key types in a layout:
  an on-screen keyboard's labels); `Seat.capsLock`, `Seat.textIn`.
- `DBusConnection.open(loop, address)`: a bus at an address of your own (a test's private bus).
- Permissions by program, as Hyprland's: `permissions { rule("/usr/bin/grim", "screencopy", "allow"); default("clipboard", "deny") }`
  (config.json `permissions { rules, defaults }`) for the features `screencopy`, `window-list`,
  `clipboard`, `panels`, `lock`, `monitors`, `gamma`; `"ask"` (screencopy) holds a program's
  pictures until `askPermission` answers. `Display.mayUse(client, feature)` and
  `addPrivilegedGlobal(type, version, feature)` underneath; `ScreenCapture.asking`.
- `primarySelection` (middle-click paste, on by default) and `adaptiveSync` (VRR on every monitor
  without a setting of its own).
- `addRule { }` / `removeRule(rule)` and `addPanelRule { }` / `removePanelRule(rule)`: rules a
  configuration read again can replace.

### Fixed
- An idle-inhibitor (a video) that began while the computer already counted as idle was not
  heard until someone touched a key: idle watches now hear "someone is back" as soon as
  something keeps the computer awake (as wlroots does).

## [0.1.4] - 2026-10-29

### Added
- Caulis' own Maven repository on GitHub Pages, `https://aristarkhkenebas.github.io/caulis/maven`,
  with every release from 0.1.3 on. Add it next to `mavenCentral()` (README and the getting-started
  guide show how, limited to the `io.github.aristarkhkenebas` group). The project template uses it.
- `dev.caulis.ffi.Processes`: one way to start programs, by default straight through the C
  library's `posix_spawn` (`processStart = Processes.Method.NATIVE`; `Method.JAVA` is Java's own way).
  Use it for programs of your own too.
- `javaUpdatedNotice`: a notice, shown once, when the system updated Java under the running
  compositor (null: only logged). Restart when convenient.
- The watchdog says when a stall was a garbage-collection or swap pause.
- The publish scripts know Central's limits (`ci/publish-central.sh`) and publish to GitHub Pages
  (`ci/publish-github-pages.sh`).

### Changed
- Programs are started without Java's spawn helper, so starting programs keeps working after a
  JDK upgrade while the compositor runs (before, every start failed with "Failed to exec spawn
  helper" until a restart).
- A program that cannot start is logged with the real reason; "is not installed" only when it
  really is not there.

### Fixed
- No errors from event handlers while the compositor quits.

## [0.1.3] - 2026-10-29

### Changed
- `config.kts` (`caulis-script`) is compiled in a short-lived Java of its own, only when the
  script changed; the Kotlin compiler never stays in the compositor's memory. Its options and time
  limit: `KotlinScriptConfig.compilerJvmOptions` and `compilerTimeoutSeconds`.
- Lower memory use and less CPU while idle.
- The screenshot chooser starts on choosing a part each time; `ChooserBehaviour(rememberKind = true)`
  brings back the last kind, `clickPicksWindow = true` lets a click take the window under the pointer.

### Fixed
- **The keymap sent to programs (`wl_keyboard` keymap fd) was broken, so some programs, terminals
  in particular, could not start.** Update if you are on 0.1.2.
- Key bindings that stayed pressed ("stuck") after their keys were released.
- Two monitors with different sizes and scales.
- In the headless backend (tests), Caulis no longer takes over the desktop's notifications.

## [0.1.2] - 2026-10-27

**Breaking:** the API changed in binary-incompatible ways (new settings and parameters), so
programs built against 0.1.1 must be rebuilt against 0.1.2. Animations are now **off by default**
(before, windows glided to new places): turn them on with `animations { enabled = true }` (see
the animations section of the getting-started guide). Version 0.2.0 was prepared in the sources
for a while but never published; this release is 0.1.2.

### Added
- Hyprland-style animations, each by name (`windowsIn`, `windowsMove`, `workspaces`, `overview`,
  `minimize`, fades, ...) with styles, Bézier and spring curves; in Kotlin, Java, config.json and Lua.
- Autostart of programs, a smooth startup reveal (the desktop fades in once ready), an optional
  startup sound (built-in presets or a file), and notes on using a JDK AOT cache for a faster start.
- Special workspaces (Hyprland's `special`): toggle, move to and out of them, rules to open there.
- Border gradients and shaders.
- Drag and drop between programs.
- A focus-stealing gate: programs cannot take the focus whenever they like.
- An internal lock screen in the compositor, with hardening of the lock (nothing visible or usable
  but the lock).
- Starting programs: `spawn`, the session bus (`sessionBus`), `programEnvironment` for programs
  started some other way, and the environment handed to systemd and D-Bus on a real screen
  (`XDG_SESSION_TYPE`, `XDG_CURRENT_DESKTOP`).
- Keyboard: layouts change while running, a layout API and action, layout switches on keys the
  compositor takes, shortcuts by Latin keys on any layout, Num Lock, `applySettings`.
- Touch screens (`wl_touch`) and modal dialogs (`xdg-dialog-v1`, X11 `_NET_WM_STATE_MODAL`).
- Clipboard: data in several formats, reading the clipboard as bytes.
- Screenshots (`caulis-screenshot`): a redesigned chooser with a toolbar and tips, selection mode,
  whole windows over an overview, the wallpaper behind windows, sharp pictures put together from
  windows, file names, JPEG, a command to run afterwards, a countdown, its own words and keys.
- Notices: cards, a copy button, buttons of your own, calmer look; they take clicks before widgets.
- Widgets hear presses outside them (menus can close); `ComposeWidget` scenes bigger than their area,
  appearance animated by the compositor, prewarming.
- A wallpaper drawing level, prompt frames for windows waiting for a size, `Window.caughtUp`.
- For tests: simulated pointer and key input (`simulatePointer`, `simulateMotion`, simulated keys).
- A colour palette, log throttling, a hook for your own locker, a `fullRedraw` switch.
- Monitors are named in `xdg-output` (Qt picks the right cursors).

### Changed
- The desktop is usable from the first monitor on.
- Focus follows the mouse only while no widget has the keyboard.

### Fixed
- Many fixes from code review: clipboard writers, focus with modal dialogs, shortcuts on any
  layout, the lock screen and touches, screenshots, overlay keys, blur on partial redraws.

### Security
- Lua configuration runs in a sandbox with limits.
- D-Bus calls check who sent them.
- Lock screen hardening (see Added).

## [0.1.1] - 2026-10-26

### Added
- Light and dark for programs, with a schedule (fixed times or sunrise and sunset): through the
  desktop portal's settings and GSettings; action `color-scheme dark|light|default|toggle|auto`.
- Raw input hooks.

### Changed
- Smaller releases: javadoc jars are a stub page.

### Fixed
- Widgets, Compose (`caulis-compose`) and D-Bus fixes after review (hover, keyboard, key repeat,
  focus, file descriptors in messages).

### Removed
- **Breaking:** the optional `caulis-cursor-bibata` module (0.1.0 stays on Central). Caulis' own
  cursors are the default.

## [0.1.0] - 2026-10-25

The first release on Maven Central.

### Added
- A Wayland compositor library for the JVM in Kotlin (JDK 27, Foreign Function & Memory API, no JNI):
  its own Wayland protocol code generator and server, GPU rendering (EGL, GBM, GLES), linux-dmabuf,
  damage tracking, direct scanout, a hardware cursor plane.
- Three ways to run: nested in another session, on a real screen (libseat, atomic DRM, libinput,
  hotplug, watchdog) and headless.
- Window management: maximize, fullscreen, minimize, move, resize, key bindings, workspaces,
  several monitors, scale (fractional too), monitor modes, transforms and mirroring.
- `caulis-wm` with a Kotlin and Java DSL; `caulis-tiling` with a layout language and many built-in
  layouts (binary tree, i3-like containers, scrolling columns, newm-like grid canvas), scratchpads,
  overview, touchpad gestures.
- Layer shell (panels, docks, wallpapers, launchers), window effects (rounded corners, borders,
  shadows, blur, opacity), title bars, screen locking (`ext-session-lock`), cursor themes,
  screenshots and screen sharing, XWayland, everyday protocols (data-control, primary selection,
  activation, idle, pointer constraints, output management, gamma, ...).
- Configuration as `config.json` (with a JSON Schema and Nix options), `config.lua` (`caulis-lua`)
  and `config.kts` (`caulis-script`); hot reload of the configuration and of your code
  (`caulis-reload`); window rules, animations and backgrounds of your own, shaders from files.
- An IPC socket described in `caulis.proto` (`caulis-ipc`, `--do`, `--state`, `--events`).
- The window director, drawings, widgets, background views, D-Bus export, Compose widgets
  (`caulis-compose`), `caulis-screenshot`.
- A project template (`templates/new-compositor.sh`), examples, a getting-started guide, API docs,
  a Nix flake with NixOS and Home Manager modules.

[Unreleased]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.13...HEAD
[0.1.13]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.12...v0.1.13
[0.1.12]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.11...v0.1.12
[0.1.11]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.10...v0.1.11
[0.1.10]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.9...v0.1.10
[0.1.9]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.8...v0.1.9
[0.1.8]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.7...v0.1.8
[0.1.7]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.6...v0.1.7
[0.1.6]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.5...v0.1.6
[0.1.5]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.4...v0.1.5
[0.1.4]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.3...v0.1.4
[0.1.3]: https://github.com/AristarkhKenebas/caulis/compare/v0.1.2...v0.1.3
[0.1.2]: https://github.com/AristarkhKenebas/caulis/compare/414611b...v0.1.2
[0.1.1]: https://github.com/AristarkhKenebas/caulis/compare/f26cfdd...414611b
[0.1.0]: https://github.com/AristarkhKenebas/caulis/tree/f26cfdd
