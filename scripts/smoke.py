import re
import subprocess
import sys
import time

PACKAGE = "com.andatunes.app"


def adb(*args, binary=False):
    out = subprocess.run(["adb", *args], capture_output=True, timeout=120).stdout
    return out if binary else out.decode(errors="replace")


def screen():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    return adb("shell", "cat", "/sdcard/ui.xml")


def tap(label, wait=3):
    for _ in range(10):
        for node in re.findall(r"<node [^>]*>", screen()):
            if f'text="{label}"' in node or f'content-desc="{label}"' in node:
                x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node).groups())
                adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
                time.sleep(wait)
                return
        # An emulator sometimes shows its own "not responding" box.
        if "isn't responding" in screen():
            tap("Wait")
        time.sleep(2)
    shot("failed")
    sys.exit(f"Could not find '{label}' on screen")


def shot(name):
    with open(f"shots/{name}.png", "wb") as f:
        f.write(adb("exec-out", "screencap", "-p", binary=True))


adb("install", "-g", "app/build/outputs/apk/debug/app-debug.apk")
adb("logcat", "-c")
try:
    adb("shell", "am", "start", "-n", f"{PACKAGE}/.MainActivity")
    time.sleep(12)
    shot("1-intro")
    tap("Next")
    tap("Next")
    tap("Get started")
    shot("2-login")
    tap("Skip")
    time.sleep(10)
    for _ in range(3):
        if 'text="Try again"' not in screen():
            break
        tap("Try again", wait=15)
    shot("3-home")
    tap("Library")
    shot("3b-library")
    tap("Explore")
    shot("3c-explore")
    tap("Home")
    tap("Profile")
    shot("4-profile")
    tap("Settings")
    shot("4b-settings")
    tap("Appearance")
    tap("Dark mode")
    shot("4c-dark")
    tap("Dark mode")
    adb("shell", "input", "keyevent", "4")
    time.sleep(2)
    tap("Lock screen")
    shot("4e-lock-settings")
    tap("Preview")
    shot("4f-lock-preview")
    adb("shell", "input", "keyevent", "4")
    time.sleep(2)
    adb("shell", "input", "keyevent", "4")
    time.sleep(2)
    tap("Widgets")
    tap("Add Player", wait=5)
    shot("4g-widget-add")
    if 'text="Add automatically"' in screen():
        tap("Add automatically")
    elif 'text="Add to home screen"' in screen():
        tap("Add to home screen")
    else:
        adb("shell", "input", "keyevent", "4")
    adb("shell", "input", "keyevent", "4")
    time.sleep(2)
    tap("Equalizer")
    tap("Bass")
    shot("4d-equalizer")
    for _ in range(3):
        adb("shell", "input", "keyevent", "4")
        time.sleep(2)
    for _ in range(6):
        if 'text="Song List"' in screen():
            break
        adb("shell", "input", "swipe", "500", "1700", "500", "700", "400")
        time.sleep(2)
    tap("Song List", wait=1)
    adb("shell", "input", "swipe", "500", "1600", "500", "500", "400")
    time.sleep(3)
    size = re.search(r"(\d+)x(\d+)", adb("shell", "wm", "size"))
    width, height = map(int, size.groups())
    adb("shell", "input", "tap", str(width // 2), str(height // 2))
    time.sleep(10)
    shot("5-playing")
    # Open the full player by tapping the mini player.
    adb("shell", "input", "tap", str(width // 4), str(int(height * 0.928)))
    time.sleep(6)
    shot("6-player")
    tap("More")
    shot("6b-menu")
    adb("shell", "input", "swipe", str(width // 2), str(int(height * 0.85)), str(width // 2), str(int(height * 0.45)), "300")
    time.sleep(2)
    shot("6b2-menu-more")
    tap("Sleep timer")
    shot("6c-sleep")
    adb("shell", "input", "keyevent", "4")
    time.sleep(2)
    # Swipe the cover to the lyrics page and wait for the controls to hide.
    adb("shell", "input", "swipe", str(int(width * 0.85)), str(height // 4), str(int(width * 0.1)), str(height // 4), "250")
    time.sleep(3)
    shot("6d-lyrics")
    tap("Lyrics style")
    shot("6e-lyrics-style")
    adb("shell", "input", "keyevent", "4")
    time.sleep(2)
    adb("shell", "input", "keyevent", "4")
    time.sleep(3)
    tap("Queue")
    shot("7-queue")
    adb("shell", "input", "keyevent", "4")
    time.sleep(2)
    tap("Output device")
    shot("8-output")
    adb("shell", "input", "keyevent", "4")
    time.sleep(2)
    tap("Close") if 'content-desc="Close"' in screen() else adb("shell", "input", "keyevent", "4")
    time.sleep(2)
    tap("Home")
    shot("8b-home-recents")
    tap("Profile")
    time.sleep(6)
    shot("9-statistics")

    # The real lock screen player, then the home screen widget.
    adb("shell", "appops", "set", PACKAGE, "SYSTEM_ALERT_WINDOW", "allow")
    tap("Settings")
    tap("Lock screen")
    tap_switch = re.search(r'checkable="true"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', screen())
    x1, y1, x2, y2 = map(int, tap_switch.groups())
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(2)
    adb("shell", "input", "keyevent", "223")
    time.sleep(4)
    adb("shell", "input", "keyevent", "224")
    time.sleep(4)
    shot("10-lockscreen")
    adb("shell", "wm", "dismiss-keyguard")
    adb("shell", "input", "keyevent", "3")
    time.sleep(5)
    shot("11-home-widget")
    adb("shell", "cmd", "statusbar", "expand-notifications")
    time.sleep(3)
    shot("11b-notification")
    adb("shell", "cmd", "statusbar", "collapse")
    time.sleep(2)

    # Open an audio file the way a file manager does.
    import math, struct, wave
    with wave.open("/tmp/test.wav", "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(8000)
        w.writeframes(b"".join(struct.pack("<h", int(3000 * math.sin(i / 3))) for i in range(1600000)))
    adb("push", "/tmp/test.wav", "/sdcard/Music/Amazing_Grace.wav")
    adb("shell", "am", "start", "-a", "android.intent.action.VIEW", "-t", "audio/x-wav",
        "-d", "file:///sdcard/Music/Amazing_Grace.wav", "-n", f"{PACKAGE}/.MainActivity")
    time.sleep(8)
    shot("12-open-with")
    adb("shell", "input", "swipe", str(int(width * 0.85)), str(height // 4), str(int(width * 0.1)), str(height // 4), "250")
    time.sleep(12)
    shot("13-lyrics")
    tap("Lyrics style")
    tap("Word by word")
    adb("shell", "input", "keyevent", "4")
    time.sleep(3)
    shot("14-word-by-word")
finally:
    log = adb("logcat", "-d")
    # Only count crashes of our own app, not of the test tools.
    crashed = f"Process: {PACKAGE}" in log
    for line in log.splitlines():
        if "AndroidRuntime" in line:
            print(line)
    if crashed:
        sys.exit("The app crashed")
print("No crashes")
