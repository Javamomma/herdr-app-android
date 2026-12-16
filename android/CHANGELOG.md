# Changelog

## [Unreleased]

### New
- Sign-in is by this phone's key only: the Password option is gone, a password saved by an older version is deleted, and a saved password profile now uses the key.
- Release builds are signed with a private key and refuse to build without it (the app is not yet released this way).
- The left panel can be hidden at every width with one tap, and Back hides it. Folded, it opens with the button (swiping from the edge is off, so sideways drags stay with the terminal).
- Paste sits beside Esc and goes to the box you are typing in; it says "Nothing to paste" when the clipboard has no text.
- Unnamed tabs show their agent's title, else their number.
- Looking at a terminal no longer resizes it on the Mac. The phone watches it at the Mac's size, shrunk to fit (drag sideways when it is wider than the screen), with "Watching · tap to type" in the corner. Tapping it, opening the keyboard or pressing a key takes it over at the phone's size, as before. Sending from the Type box and answer buttons work while watching. Turn it off in Settings: "Watch without resizing the Mac". Needs herdr-core 0.1.17 or newer; older cores, and terminals no window is showing, open as before.
- Terminal selection bar: Select all (everything, scrollback included; blank lines at the bottom are left out) and Paste, beside Copy and Clear. After a long-press, drag either end of the selection to adjust it.
- A very large copy is cut to its newest 200,000 characters, and a notice says so, instead of failing on Android's clipboard limit.

- Pin an agent, or mark it read or unread: long-press it in the agents list or on the cover screen, or swipe it to the right to show Pin and Read/Unread. Pinned agents go first in the list, on the cover screen and in the widget. Pins and "seen" are shared with the desktop app and the official mobile app, so an agent you looked at there is not "done" here. There is no swipe-left action.
- A Queue at the top of the agents list (the left panel and the cover screen): what is waiting on you, read from a command run on your Mac (Settings, "Queue command"; clear it to turn the Queue off, "Reset to default" restores it). It shows "Queue · 7" (tap to open or fold; the phone remembers), refreshes when it comes on screen and every 3 minutes while it stays there with Herdr in front, says "updated N min ago", and keeps the last list, marked out of date, with the reason and Retry when a refresh fails. Tap an item: a web link opens in the browser or its app, a file opens in Files, anything else shows its text. Read-only: no buttons that change anything, and nothing in the background or in notifications.
- Attach a photo or screenshot: the 📎 button beside Paste opens Android's photo picker (no storage permission), and Herdr is also a share target, so sharing a screenshot from another app asks which agent it is for (the last one you opened is preselected). The photo is shrunk first (longest side 2000 px, JPEG at 85 quality; screenshots stay PNG unless that is much bigger; location data is dropped), uploaded to the agent's terminal on the Mac (works for remote machines too), and its path is put into your message at the cursor. Nothing is sent until you press Send. Needs herdr-core 0.1.21 or newer.
- Find any terminal: the search button on the agents list (left panel and cover screen) filters every terminal of the core, in any space or tab, agent or not, by name, title, folder and machine (every word must match). Each result shows its space and tab; tap one to jump to it.
- Helpers sit under the agent that started them, indented, instead of a flat "worker" row. Fold or unfold them with "3 helpers"; they start open when one needs you (blocked, error or done and unread).
- The Files viewer wraps long lines (a "Wrap" / "No wrap" button, remembered on this phone; no wrap scrolls sideways), uses the terminal's font size, and lets you select text across the whole file with Android's normal handles, Copy and Select all, or "Copy all" (a very big file copies its first 200,000 characters and says so). Hidden control characters are replaced and the viewer says so. A file cut at the read limit says "Showing the first 20,000 of 55,000 lines (…)" with "Load more" (up to 4 MB); a binary file says so instead of showing garbage. Changes (the diff) keeps its +/- colours and gets the same wrap button and selection. Very large files are drawn in pieces, so selection then reaches what is on screen (use "Copy all" for everything).
- An agent's last reply shows on its card: the first 4 lines on the cover screen and 3 in the list, plain text, for agents that have stopped (a blocked or working card keeps its terminal lines). "Show all" opens the whole reply in a sheet you can select and copy. The Mac's helper may cut replies at 600 characters, and the sheet says when that may have happened.

### Fixed
- The "Watching agents" notification and the widget are updated only when what they show changes, at most once a second. They were re-posted on every agent event, more than 5 times a second, so Android dropped most of them and could drop agent alerts too Agent notifications are no longer cancelled again on every event either.
- An agent is only marked seen while it is really on screen with Herdr in front: not when it is hidden by the single-pane cover view, the agents list, the open left panel, settings or Files, or when the app is in the background, behind the app lock, or the screen is off or locked. A "mark unread" made here stays unread until you leave the agent and come back. A "mark unread" is no longer undone while you keep looking at the agent.
- Multi-line text from the keyboard is sent as one paste instead of line by line.
- Long-pressing older text in the terminal no longer closes the app.
- Copy with nothing selected leaves the clipboard alone.
- Send keeps your draft unless the Mac confirmed it, and says what happened: not sent, or maybe sent.
- Answer buttons only answer the question that was shown.

## [0.2.0] - 2026-11-09

### New
- Notifications when an agent needs you or finishes. A blocked agent's notification shows its question, with Allow, Deny and Reply.
- Answers from a notification need the phone unlocked, and are sent only while the agent still shows the question you saw. If an answer can't be sent, a notification tells you.
- A command that can't be taken back (a force push, `rm -rf`) is never a one-tap Allow: answer it in the app.
- App lock with fingerprint, face or PIN. With it on, notifications and the widget name no agent, notifications have no buttons, and the recent-apps view shows no picture of your terminals.
- Closing a pane or tab asks first when an agent or program is running in it.
- Folded, the cover screen opens on your agents; a home-screen widget shows blocked, done and working.
- Saved commands (⚡ on the key bar): type one into the terminal or start it in a new tab.
- Try the demo from the connect screen, no Mac needed.
- Reconnects at once when the phone switches networks.
- A keyboard key (⌨) on the key bar; ^C sits next to Esc.
- Answer an agent's question with its own options, right from the agents list; risky answers need a press and hold.
- Agent cards show the last lines of each agent's screen.
- Opens instantly on what was there last time while it reconnects.
- Tap a web address in a terminal to open it, or a file path to view it.
- Quick phrases and slash commands above the Type box.
- Tells you in Settings when a new version is out.
- New space can start with TUIOS when it's installed on that machine; it reattaches to your last TUIOS session.

### Fixed
- The "Watching agents" notification could stay up with nothing connected after Android restarted the app in the background. It now reconnects, and says so when it isn't connected.
- Disconnecting while a connection was still being made could connect anyway.
- The keyboard came back only after switching tabs when you folded or unfolded the phone.

## [0.1.0] - 2026-11-07

### New
- First version: spaces, tabs, splits and agents shared with the Herdr desktop app, over SSH to herdr-core.
