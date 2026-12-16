# Working on Herdr for Android

For any agent (Claude or otherwise) changing this app. Read
`docs/ROADMAP.md` first: roles, process, priorities and decisions.

## Ground rules

- **This repository is the only copy** (the `android/` folder of
  Javamomma/herdr-app-android). Work on a branch, open a pull request
  to `master` with green CI. No changes kept only on a phone, a Mac or in a
  chat. The engineering lead (a Claude session) reviews and merges.
- **Herdr 2, not herdr.** The app talks to **herdr-core** (`hc connect` over
  SSH, framed JSON-RPC: `protocol/`). It is not a client of the herdr terminal
  multiplexer's socket API. Don't add a second protocol.
- **No GPL code** (Terminal Spike, Herdr Mobile, …): ideas are fine, code is
  not. The app is Apache-2.0.
- **Keep the core small.** Prefer what herdr-core already offers (`terminal.*`,
  `doc.*`, `machine.exec`, `file.read`) over new machinery on the Mac.
- **Commits:** lowercase conventional, one line (`feat: …`, `fix: …`).

## Layout

- `protocol/`: plain Kotlin, JVM-tested. `CoreClient` (framing, calls, streams),
  `EventLines` (event stream), `Layout` (the shared `herdr-app` document and
  its split tree), `Prompts` (reading an agent's question), `DemoCore` (a
  pretend core for the demo and tests).
- `terminal/`: plain Kotlin VT engine (`Emulator`), keys, paste, mouse. JVM-tested.
- `app/`: Android. `Session.kt` is all state and every change; `term/` the
  terminal view; `ui/` Compose screens; `Alerts.kt` notifications, the
  background service and the widget; `ssh/` connection and keys.

## Check before a pull request

```sh
./gradlew :protocol:test :terminal:test   # fast, no Android SDK needed
./gradlew :app:assembleDebug              # needs the Android SDK (CI does it)
```

New logic that doesn't need Android goes in `protocol/` or `terminal/` with a
test. UI changes: make sure the demo still shows them (`DemoCore`), since CI
takes screenshots of the demo on Fold-sized screens (`scripts/screenshots.sh`)
and, on pull requests that touch code, runs `scripts/safety-check.sh` on the
same emulator.

## Verify

Base branch: master

```sh
cd android && JAVA_HOME=/opt/homebrew/opt/openjdk@21 ./gradlew --no-daemon :protocol:test :terminal:test
```

The Mac mini has JDK 21 from Homebrew but no Android SDK; the APK build is
checked by the `android` GitHub Actions workflow.

## Design notes (why it is the way it is)

From the 2026-11-12 repair build. Read before changing these paths.

- **Send (Type box)** goes through the core's `terminal.send` (bare Enter:
  `terminal.keys`), not the terminal stream, because only an RPC gets an
  answer. `sendMessage` (`protocol/Send.kt`) maps it to `SendOutcome`:
  reply = Accepted, refusal or nothing written = Rejected, timeout or lost
  link after writing = Unknown. The draft is cleared only on Accepted and
  nothing is resent. Rejected: acking stream writes (flushed to SSH is not
  delivered).
- **Answer buttons** carry the question's `mark` to `Session.choose`, which
  re-reads the screen and sends only when `Prompts.pick` sees the same mark;
  the notification path (`answerShown`) uses the same mark. Risky options and
  every option of a dangerous question need a hold.
- **The mark** (`Prompts.question`) hashes, without whitespace, the last 6
  lines above the options (8 with none), extended up to the prompt's own box
  or rule, at most 40 lines. Only box-drawing lines count as rules. Rejected:
  a fixed 40 lines (the app reads only the visible screen, so keyboard,
  fold and resize would change the mark and refuse real answers). Known gap:
  an unboxed command longer than the cover is hashed only at its tail.
- **Committed keyboard text** is a paste only when a line break is followed
  by more text (`Keys.commitsAsPaste`); many keyboards commit Enter as "\n".
- **Left panel**: `LeftPanel` (`protocol/`) decides what the button and Back
  do. Hidden/shown on the wide layout is a phone preference
  (`view` prefs, `sidebarHidden`), never part of the shared layout document.
  The drawer's swipe-to-open is off so sideways drags stay with the terminal.
