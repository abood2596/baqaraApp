# TEMPORARY: drives the debug build on an emulator like a user and saves screenshots.
import io, os, re, subprocess, time, xml.etree.ElementTree as ET
from PIL import Image

PKG = "app.wird.debug"
OUT = "tour-shots"
os.makedirs(OUT, exist_ok=True)
log = open(f"{OUT}/log.txt", "w")
n = 0

def adb(*a, timeout=60):
    try:
        return subprocess.run(["adb", *a], capture_output=True, timeout=timeout).stdout
    except subprocess.TimeoutExpired:
        return b""

def sh(cmd):
    return adb("shell", cmd).decode("utf-8", "replace")

def note(s):
    print(s, flush=True)
    log.write(s + "\n")
    log.flush()

def dump():
    for _ in range(3):
        sh("rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml")
        x = sh("cat /sdcard/u.xml")
        if x.startswith("<?xml"):
            return x
        time.sleep(2)
    return ""

def nodes():
    x = dump()
    if not x:
        note("  (no ui dump)")
        return []
    out = []
    for e in ET.fromstring(x.encode()).iter("node"):
        b = [int(v) for v in re.findall(r"-?\d+", e.get("bounds", ""))]
        if len(b) == 4:
            out.append((e.get("text", ""), e.get("content-desc", ""), b))
    return out

def find(label):
    hits = [b for t, d, b in nodes() if label in t or label in d]
    hits = [b for b in hits if b[3] > b[1] and b[2] > b[0]]
    return hits[0] if hits else None

def swipe(up=True):
    y1, y2 = (1750, 750) if up else (750, 1750)
    sh(f"input swipe 540 {y1} 540 {y2} 350")
    time.sleep(1.5)

def tap(label, scrolls=0, wait=2.0):
    for i in range(scrolls + 1):
        b = find(label)
        # keep clear of the floating bar
        if b and (b[1] + b[3]) / 2 < 2130 or (b and i == scrolls):
            x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
            sh(f"input tap {x} {y}")
            note(f"tap '{label}' at {x},{y} (after {i} scrolls) size {b[2]-b[0]}x{b[3]-b[1]}px")
            time.sleep(wait)
            return True
        if i < scrolls:
            swipe()
    note(f"NOT FOUND '{label}'")
    return False

def shot(name, ui=True, full=False):
    global n
    n += 1
    tag = f"{n:03d}-{name}"
    png = adb("exec-out", "screencap", "-p")
    try:
        im = Image.open(io.BytesIO(png)).convert("RGB")
    except Exception as e:
        note(f"shot failed {tag}: {e}")
        return
    if full:
        im.save(f"{OUT}/{tag}.png")
    else:
        im.resize((540, 1200)).save(f"{OUT}/{tag}.jpg", quality=80)
    if ui:
        open(f"{OUT}/{tag}.xml", "w").write(dump())
    note(f"shot {tag}")

def scrolls(name, k):
    shot(name, full=False)
    for i in range(k):
        swipe()
        shot(f"{name}-s{i+1}")

