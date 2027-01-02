"""مؤقت للمراجعة: يجرّب النسخة الحالية على محاكٍ في أوضاع الهاتف المختلفة ببيانات مخترعة. لا يُدمج."""
import re, sqlite3, subprocess, sys, time, os, json, datetime, xml.etree.ElementTree as ET, traceback
PKG, ACT, OUT = "app.wird.debug", "app.wird.debug/app.wird.MainActivity", "out"
log = open(OUT + "/device.txt", "w")
def say(*a):
    s = " ".join(map(str, a)); print(s, flush=True); log.write(s + "\n"); log.flush()
def adb(*a, raw=False, t=120):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=t)
    return r.stdout if raw else r.stdout.decode("utf8", "replace").strip()
def sh(c, **k): return adb("shell", c, **k)
def shot(n): open(f"{OUT}/{n}.png", "wb").write(adb("exec-out", "screencap", "-p", raw=True))
def pull(tag):
    for x in ("", "-wal", "-shm"):
        b = adb("exec-out", f"run-as {PKG} cat databases/wird.db{x} 2>/dev/null", raw=True); p = f"{tag}.db{x}"
        if os.path.exists(p): os.remove(p)
        if b: open(p, "wb").write(b)
    return sqlite3.connect(f"{tag}.db")
def put(local, remote):
    adb("push", local, "/data/local/tmp/x"); sh("chmod 644 /data/local/tmp/x")
    sh(f"run-as {PKG} sh -c 'mkdir -p {os.path.dirname(remote)}; cat /data/local/tmp/x > {remote}'")
def nodes():
    for _ in range(3):
        sh("uiautomator dump /sdcard/u.xml"); x = sh("cat /sdcard/u.xml")
        try: return list(ET.fromstring(x[x.index("<hierarchy"):]).iter("node"))
        except Exception: time.sleep(1)
    return []
def box(n): return tuple(map(int, re.findall(r"-?\d+", n.get("bounds"))))
def texts(): return [n.get("text") for n in nodes() if n.get("text")]
def has(t): return any(t in (n.get("text") or "") or t in (n.get("content-desc") or "") for n in nodes())
def where(t):
    return [(box(n), (n.get("text") or n.get("content-desc"))[:40]) for n in nodes() if t in (n.get("text") or "") or t in (n.get("content-desc") or "")]
def tap(t, wait=1.5, tries=3):
    for _ in range(tries):
        for n in nodes():
            if t in (n.get("text") or "") or t in (n.get("content-desc") or ""):
                a, b, c, d = box(n)
                if c - a < 4 or d - b < 4: continue
                sh(f"input tap {(a+c)//2} {(b+d)//2}"); time.sleep(wait); return True
        time.sleep(1)
    say("  لم أجد:", t, texts()[:25]); return False
def size():
    w, h = map(int, re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1]); return (h, w) if ROT else (w, h)
def swipe(up=True):
    w, h = size(); a, b = (0.75, 0.3) if up else (0.3, 0.75)
    sh(f"input swipe {w//2} {int(h*a)} {w//2} {int(h*b)} 300"); time.sleep(1.2)
def scroll_tap(t, k=8):
    w, h = size()
    for _ in range(k):
        for b, _x in where(t):
            if b[1] > h * 0.12 and b[3] < h * 0.84 and b[3] - b[1] > 8:
                sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(2); return True
        swipe()
    say("  لم أجد بالسحب:", t); return False
ROT = 0
def rot(r):
    global ROT
    ROT = r; sh("settings put system accelerometer_rotation 0"); sh(f"settings put system user_rotation {r}"); time.sleep(3.5)
def stop(): sh(f"am force-stop {PKG}"); time.sleep(1)
def launch(route=None, wait=5):
    sh(f"am start -W -n {ACT}" + (f" --es app.wird.OPEN_ISG '{route}'" if route else "")); time.sleep(wait)