- **Watching** (`Watch` in `protocol/`, `TerminalController`): a terminal opens as an
  observer (`terminal.attach` with `observe` + `resize_notifications`), so the
  Mac keeps its size. The core sends the size (a RESIZE frame) before the
  paint and ignores an observer's typing and size; the view scales the grid to
  fit (`Watch.fit`, text no smaller than 6 sp, bottom-left kept in view, sideways
  drag pans). The first typing, keyboard or key-row key calls `takeControl`:
  detach, reattach as a typing viewer at the phone's grid, then send what was
  typed meanwhile (`held`, at most 64 KB). Type box and answers are core calls
  and need no control. Not watched: cores without `resize_notifications`
  (before 0.1.17), the setting off, and terminals at the core's headless size
  (200×120: no window shows them). Rejected: watching only on the cover
  screen, or scaling up small grids.
- **Watching and selecting together**: `cellAt`, `endNear` and the highlight use the same fit and pan
  as the drawing (screen = fit applied to content). Long-press, dragging an end, tapping to clear, Copy,
  Select all and Clear never take control; Paste, the keyboard and key-row keys do (held input, `HeldInput`:
  once something is dropped for size, everything after it is too). A vertical drag on a mouse or alternate-screen
  program does nothing while watching (a wheel report would be typing). A new attach or a RESIZE clears the selection.
  The selection bar replaces the "Watching" label in the same corner.
- **Scrollback lines are trimmed**: `Line.text(col)` returns a blank past the
  end; use `Emulator.wordAt` for word selection.
- **Terminal selection** (`Select`, `Sel`, `Clip.limit` in `terminal/`): the bar has Copy,
  Select all, Paste, Clear; no Cut (the terminal is not editable text). Select all runs from
  the oldest scrollback line to the last non-blank row (alternate screen: the screen only).
  A drag that starts within ~28 dp of a finished selection's end moves that end; a touch
  there that does not move is still a tap and clears. Copies are held to `Clip.MAX_CHARS`
  (200,000 characters, ~400 KB as UTF-16, under Android's ~1 MB transaction limit), keeping
  the newest text, with a notice. Bar Paste and key-row Paste share `clipboardText`; the key
  row still pastes into the draft only while the message box has focus.
- **Pins and seen** (`Seen.kt` in `protocol/`: `Seen`, `SeenTracker`, `LabelQueue`, `Pins`, `Looking`, `Alerting`;
  `docs/labels.md` at the repo root is the contract): labels `herdr.seen=<turn>` and `herdr.pinned=1` (unpin writes it
  empty) go through `terminal.label`, the same call for local and remote (`mac/t7`) terminals. Shown state: blocked/
  error/working as reported, else done when `turn > seen`, else idle; no label keeps the reported state.
  - *Looking* (`Looking.panes`, inputs from `Workspace`, `Session.attended`, `Session.appLocked`): app in front, screen
    on and past the keyguard (`MainActivity` onResume/onPause and a screen receiver), no app lock (set before
    `setForeground(true)` on start), and the pane really drawn: a stack's active child only, the zoomed pane alone (a mod
    pane means nobody), folded with several panes the one drawn, not the agents home, not the open folded drawer, not
    settings/Files/saved commands over it; a peek counts alone unless a panel is over it. Going away clears `visible`.
  - *Writing seen*: once per turn, decided the first time a turn is on screen (a later "mark unread" is not overruled),
    only to raise it or when missing; leaving forgets the decision (also while disconnected: the bookkeeping runs without
    a link). Our own write shows at once until the core's label changes. A failed raise is not retried for 30 s (no flicker).
  - *Mark unread* writes `turn - 1` (never at turn 0) and is held: not raised again for that turn until the terminal has
    been on screen after the mark, then off screen, then on screen again (the menu lives in the drawer / agents home, so
    closing it is not coming back). A new turn or Mark read ends the hold.
  - *Writes* are serialised per terminal and label, latest wins (`LabelQueue`), so a raise then a mark cannot land
    reversed, and a failure belongs to its own write. The tracker is reset when the host changes (addresses like `t1`
    collide) and on disconnect; a lost link only drops writes in flight.
  - *UI*: long-press menu; swipe right reveals Pin and Read/Unread (reset when the action count changes); nothing on a
    left swipe (it only closes an open row). Without a link, pin and mark say "Not connected to the Mac".
  - Alerts say "done" when the turn rose or the agent was working (`Alerting`), so a mark unread elsewhere is not news.
  Rejected: marking the whole tab seen (the old bug), and rewriting seen on every update.
