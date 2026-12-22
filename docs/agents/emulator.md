# Verifying on the emulator

The server has one Android emulator (AVD `wey-ya`, 1080x2400), shared by every session. Drive it with the `agent-device` CLI over Bash; its usage is in `agent-device --help` and `agent-device help workflow`. This file holds only what the help does not say. The emulator is for exploring a change and collecting evidence; regression coverage belongs in unit tests.

Start every Bash call that runs `./gradlew`, `adb` or `agent-device` with `. /etc/profile.d/android.sh`: sessions do not load it.

Run the commands below from the repo root, replacing `<s>` with a name unique to your session and free of `/` (the ticket id, `tre-123`).

## 1. Build

```bash
. /etc/profile.d/android.sh && ./gradlew assembleDebug
```

The APK is `app/build/outputs/apk/debug/app-debug.apk`.

## 2. Take the emulator

`wey-ya-emulador <command>` takes the lock, boots the AVD headless, runs the command and shuts the emulator down when the command exits. While another session holds the lock, the call waits up to 30 minutes; then it prints `ocupado` and exits 75. On 75, report the emulator as busy and stop.

To keep the emulator across Bash calls, run this hold in the background:

```bash
rm -f /tmp/wey-ya-<s>.on
wey-ya-emulador sh -c 'touch "$0"; n=0; while [ -e "$0" ] && [ $n -lt 900 ]; do sleep 2; n=$((n+1)); done' /tmp/wey-ya-<s>.on
```

The emulator is yours once the file exists, and stays yours for 30 minutes or until you delete the file:

```bash
timeout 540 sh -c 'until [ -e "$0" ]; do sleep 5; done' /tmp/wey-ya-<s>.on
```

Exit 124 means another session still has it: run the wait again, unless the hold already exited with 75.

## 3. Install and open

```bash
agent-device install com.weyya.app app/build/outputs/apk/debug/app-debug.apk --platform android
agent-device open com.weyya.app --platform android --session <s>
```

Install first: with a session open, `install` fails with `DEVICE_IN_USE`.

`open` prints the interactive snapshot. The state texts are not interactive: the blocking mode (`Disabled`, `Blocking unknown callers`) and the counters (`Today: N blocked`, `Total: N`) appear only in the full tree:

```bash
agent-device snapshot --force-full --session <s>
```

The AVD keeps state between boots: role, permissions, protection, history and launcher widgets are whatever the last session left. When the check depends on the initial state, reset it before `open`, then grant what section 5 lists:

```bash
adb shell pm clear com.weyya.app
```

## 4. Evidence for the PR

- **Text:** paste the snapshot lines that show the change into the PR body, before and after. For a flow, before and after the action. For a UI change, before is the same screen on a build of `origin/main`, made in a throwaway worktree.
- **Screenshots:** `agent-device screenshot /tmp/<s>/<name>.png --session <s>`. They live in the orphan branch `pr-evidence`, one folder per PR, never in `main`. Open the PR first to get its number:

```bash
git fetch origin pr-evidence
git worktree add /tmp/pr-evidence-<s> origin/pr-evidence
mkdir /tmp/pr-evidence-<s>/pr-<number> && cp /tmp/<s>/*.png /tmp/pr-evidence-<s>/pr-<number>/
git -C /tmp/pr-evidence-<s> add pr-<number>
git -C /tmp/pr-evidence-<s> commit -m "docs(evidence): add screenshots for PR #<number>"
git -C /tmp/pr-evidence-<s> push origin HEAD:pr-evidence
git worktree remove /tmp/pr-evidence-<s>
```

Link each one from the PR body as `https://raw.githubusercontent.com/samumirandam/wey-ya/pr-evidence/pr-<number>/<name>.png`.

## 5. Blocked call

The role and the permissions are granted only through `adb`. Grant them before `open`, or the app opens on a permission dialog:

```bash
adb shell cmd role add-role-holder android.app.role.CALL_SCREENING com.weyya.app
adb shell pm grant com.weyya.app android.permission.READ_CONTACTS
adb shell pm grant com.weyya.app android.permission.READ_PHONE_STATE
```

Protection is on when the main screen shows `Deactivate protection`. If it shows `Activate protection`, press it.

Call from a number that is not a contact (the AVD has no contacts), then check:

```bash
adb emu gsm call 5550004444
adb shell dumpsys telecom | grep -c 'state=RINGING'      # 0: the call did not ring
adb logcat -d | grep 'onCallFilteringCompleted'          # mIsBlocked=true
adb shell content query --uri content://call_log/calls --projection number:type   # type=6: blocked
```

In the app, `Today: N blocked` goes up by one and History lists the number. A count of `RINGING` above 0 means the call got through: end it with `adb emu gsm cancel <number>`, and check that protection is on and both permissions are granted.

## 6. Widget

The session opened on the app keeps working on the launcher:

```bash
agent-device home --session <s>
agent-device snapshot -i --session <s>
```

Each widget is a `[group]` under `[launcherappwidgethostview] "Wey Ya!"`; its label is its content (`Inactive, 0`, `Active, Unknown only, 1`). Target it by ref: a selector whose value has a comma does not match.

To add one: `longpress 900 1300 1000` (an empty point of the home screen), press `text="Widgets"`, `fill 'label="Search"' "Wey"`, press the `Wey Ya!` group, press the `[widgetcell]`, press `text="Add"`. A resize frame stays around the new widget until the next `home`.

## 7. Release the emulator

```bash
agent-device close --session <s>
rm /tmp/wey-ya-<s>.on
```

Done when this prints nothing (allow 30 s):

```bash
pgrep -fa '[q]emu-system'
```

## When it fails

- **`open` lands on a `System UI isn't responding` dialog:** run `agent-device alert accept --session <s>`; `press` on its buttons is refused.
- **`adb not found in PATH` from agent-device while `which adb` finds it:** the agent-device daemon outlived the directory it was started in. Run `agent-device daemon stop` and repeat the command; the emulator stays up.
- **`adb shell uiautomator dump` dies with `Killed` (exit 137):** an agent-device session is open. Read the screen with agent-device, or `close` the session first.
- **`adb` commands stop answering mid-session:** the hold hit its 30 minutes and the emulator shut down. Start again from section 2.