def crash(w):
    c = sh("logcat -d -b crash | tail -40")
    if PKG in c: say("!!! انهيار:", w, c[-1800:]); sh("logcat -b crash -c")
    if adb("get-state") != "device": say("!!! المحاكي مات عند", w); sys.exit(1)
def step(name):
    def deco(f):
        say("\n===", name)
        try: f()
        except Exception: say("تعذّر:", traceback.format_exc()[-600:])
        crash(name)
        sh("settings put system font_scale 1.0"); sh("wm size reset"); sh("wm density reset"); sh("cmd uimode night no")
        sh("svc wifi enable"); sh("svc data enable")
        rot(0); stop()
        return f
    return deco
def prefs_set(name, xml):
    open("p.xml", "w").write(f"<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>{xml}</map>"); put("p.xml", f"shared_prefs/{name}.xml")
UI = '<boolean name="onboarded" value="true" /><int name="news" value="99" /><int name="news_seen" value="99" />'

adb("root"); time.sleep(3); adb("wait-for-device")
say("sdk", sh("getprop ro.build.version.sdk"), sh("wm size"), sh("wm density"))
say(adb("install", sys.argv[1])); sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")

launch(wait=8); tap("تخطّي", 2); stop()
c = pull("seed")
today = datetime.date.fromisoformat(c.execute("select startDay from settings").fetchone()[0])
key = lambda i: (today - datetime.timedelta(days=i)).isoformat()
for i in range(14, 0, -1):
    c.execute("insert or replace into day values (?,?,1,1,1,0,1,0)", (key(i), 1 + i % 2))
    c.execute("insert into session(day,slot,baqara,fromPage,toPage,at) values (?,?,?,?,?,?)", (key(i), 0, 1, 1 + 10 * (14 - i), 10 * (15 - i), "05:40"))
    for k, v in (("istighfar", 3000 + i), ("isg.goal", 5000), ("isg.s0", 1000), ("isg.s2", 2000 + i), ("isg.sec", 3100)):
        c.execute("insert or replace into dhikr values (?,?,?)", (key(i), k, v))
c.execute("update settings set lastPage=184, startDay=?", (key(14),))
c.commit(); c.execute("pragma wal_checkpoint(truncate)"); c.close()
sh(f"run-as {PKG} rm -f databases/wird.db-wal databases/wird.db-shm"); put("seed.db", "databases/wird.db")
for p in (1, 2, 3, 49, 50, 184, 185, 186, 187, 250, 604): put(f"fonts/p{p}.ttf", f"files/mushaf/v2/p{p}.ttf")
data = json.dumps({"tests": [{"at": "2026-12-20T12:00:00", "count": 60, "millis": 60000}]}).replace('"', "&quot;")
prefs_set("wird_isg", f'<string name="data">{data}</string>')
launch(); 
if has("لاحقًا"): shot("01-news"); rot(1); shot("01-news-land"); rot(0); tap("لاحقًا")
stop()
sh("wm size 1080x2400")

def acts(tag):
    c = pull(tag)
    t = [x[0] for x in c.execute("select name from sqlite_master where type='table'")]
    t = [x for x in t if x in ("act", "acts")][0]
    cols = [x[1] for x in c.execute(f"pragma table_info({t})")]
    return [dict(zip(cols, r)) for r in c.execute(f"select * from {t}")]
def brief(l): return [{k: a.get(k) for k in ("kind", "startAt", "activeSec", "amount", "fromPage", "toPage", "marks")} for a in l]



import hashlib
good = {p: open(f"fonts/p{p}.ttf", "rb").read() for p in (185, 186, 187)}
def onphone(p): return sh(f"run-as {PKG} sha256sum files/mushaf/v2/p{p}.ttf").split(" ")[0]
def okfile(p): return onphone(p) == hashlib.sha256(good[p]).hexdigest()
def codes(): return [t for t in texts() if t and all(0xFC41 <= ord(ch) <= 0xFCFC for ch in t)]
def pull_up(k=1, a=0.8, b=0.35):
    w, h = size()
    for _ in range(k): sh(f"input swipe {w//2} {int(h*a)} {w//2} {int(h*b)} 500"); time.sleep(1.0)