- **Queue** (`Queue.kt` in `protocol/`, `ui/QueueSection.kt`, `Session.refreshQueue`): a read-only section above the
  agents in the left panel and the cover-screen list. The only source is the Settings command (default
  `python3 ~/cos/scripts/panel/panel.py queue`, which already leaves out private work; empty = Queue off), run as
  `machine.exec` `["sh","-c",command]` on the core's own machine (no `on`), 10 s client timeout (the core's own limit is
  60 s), never built from item data. Parse is tolerant (unknown fields ignored, entries without `id`/`title` skipped, non-array
  is `BadOutput`); `kind` starting "agent" is dropped (the agents list shows those); order kept; 100 items, 512 KB, fields
  cut. Item text is untrusted: plain `Text` only; a `url` opens by VIEW intent only if http/https (else text), a `file` only in
  the in-app Files panel on the core's machine (`Session.filesLocal`), never an intent; nothing from an item is sent to a
  terminal or run, and `verbs` are ignored (actions come later). Items are only in memory, never saved. Refresh: on
  coming on screen (unless tried in the last 30 s), then every 3 minutes, only while composed and the activity is RESUMED;
  a failure keeps the last list, stale. The Settings field edits a draft (`QueueDraft`); only Save changes the command, so nothing half-typed runs. The refresh runs only while the section is drawn (`Looking.queueShown`: drawer open / wide panel / agents home, no dialog, app resumed). `QueueModel` drops answers from a cleared state or another core (cleared on disconnect, demo, new host); a cancelled refresh is not a try. Queue files open by exact path in Files on the core's machine with no terminal action (`filesLocal`, `fileExact`). Rejected: another source, background refresh or notifications, `$SHELL -lc`.
