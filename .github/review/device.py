"""مؤقت للمراجعة: يرقّي النسخة المنشورة إلى هذه النسخة على محاكٍ ببيانات مخترعة، ثم يجرّب الجلسات. يُحذف قبل الدمج."""
import re, sqlite3, subprocess, sys, time, os, json, datetime, xml.etree.ElementTree as ET

PKG, ACT, OUT = "app.wird.debug", "app.wird.debug/app.wird.MainActivity", "out"
os.makedirs(OUT, exist_ok=True)
log = open(OUT + "/device.txt", "w")
bad = []

def say(*a):
    s = " ".join(map(str, a)); print(s, flush=True); log.write(s + "\n"); log.flush()

def adb(*a, raw=False, t=120):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=t)
    return r.stdout if raw else r.stdout.decode("utf8", "replace").strip()

def sh(c, **k): return adb("shell", c, **k)
def check(name, ok, info=""):
    say(("PASS " if ok else "FAIL ") + name, info)
    if not ok: bad.append(name)

def shot(n):
    open(f"{OUT}/device-{n}.png", "wb").write(adb("exec-out", "screencap", "-p", raw=True))

def pull(tag):
    for x in ("", "-wal", "-shm"):
        b = adb("exec-out", f"run-as {PKG} cat databases/wird.db{x} 2>/dev/null", raw=True)
        p = f"{tag}.db{x}"
        if os.path.exists(p): os.remove(p)
        if b: open(p, "wb").write(b)
    return sqlite3.connect(f"{tag}.db")

def rows(c, t): return sorted(map(tuple, c.execute(f"select * from {t}")))
def total(c, day): return {(x[0], x[1]): x[2] for x in rows(c, "dhikr")}.get((day, "istighfar"), 0)
def pref(f): return sh(f"run-as {PKG} cat shared_prefs/{f}.xml")
def session():
    m = re.search(r'name="session">(.*?)</string>', pref("wird_pace"), re.S)
    return json.loads(m.group(1).replace("&quot;", '"').replace("&amp;", "&")) if m else {}

def put(local, remote):
    adb("push", local, "/data/local/tmp/x"); sh("chmod 644 /data/local/tmp/x")
    sh(f"run-as {PKG} sh -c 'mkdir -p {os.path.dirname(remote)}; cat /data/local/tmp/x > {remote}'")

def nodes():
    for _ in range(4):
        sh("uiautomator dump /sdcard/u.xml")
        x = sh("cat /sdcard/u.xml")
        try: return list(ET.fromstring(x[x.index("<hierarchy"):]).iter("node"))
        except Exception: time.sleep(1)
    return []

def tap(text, wait=1.5):
    for _ in range(5):
        for n in nodes():
            if text in (n.get("text") or "") or text in (n.get("content-desc") or ""):
                a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
                sh(f"input tap {(a+c)//2} {(b+d)//2}"); time.sleep(wait); return True
        time.sleep(1)
    say("  لم أجد:", text); say("  ", [n.get("text") for n in nodes() if n.get("text")][:30]); return False

def launch(route=None):
    sh(f"am start -W -n {ACT}" + (f" --es app.wird.OPEN_ISG '{route}'" if route else "")); time.sleep(6)

def crash(where):
    if adb("get-state") != "device":
        check("المحاكي حيّ: " + where, False, subprocess.run("tail -c 1500 out/emulator.txt; free -m", shell=True, capture_output=True).stdout.decode())
        sys.exit(1)
    c = sh("logcat -d -b crash | tail -40")
    check("لا انهيار: " + where, PKG not in c, c[-1500:] if PKG in c else "")

old, new = sys.argv[1:3]
adb("root"); time.sleep(3); adb("wait-for-device")
say("sdk", sh("getprop ro.build.version.sdk"))

# ١. النسخة المنشورة، ببيانات مخترعة
say(adb("install", old)); sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
launch(); sh(f"am force-stop {PKG}"); time.sleep(1)
c = pull("seed")
say("old user_version", c.execute("pragma user_version").fetchone())
# اليوم كما يراه التطبيق نفسه
today = datetime.date.fromisoformat(c.execute("select startDay from settings").fetchone()[0])
key = lambda i: (today - datetime.timedelta(days=i)).isoformat()
for i in range(14, 0, -1):
    c.execute("insert or replace into day values (?,?,1,1,1,0,1,0)", (key(i), 1 + i % 2))
    c.execute("insert into session(day,slot,baqara,fromPage,toPage,at) values (?,?,?,?,?,?)", (key(i), 0, 1, 1 + 10 * (14 - i), 10 * (15 - i), "05:40"))
    for k, v in (("istighfar", 3000 + i), ("isg.goal", 5000), ("isg.s0", 1000), ("isg.s2", 2000 + i), ("isg.sec", 3100)):
        c.execute("insert or replace into dhikr values (?,?,?)", (key(i), k, v))