def first_line():
    """أول كلمة ظاهرة كاملة وموضعها"""
    n = [(box(x)[1], -box(x)[2], x.get("text")) for x in nodes() if x.get("text") and all(0xFC41 <= ord(ch) <= 0xFCFC for ch in x.get("text"))]
    n = [x for x in n if x[0] > 5]
    return min(n) if n else None
def bars(): 
    d = sh("dumpsys window | grep -iE 'statusBars.*visible|mRequestedVisibleTypes|type=statusBars' | head -4"); return d[:300]


def digits(): return [t for t in texts() if t and all(0x660 <= ord(c) <= 0x669 for c in t)]
def flick(right=True, ms=250):
    w, h = size(); a, b = (0.3, 0.7) if right else (0.7, 0.3); sh(f"input swipe {int(w*a)} {h//2} {int(w*b)} {h//2} {ms}"); time.sleep(2)

@step("التقليب")
def _():
    sh("wm size 1080x2400"); launch("mushaf:185"); time.sleep(4); say("طول", digits()); flick(); say("طول يمين", digits()); flick(False); say("طول يسار", digits())
    rot(1); time.sleep(3); say("عرض", digits(), size()); flick(); say("عرض يمين", digits()); shot("16-land-next"); flick(False); say("عرض يسار", digits()); pull_up(1); flick(True, 500); say("بعد سحب ثم يمين", digits()); flick(True, 120); say("يمين سريع", digits()); shot("17-land-next2"); flick(False, 500); flick(False, 500); say("رجوع", digits()); shot("18-land-back")

@step("مقروءة بعد آخر سطر فقط")
def _():
    sh("wm size 1080x2400"); launch("mushaf:185", 2); rot(1); time.sleep(18); sh("input keyevent 4"); time.sleep(2); say("بلا سحب:", [t for t in texts() if "قرأت حتى" in t or "محطتك" in t])
    stop(); rot(0); launch("mushaf:185", 2); rot(1); time.sleep(3); pull_up(9); shot("30-land-end"); time.sleep(15); sh("input keyevent 4"); time.sleep(2); shot("31-land-log"); say("بعد السحب:", [t for t in texts() if "قرأت حتى" in t])

for nm, wh, den in (("169", "1080x1920", "440"), ("small", "720x1280", "320"), ("tablet", "1600x2560", "320")):
    @step("مقاس " + nm)
    def _():
        sh(f"wm size {wh}"); sh(f"wm density {den}"); time.sleep(3); launch("mushaf:185"); time.sleep(4); shot(f"full-50-{nm}"); pull_up(2); shot(f"full-50-{nm}-down"); rot(1); time.sleep(3); shot(f"full-51-{nm}-land")

@step("صفحات بعناوين السور بالعرض")
def _():
    sh("wm size 1080x2400")
    for p in (2, 50, 187, 604): launch(f"mushaf:{p}", 4); rot(1); time.sleep(3); shot(f"60-land-p{p}"); rot(0); stop()

@step("الجديد وإيماءات")
def _():
    sh("wm size 1080x2400"); sh("cmd overlay enable com.android.internal.systemui.navbar.gestural"); time.sleep(4); launch("mushaf:185"); time.sleep(4); rot(1); time.sleep(3); shot("80-gesture-land"); pull_up(9); shot("81-gesture-land-end"); stop(); rot(0)
    x = sh(f"run-as {PKG} cat shared_prefs/wird_ui.xml"); x = re.sub(r'<int name="news_seen"[^>]*/>', '<int name="news_seen" value="40" />', x); open("p.xml", "w").write(x); put("p.xml", "shared_prefs/wird_ui.xml"); launch(); time.sleep(2); shot("82-news")

say("\nانتهت الجولة"); open(OUT + "/logcat.txt", "w").write(sh("logcat -d *:E | tail -200"))
