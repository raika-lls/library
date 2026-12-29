"""Қолданбаны эмуляторда нақты басып жүріп, әр көріністі бейнеге жазады."""
import json, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

APP = "kz.team.bookdiary"
os.makedirs("demo", exist_ok=True)
events, rec, cur = {}, None, None


def sh(cmd, timeout=60):
    try:
        return subprocess.run(["adb", "shell", cmd], capture_output=True, text=True, timeout=timeout).stdout
    except subprocess.TimeoutExpired:
        return ""


def now():
    return int(re.findall(r"\d+", sh("date +%s%N"))[0])


def log(kind, **kw):
    if cur:
        events[cur].append({"t": now(), "kind": kind, **kw})


def nodes():
    for _ in range(6):
        out = sh("uiautomator dump /data/local/tmp/ui.xml >/dev/null 2>&1; cat /data/local/tmp/ui.xml; rm -f /data/local/tmp/ui.xml")
        try:
            root = ET.fromstring(out[out.index("<?xml"):])
        except Exception:
            time.sleep(0.5)
            continue
        res = []
        for n in root.iter("node"):
            x1, y1, x2, y2 = map(int, re.findall(r"-?\d+", n.get("bounds")))
            for s in {n.get("text"), n.get("content-desc")}:
                if s:
                    res.append((s, (x1 + x2) // 2, (y1 + y2) // 2, y2 - y1))
        return res
    return []


def find(text, part=False, low=80, high=1500, last=False):
    hits = [n for n in nodes() if (text in n[0] if part else n[0] == text) and low < n[2] < high and 0 < n[1] < 720]
    return (hits[-1] if last else hits[0]) if hits else None


def wait(text, part=False, secs=45, **kw):
    end = time.time() + secs
    while time.time() < end:
        hit = find(text, part, **kw)
        if hit:
            return hit
        time.sleep(0.4)
    print("NOT FOUND", text, [n[0] for n in nodes()], flush=True)
    sh("screencap -p /data/local/tmp/fail.png")
    subprocess.run(["adb", "pull", "/data/local/tmp/fail.png", f"demo/fail-{cur}-{int(time.time())}.png"])
    raise RuntimeError(text)


def tap_at(x, y, pause=1.0):
    t = re.findall(r"\d{15,}", sh(f"date +%s%N; input tap {x} {y}; date +%s%N"))
    if cur:
        events[cur].append({"t": int(t[0]), "t2": int(t[-1]), "kind": "tap", "x": x, "y": y})
    time.sleep(pause)


def tap(text, pause=1.0, **kw):
    _, x, y, _ = wait(text, **kw)
    tap_at(x, y, pause)


def swipe(y1=1150, y2=650, ms=600, pause=0.8):
    log("swipe")
    sh(f"input swipe 360 {y1} 360 {y2} {ms}")
    time.sleep(pause)


def scroll_to(text, part=False, high=1330, tries=8, up=False, **kw):
    for _ in range(tries):
        hit = find(text, part, high=high, **kw)
        if hit:
            return hit
        swipe(650, 1150) if up else swipe()
    return wait(text, part, 3, high=high, **kw)


def scroll_tap(text, pause=1.0, **kw):
    _, x, y, _ = scroll_to(text, **kw)
    tap_at(x, y, pause)


def write(*parts):
    for p in parts:
        sh(f"input text '{p}'")


def start(name, lead=1.0):
    global rec, cur
    cur, events[name] = name, []
    rec = subprocess.Popen(["adb", "shell", f"screenrecord --bit-rate 10000000 --time-limit 170 /data/local/tmp/{name}.mp4"])
    time.sleep(1.2 + lead)


def stop(tail=1.5):
    global cur
    time.sleep(tail)
    log("end")
    sh("pkill -INT screenrecord")
    rec.wait(30)
    time.sleep(1)
    subprocess.run(["adb", "pull", f"/data/local/tmp/{cur}.mp4", f"demo/{cur}.mp4"])
    cur = None
    json.dump(events, open("demo/events.json", "w"), indent=1)


def launch():
    sh(f"am start -W -n {APP}/.MainActivity")


def register(name):
    tap("Тіркелу")
    tap("Никнейм немесе телефон нөмірі", 0.4)
    write(name[:3], name[3:])
    tap("Құпиясөз", 0.4)
    write("Kitap", "2026", "!")
    scroll_tap("Құпиясөзді қайталаңыз", 0.4)
    write("Kitap", "2026", "!")
    scroll_tap("Аккаунт ашу")
    wait("Кітап, автор іздеу", part=True)


def search():
    tap("📖 Атауы", 0.5)
    write("Lit", "tle%s", "Prin", "ce")


def main():
    for s in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        sh(f"settings put global {s} 1")
    sh("wm size 720x1560; wm density 290; settings put global hide_error_dialogs 1; settings put system accelerometer_rotation 0")
    sh(f"pm grant {APP} android.permission.POST_NOTIFICATIONS")
    time.sleep(8)
    launch()
    time.sleep(8)
    # Екінші оқырман: оны «Достар» көрінісінде іздейміз
    register("aisha")
    tap("Профиль", last=True)
    tap("Шығу")
    wait("Жүйеге кіру", high=1560)

    start("01-register")
    register("oqyrman")
    stop(2)

    start("02-main")
    swipe(1200, 750, 900, 1.2)
    swipe(1200, 750, 900, 1.2)
    swipe(700, 1250, 700, 0.6)
    swipe(700, 1300, 700, 0.8)
    stop(0.5)

    start("03-search")
    tap("Кітап, автор іздеу", part=True)
    search()
    for _ in range(3):
        try:
            wait("Little Prince", part=True, secs=40, low=560)
            break
        except RuntimeError:
            if find("Қайталау"):
                tap("Қайталау")
    time.sleep(5)
    log("results")
    hit = find("Little Prince", part=True, low=560, high=1330)
    tap_at(hit[1], hit[2], 4)
    log("details")
    time.sleep(2)
    tap("Артқа")
    stop(1)

    tap("Тазалау")
    start("04-offline")
    sh("cmd connectivity airplane-mode enable")
    log("airplane")
    time.sleep(2.5)
    search()
    wait("Сақталған іздеу нәтижелері")
    log("saved")
    stop(3)
    sh("cmd connectivity airplane-mode disable")
    tap("Артқа")

    scroll_to("Қара сөздер", low=750)
    start("05-read")
    tap("Қара сөздер", 1.8, low=750)
    scroll_tap("📖 Офлайн оқу", 2)
    tap("›", 1.4)
    tap("›", 1.4)
    tap("A+", 1.2)
    stop(1)
    tap("Артқа")

    scroll_to("Оқыдым", up=True)
    start("06-done")
    tap("Оқыдым", 2.5)
    log("done")
    tap("Артқа", 1.5)
    log("coins")
    wait("80")
    stop(2)

    start("07-corner")
    tap("Профиль", 1.5, last=True)
    _, x, y, _ = scroll_to("Бұрышты безендіру")
    tap_at(x, y, 1.8)
    tap("40", 1.5)
    log("bought")
    if find("Қою"):
        tap("Қою", 1.2)
    tap("Артқа", 1.2)
    swipe(1200, 700, 900, 1)
    stop(2)

    start("08-restart")
    sh("input keyevent KEYCODE_HOME")
    time.sleep(1)
    sh(f"am force-stop {APP}")
    log("killed")
    time.sleep(1)
    launch()
    log("launched")
    wait("Кітап, автор іздеу", part=True)
    time.sleep(2)
    tap("Сөрелер", 2, last=True)
    stop(2)

    start("09-reminder")
    tap("Еске салу", 1.5)
    tap("Тексеру", 2.5)
    sh("cmd statusbar expand-notifications")
    log("shade")
    time.sleep(2)
    print("NOTIFICATION", find("Кітап оқитын уақыт"), flush=True)
    stop(2.5)
    sh("cmd statusbar collapse")

    start("10-friends")
    tap("Достар", 1.2, last=True)
    tap("Досты іздеу", 0.5, part=True)
    write("ais", "ha")
    wait("Қосу")
    time.sleep(0.8)
    tap("Қосу", 1.2)
    wait("Қайтару")
    stop(2)

    start("11-awards")
    tap("Марапаттар", 2, last=True)
    stop(2)


try:
    main()
finally:
    json.dump(events, open("demo/events.json", "w"), indent=1)
    subprocess.run("adb logcat -d | grep -A15 -E 'FATAL EXCEPTION|ANR in kz' | head -60", shell=True)