def launch(wait=8):
    sh(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1")
    time.sleep(wait)

def restart(wait=7):
    sh(f"am force-stop {PKG}")
    launch(wait)

def back(wait=1.5):
    sh("input keyevent 4")
    time.sleep(wait)

def tab(name):
    restart(5)
    if name != "اليوم":
        hits = [b for t, d, b in nodes() if (t == name or d == name) and b[1] > 2050]
        if not hits:
            note(f"NOT FOUND tab '{name}'"); return
        b = hits[0]; sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(2.5)
        note(f"tab {name}")

def step(fn):
    note(f"== {fn.__name__}")
    try:
        fn()
    except Exception as e:
        note(f"ERROR in {fn.__name__}: {e!r}")

def onboarding():
    launch(2)
    shot("first-frame", ui=False)
    time.sleep(10)
    shot("onboarding-1")
    if tap("عندي ختمة جارية"):
        sh("input text 175")
        time.sleep(1.5)
        shot("onboarding-typed-175")
        sh("input keyevent 123")
        for _ in range(6):
            sh("input keyevent 67")
        for _ in range(4):
            sh("input keyevent 112")
        sh("input text 175")
        time.sleep(1)
        shot("onboarding-fixed-175")
        tap("حفظ")
    shot("onboarding-2")
    if not tap("التالي", scrolls=1):
        tap("تخطّي")
    shot("onboarding-3")
    if not tap("ليس الآن", scrolls=1):
        tap("تخطّي")
    time.sleep(2)
    restart(8)
    shot("after-onboarding")

def today_new():
    scrolls("today-new", 3)
    restart(5)
    shot("today-bar", full=True)

def session():
    restart(5)
    if tap("سجّل جلسة قراءة", scrolls=3):
        shot("session-sheet")
        tap("+5")
        shot("session-sheet-plus5")
        tap("حفظ الجلسة")
        shot("session-saved")

def khatma():
    tab("الختمة")
    scrolls("khatma", 3)

def mushaf():
    tab("الختمة")
    if tap("اقرأ من المصحف", scrolls=4, wait=3):
        shot("mushaf-first")
        time.sleep(12)
        shot("mushaf-loaded")
        sh("input tap 540 1200"); time.sleep(1.5)
        shot("mushaf-tap")
        sh("input swipe 150 1200 950 1200 250"); time.sleep(3)
        shot("mushaf-next")
        if not find("فهرس السور"):
            sh("input tap 540 1200"); time.sleep(1.5)
        if tap("فهرس السور"):
            shot("mushaf-index"); back()
        if not find("خطوط المصحف"):
            sh("input tap 540 1200"); time.sleep(1.5)
        if tap("خطوط المصحف"):
            shot("mushaf-library"); back()
        back(2)
        shot("mushaf-exit")
        tap("ما بدي أسجّل")

def dhikr():
    tab("الذكر")
    scrolls("dhikr", 3)
    for seg in ["التسبيح", "الأدعية", "التدبّر"]:
        tab("الذكر")
        tap(seg)
        scrolls(f"dhikr-{seg}", 1)

def counter():
    tab("الذكر")
    if tap("ادخل المسبحة"):
        shot("counter-empty")
        for _ in range(35):
            sh("input tap 540 1100")
        time.sleep(2)
        shot("counter-35")
        sh("input keyevent 3"); time.sleep(3); launch(4)
        shot("counter-after-home")
        if tap("تصحيح"):
            shot("counter-edit"); back()
        back()
        shot("after-counter")

def pace():
    tab("الذكر")
    if tap("جلسة بلا لمس"):
        scrolls("pace", 1)
        if tap("قِس سرعتك"):
            shot("pace-measure"); back()

def isg_tools():
    for t, k in [("السجل", 1), ("التقارير", 4), ("السرعة", 1), ("الإعدادات", 3)]:
        tab("الذكر")
        # the gear in the top bar is also called الإعدادات, so scroll to the row first
        for _ in range(2):
            swipe()
        if t == "الإعدادات":
            hits = [b for a, d, b in nodes() if a == t and b[1] > 300]
            if not hits:
                note("NOT FOUND istighfar settings"); continue
            b = hits[0]; sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(2)
        elif not tap(t, scrolls=2):
            continue
        scrolls(f"isg-{t}", k)

def shield():
    restart(5)
    if tap("الدرع"):
        scrolls("shield", 2)

def trace():
    tab("الأثر")
    scrolls("athar", 4)
    tab("الأثر")
    if tap("التفاصيل", scrolls=6):
        swipe()
        scrolls("athar-details", 2)

def settings():
    restart(5)
    if tap("الإعدادات"):
        scrolls("settings", 4)

def landscape():
    restart(5)
    sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1")
    time.sleep(4)
    n_ = adb("exec-out", "screencap", "-p")
    Image.open(io.BytesIO(n_)).convert("RGB").resize((1200, 540)).save(f"{OUT}/landscape-today.jpg", quality=80)
    sh("settings put system user_rotation 0")
    time.sleep(3)

def dark():
    sh("cmd uimode night yes")
    time.sleep(2)
    for t in ["اليوم", "الختمة", "الذكر", "الأثر"]:
        tab(t)
        scrolls(f"dark-{t}", 1)
    tab("الذكر")
    if tap("ادخل المسبحة"):
        shot("dark-counter")
    restart(5)
    if tap("الإعدادات"):
        shot("dark-settings")
    sh("cmd uimode night no")

def big_font():
    sh("settings put system font_scale 1.3")
    time.sleep(2)
    for t in ["اليوم", "الختمة", "الذكر", "الأثر"]:
        tab(t)
        scrolls(f"font130-{t}", 1)
    sh("settings put system font_scale 1.0")

sh("wm size 1080x2400; wm density 440")
sh("settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0")
sh("settings put global hide_error_dialogs 1")
sh("cmd overlay enable com.android.internal.systemui.navbar.gestural")
time.sleep(3)
adb("install", "-r", "-g", "app/build/outputs/apk/debug/app-debug.apk", timeout=180)
sh("logcat -c")
for f in [onboarding, khatma, mushaf]:
    step(f)
crash = sh("logcat -d")
open(f"{OUT}/crashes.txt", "w").write("\n".join(l for l in crash.splitlines() if re.search(r"FATAL EXCEPTION|ANR in|AndroidRuntime", l))[:20000])
note("done")