c.execute("insert or replace into dhikr values (?,?,?)", (key(0), "istighfar", 4980))
c.execute("insert or replace into dhikr values (?,?,?)", (key(0), "isg.goal", 5000))
c.execute("update settings set lastPage=140, startDay=?", (key(14),))
c.commit(); c.execute("pragma wal_checkpoint(truncate)"); c.close()
sh(f"run-as {PKG} rm -f databases/wird.db-wal databases/wird.db-shm"); put("seed.db", "databases/wird.db")
data = json.dumps({"tests": [{"at": "2026-01-01T12:00:00", "count": 60, "millis": 60000}]}).replace('"', "&quot;")
open("isg.xml", "w").write(f"<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map><string name=\"data\">{data}</string></map>")
put("isg.xml", "shared_prefs/wird_isg.xml")
launch(); shot("1-old"); sh(f"am force-stop {PKG}")
before = pull("before"); was = {t: rows(before, t) for t in ("day", "session", "settings", "dhikr")}
say({t: len(v) for t, v in was.items()})

# ٢. الترقية فوقها
say(adb("install", "-r", new)); say(sh(f"dumpsys package {PKG} | grep versionName"))
launch(); shot("2-home"); crash("الترقية")
c = pull("after")
say("new user_version", c.execute("pragma user_version").fetchone())
for t, v in was.items(): check("بقي كما هو: " + t, rows(c, t) == v, len(v))

def swipe(up=True):
    y1, y2 = (1750, 700) if up else (700, 1750)
    sh(f"input swipe 540 {y1} 540 {y2} 350"); time.sleep(1.5)

def find(text):
    for n in nodes():
        if text in (n.get("text") or "") or text in (n.get("content-desc") or ""):
            a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
            if d > b and b > 200 and d < 2150: return ((a + c) // 2, (b + d) // 2)
    return None

def scroll_tap(text, k=8):
    for _ in range(k):
        p = find(text)
        if p:
            sh(f"input tap {p[0]} {p[1]}"); time.sleep(2); return True
        swipe()
    say("  لم أجد:", text); return False

# ٣. الطريق تحت المحطة
for i in range(3):
    swipe(); shot(f"3-road{i+1}")
crash("التمرير")

# ٥. الملجأ: كل لمسة تُحسب
sh(f"am force-stop {PKG}"); launch(); t0 = total(pull("k0"), key(0))
if scroll_tap("ادخل الملجأ"):
    shot("5-shelter")
    p = None
    for n in nodes():
        if "عُدّ" in (n.get("content-desc") or ""):
            a, b, c2, d = map(int, re.findall(r"\d+", n.get("bounds"))); p = ((a + c2) // 2, (b + d) // 2)
    check("عدّاد الملجأ ظاهر", p is not None)
    if p:
        for _ in range(7): sh(f"input tap {p[0]} {p[1]}"); time.sleep(0.6)
        shot("5-shelter-7"); tap("إغلاق"); time.sleep(2)
        t1 = total(pull("k1"), key(0)); check("سبع لمسات زادت اليوم 7", t1 - t0 == 7, (t0, t1))
crash("الملجأ")

# ٦. لوحة الجلسة: البقرة غير معلّمة
sh(f"am force-stop {PKG}"); launch()
if scroll_tap("سجّل قراءة من مصحفك", 12):
    shot("6-session")
    s0 = [n for n in nodes() if n.get("checkable") == "true" and n.get("checked") == "true"]
    check("البقرة غير معلّمة", not s0, len(s0))
    sh("input keyevent 4"); time.sleep(2)

# ٧. خانة الرقم: أكتب 175 فيها صفر، فيجب أن تبقى 175
sh(f"am force-stop {PKG}"); launch()
tap("الذكر"); 
if scroll_tap("الإعدادات", 6):
    shot("7-isg-settings")
    if scroll_tap("الهدف اليومي", 4):
        sh("input text 175"); time.sleep(1.5); shot("7-number")
        vals = [n.get("text") for n in nodes() if "EditText" in (n.get("class") or "")]
        check("الخانة 175 لا 1750", vals == ["175"], vals)
        sh("input keyevent 4"); sh("input keyevent 4"); time.sleep(1)

# ٨. ليلًا، ثم المظهر الداكن
sh(f"am force-stop {PKG}"); sh("settings put global auto_time 0"); sh("service call alarm 3 s16 Asia/Gaza")
sh("date " + today.strftime("%m%d") + "2040" + today.strftime("%Y") + ".00"); time.sleep(2)
launch(); shot("8-night"); crash("الليل")
sh("cmd uimode night yes"); time.sleep(3); sh(f"am force-stop {PKG}"); launch(); shot("8-night-darktheme")
crash("النهاية")
# ٩. المصحف من زر الوسط، آخرًا: المحاكي نفسه قد يموت عنده
sh("cmd uimode night no"); subprocess.Popen("adb logcat -v time > out/logcat-live.txt", shell=True)
sh(f"am force-stop {PKG}"); launch()
check("زر المصحف", tap("المصحف: من حيث وقفت", 5))
time.sleep(30); crash("فتح المصحف"); shot("4-mushaf"); time.sleep(5); crash("المصحف مفتوح")
sh("input swipe 200 1100 900 1100 250"); time.sleep(12); crash("قلب الصفحة"); shot("4-mushaf-next")
sh("input keyevent 4"); time.sleep(3); shot("4-after-mushaf")

say("نواقص:", bad or "لا شيء")
open(OUT + "/logcat.txt", "w").write(sh("logcat -d *:E | tail -300"))
sys.exit(1 if bad else 0)