- **Attach a photo** (`Attach` in `protocol/`, `AttachPath` in `terminal/`, `Photos.kt`, `ui/Attach.kt`, `Session.attachPhoto`):
  the core's `terminal.put` (`terminal`, `name`, `data` base64, at most 8 MB raw; reply `path`, `bytes`) writes to a folder of its own
  beside the terminal on the terminal's machine (removed with the terminal), so nothing lands in a project's `git status`; the
  call does not let us pick the place, only the name, and `machine/t7` addresses work. Only `put` is used: no `machine.exec` fallback;
  a core without `terminal.put` in its hello says to `hc update`. Pictures come from the photo picker (`PickVisualMedia`, images) or a
  share (`ACTION_SEND`, image type, one image, `content` addresses only, extra read without a cast): read through the content URI, no
  permission. A share is ignored when the activity is restored or launched from history, and dropped (with a notice) if the connection fails
  before the chooser is answered. **The request is one frame on the connection's single writer**, so keys, credits and Send wait behind it:
  hence a small cap and, while a terminal is uploading (`Session.attaching`), Send and answers to it are off (`Attach.blocksSend`).
  Shrink ladder (`Attach.LADDER`, first that fits 2 MB): 2000 px q85, 2000 q70, 1600 q70, 1280 q70, 1280 q55, then refuse; upright by EXIF,
  re-encoded (drops location); a PNG source stays PNG unless it is over 1.5 MB and 3x the JPEG (or over the cap; alpha is drawn on white
  then). Name `photo-yyyyMMdd-HHmmss.jpg|png`, never the original. The path goes into the draft through `Session.insertAttached` (current
  draft, cursor last seen for exactly that text, else the end; never from a composable's old state) with `AttachPath.insert`: a space before
  unless at the start or after white space, one after unless at the end or before white space; single-quoted (`'` as `'\\''`) unless only
  `A-Za-z0-9_@%+=:,./~-`; any control character or over 1024 characters is refused. Timeout 20 s + 1 s per 50 KB of base64, max 3 min.
  Cancel interrupts: a frame still queued is taken back (`CoreClient.call`), and the next upload waits until the worker has stopped and
  the writer is idle (`CoreClient.idle`). Local failures (storage, memory) have their own notice with no path. A failure leaves the draft
  alone. Never takes control while watching. Temp file in `cache/attach`, swept after every upload and at start. Rejected: writing the
  picture through `machine.exec`.
- **Find and helpers** (`Find`, `AgentTree` in `protocol/Find.kt`, `ui/FindPanel.kt`, `Session.findItems`/`showTerminal`/`helpersOpen`): the
  search button (agents list in the left panel, and the cover screen's list) replaces the list with `FindPanel`; it searches every live terminal of
  the core (`Session.terminals`: agents and plain shells, all spaces and tabs, all machines), not only agents. Every typed word must be found
  in name, title, folder or machine (case-insensitive); ranking per word: name prefix, name, title, folder, machine, ties in the usual order;
  empty query = everything, pinned first. A result shows its `space › tab` (`Find.where`; "no tab" for a terminal without a pane). Tap = `showTerminal`:
  the pane's space and tab with focus, else its parent's tab and a peek (the same "Keep as tab" path), then the search closes; Back or the clear
  button (when empty, closes) too. A pull-down to open was left out (it would fight list scrolling and the Queue). Helpers: the terminal record's
  `parent` (the old flat "worker" tag was `parent != null`, still shown for a helper whose parent is not in the list). `AgentTree.build` groups the
  agents (already pinned/urgency ordered) under the top ancestor (one visual level), cycles end at their first member, an unpinned parent rises
  to its most urgent helper, a pinned helper never lifts it into the pinned rows. Open by default when any helper is blocked, error or done-unread
  (`AgentTree.expanded`), else folded with "N helpers"; the person's choice is per parent in memory only (`Session.helpersOpen`). Menu and swipe are
  the same rows. Rejected: matching space or tab names (they are shown, not searched), saving fold state, and swiping the pane title bar for
  the next pane (not added: it cannot be checked without the phone and risks the terminal's sideways drags).
  Review fixes: a blocked or error helper is always shown whatever fold was chosen (done-unread may stay folded; the folded header says
  "2 helpers · 1 done"); `helpersOpen` and `stackShown` are cleared with the seen tracker (disconnect, new host, demo). A jump drops a zoom on another
  pane and, for a hidden stack child, sets `Session.stackShown` (this phone's own choice, read by `activeChild`/`drawnPanes`, never written to the
  layout document: the app has no stack switcher that writes it). Find closes when its panel is not shown (no Back swallowed, focus cleared), refuses
  a terminal that closed meanwhile (notice), needs a non-blank query for Enter, and is computed only while composed from one terminal-to-place index
  (`placeIndex`, rebuilt on layout change) and `derivedStateOf`. `parent` for a remote helper is unverified against a real remote core (no machine
  here, `hc rpc` absent): `AgentTree.resolveParent` tries `machine/parent` first, then the value as given. A parent chain through a plain terminal
  goes to the nearest agent (`AgentTree.nearestAgent`).
- **Reading** (`Reading`, `ReadDoc`, `Chunks`, `Reply` in `protocol/Reading.kt`, `ui/Reader.kt`, `ui/Panels.kt`, `Session.readFile`): `file.read` takes
  `offset` (counted from 1: `files.rs` rejects 0 and skips `offset - 1` lines) and `limit` in **lines** (we ask for 20,000); the core also stops at 8 MB
  of whole lines. The answer has `first`, `last`, `lines`: cut is `last < lines`; "Load more" is one read at `last + 1`, joined by `ReadDoc.more`
  (only the new text is cleaned and split; no new line = "Nothing more could be loaded"; an answer that does not follow on = the file changed, reload).
  The first read must answer `first == 1`. Loading stops at 4 MB (`CEILING_BYTES`, said in the notice). Bytes are counted once in `FilePart` and kept as
  a total; reading, cleaning, splitting and Copy all run on `Dispatchers.Default`. A non-UTF-8 file is the error kind `not_text`; valid text with more than
  1 in 20 NUL/control/U+FFFD in its first 8,000 characters is also called binary: one notice, no drawing.
  What is drawn and copied is `Reading.display(raw)`: CRLF to LF, every other control or text-direction character one U+FFFD with the notice "Hidden
  control characters were replaced". Blocks (`Chunks`): each ends with its own `\n` except the last, so a copy across a block border keeps the lines
  (Compose joins selectables with nothing); the empty line a trailing break adds is cut off by a layout modifier, and a blank last line is a spacer.
  Up to 60,000 characters it is ONE block in a scrolling `Column` (Select all reaches everything); above, blocks of 200 lines / 8,000 characters in a
  `LazyColumn` (no freeze), where a selection only reaches what is composed: a standing line says so and "Copy all" (first 200,000 characters kept, the
  notice gives the numbers) copies the loaded text. A line over 8,000 characters is cut (never in a surrogate pair, combining mark or ZWJ sequence); its
  pieces keep the line's colour but are drawn as separate rows. Wrap (default on) is `viewPrefs` `wrapLines`; the font is the terminal's `font` setting held
  to 10-16 sp. Not measured on a device: the 60,000 limit, the 200-line block and the trailing-line trim. Changes uses the same viewer with per-line colours.
  **Last reply** is the terminal record's `status.msg` (OSC 7501 `msg`), `Agent.reply` after `Reply.clean` (escape sequences, controls and direction overrides
  removed; plain `Text`, never linkified or run). The Mac helper's cut at 600 characters is not in the core's source: `Agent.replyMaybeCut` is true only
  when the RAW reply is exactly 600 characters (decided before trimming; longer or shorter ones are not cut), and the sheet says "may be cut short".
  The card shows the reply only for done/idle agents (`Reply.showsOnCard`); a blocked or working card keeps its terminal tail. `Reply.excerpt` keeps 4 (cover) or
  3 (list) lines; "Show all" when it left text out, the card clips it, or it may be cut. The sheet (`session.replyOpen`, cleared with the view) never attaches or
  shows a terminal and counts as a dialog over the panes (`Looking.dialogOver`), so nothing under it is marked seen. A later build could read the full reply
  from the agent's transcript (label `claude.transcript`): not done, by decision.
- **Signing and login** (2026-11): `app/debug.keystore` is public, so a debug-signed APK is
  not trusted with the phone's SSH key. Release builds fail (`requireReleaseKey` in
  `app/build.gradle.kts`) without `HERDR_KEYSTORE` and its password; there is no debug-key
  fallback. CI builds the release APK only where secrets exist and checks its certificate
  against the fingerprint in `RELEASING.md`. Login is by the phone's key only: no password
  field or stored password (`Login` in `protocol/`; the old `"password"` secret is deleted at
  start, a saved `"password"` auth reads as key). Debug builds still use `debug.keystore`.
- **Status posts are paced** (`Paced` in `protocol/`, `HerdrApplication.status`): agent and connection events arrive many
  times a second, and Android drops ("sheds") an app's notification posts above 5 a second, real agent alerts included. The
  watching notification is posted only when its title or text changes (`Notifier.watchText`), the widget only when its counts or
  detail line change (`AgentsWidget.shown`), each at most once a second; a change inside that second is posted when it is up,
  as things are then. The service's start always posts (`watching(true)` forces), its stop forgets what was shown.
  `Notifier.settle` (run for every calm agent on every event) cancels once per agent until it is notified again (`cleared`).
  Rejected: building the notification on every event and letting Android drop the extras (the 2026-12 shedding bug).
- Decisions and user-facing notices that need tests live in `protocol/` and
  `terminal/` (`LeftPanel`, `SendOutcome`, `Clip`), since `app/` has no tests.

## Report back

In the pull request description:

1. What it does for the person using it, in a sentence or two.
2. What you changed, file by file, briefly.
3. How you checked it: tests run, on a device or not, screenshots.
4. Anything unfinished, risky, or that needs a decision.

Keep a pull request to one thing. Draft until it builds.
