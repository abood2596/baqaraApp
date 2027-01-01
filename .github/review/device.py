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
launch(); shot("2-news"); crash("الترقية")
check("الجديد ظهر بعد التحديث", any("وِرد 4.0" in (n.get("text") or "") for n in nodes()))
tap("جهّز هاتفي", 4); shot("2-news-to-phone")
check("وصل إلى جاهزية الهاتف", any("البطارية: بلا قيود" in (n.get("text") or "") for n in nodes()))
sh(f"am force-stop {PKG}"); launch(); shot("2-home")
check("الجديد لا يعود", not any("وِرد 4.0" in (n.get("text") or "") for n in nodes()))
x = sh("dumpsys shortcut"); check("اختصاران من الأيقونة", "id=pace" in x and "id=baqara" in x)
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


def waitfor(fn, t=60):
    for _ in range(t):
        v = fn()
        if v: return v
        time.sleep(1)
    return None

def start_pace(muted=True):
    sh("input keyevent 224"); sh("wm dismiss-keyguard")
    launch("pace:-1")
    scroll_tap("بدون صوت" if muted else "بصوت", 6)
    shot("3-setup" + ("-muted" if muted else ""))
    for _ in range(6): swipe(False)
    ok = scroll_tap("ابدأ الجلسة", 8)
    time.sleep(3); return ok

def stop_all():
    sh(f"am force-stop {PKG}"); sh(f"run-as {PKG} rm -f shared_prefs/wird_pace.xml"); time.sleep(1)

pid = lambda: sh(f"pidof {PKG}")
up = lambda: float(sh("cat /proc/uptime").split()[0])
count = lambda: session().get("count", 0)
TXT = lambda: [n.get("text") for n in nodes() if n.get("text")]

# ٣. جلسة صامتة والشاشة مطفأة، ثم الهاتف يجمّد التطبيق
say("بدأت:", start_pace()); crash("بدء الجلسة"); say(session())
c0, u0 = count(), up(); rate = session().get("perMinute", 0)
sh("input keyevent 223"); time.sleep(20)
c1, u1 = count(), up(); say("شاشة مطفأة ٢٠ث", c0, c1, "متوقع", (u1 - u0) * rate / 60)
p = pid(); sh(f"kill -STOP {p}"); time.sleep(35); frozen = count(); u2 = up()
sh(f"kill -CONT {p}"); time.sleep(12); c3, u3 = count(), up()
want = (u3 - u0) * rate / 60
say("قبل التجميد", c1, "أثناءه", frozen, "بعده بـ١٢ث", c3, "المتوقع من الساعة", round(want + c0, 1))
check("العدد لحق بعد التجميد", abs(c3 - c0 - want) <= 7, (c3 - c0, want))
check("العملية نفسها", pid() == p)
sh("input keyevent 224"); sh("wm dismiss-keyguard"); time.sleep(2); shot("3-after-freeze"); say(TXT()[:20])

# ٤. نوم عميق (Doze)
sh("input keyevent 223"); sh("dumpsys battery unplug"); say(sh("dumpsys deviceidle force-idle"))
a, ua = count(), up(); time.sleep(30); b, ub = count(), up()
say(sh("dumpsys deviceidle get deep")); check("يعدّ في النوم العميق", abs((b - a) - (ub - ua) * rate / 60) <= 7, (b - a, (ub - ua) * rate / 60))
say("منبّه المئة:", sh(f"dumpsys alarm | grep -A4 {PKG} | grep -iE 'PACE|tick|ELAPSED' | head -6"))
sh("dumpsys deviceidle unforce"); sh("dumpsys battery reset")

# ٥. الهاتف يقتل التطبيق والشاشة مطفأة
a, ua = count(), up(); sh(f"kill -9 {pid()}"); time.sleep(2); say("قُتل عند", a)
back = waitfor(pid, 150); say("عاد وحده؟", back, "بعد", round(up() - ua), "ث"); time.sleep(20)
b, ub = count(), up(); want = (ub - ua) * rate / 60
check("عاد بعد القتل ولحق", back and abs((b - a) - want) <= 9, (a, b, want)); say(session())
sh("input keyevent 224"); sh("wm dismiss-keyguard"); sh(f"input keyevent 4"); time.sleep(2); tap("اليوم", 2); shot("5-strip"); say(TXT()[:25]); crash("بعد القتل")
check("شريط الجلسة ظاهر", any("تعدّ بصمت" in t for t in TXT()))
tap("جلسة بلا لمس،", 3); shot("5-open"); stop_all()

# ٦. جلسة بصوت: التجميد يسأل ولا يضيف وحده
start_pace(False)
if not session().get("count"): time.sleep(5)
say(session()); a = count(); p = pid(); sh("input keyevent 223"); time.sleep(6)
sh(f"kill -STOP {p}"); time.sleep(40); sh(f"kill -CONT {p}"); time.sleep(8)
s = session(); say(s); sh("input keyevent 224"); sh("wm dismiss-keyguard"); time.sleep(2); shot("6-audible-freeze"); say(TXT()[:25])
x = sh("dumpsys notification --noredact"); i = x.find("NotificationRecord(") ; r0 = [q for q in x.split("NotificationRecord(") if PKG in q[:300]]; check("إشعار الجلسة ببطاقة وسائط", any("MediaStyle" in q for q in r0), [l.strip() for q in r0 for l in q.splitlines() if "android.title=" in l or "android.text=" in l or "template" in l][:6])
say("جلسة الوسائط:", sh(f"dumpsys media_session | grep -A12 {PKG} | head -16"))
sh("cmd statusbar expand-settings"); time.sleep(8); shot("6-shade"); sh("cmd statusbar collapse")
crash("جلسة بصوت"); stop_all()

# ٧. الشاشات الجديدة
for r in ("reports", "speed"):
    launch(r); shot("7-" + r); swipe(); shot("7-" + r + "-2"); crash(r); sh(f"am force-stop {PKG}")
launch(); tap("الأثر", 3); shot("7-trace"); tap("الإعدادات", 3)
for i in range(7):
    if find("جاهزية الهاتف"): break
    swipe()
shot("7-settings"); say(TXT())
for i in range(8):
    if find("نسخة كل يوم خارج"): break
    swipe()
shot("7-settings-backup"); say(TXT()); crash("الإعدادات")
# اختيار مجلد النسخة الخارجية
if scroll_tap("نسخة كل يوم خارج", 2):
    time.sleep(3); shot("7-picker"); say(TXT())
    tap("USE THIS FOLDER", 2); tap("ALLOW", 5); shot("7-picked"); say(TXT())
    f = sh("ls -l /sdcard/Documents/"); say(f)
    b = sh("cat /sdcard/Documents/wird-*.json")
    check("نسخة خارجية سليمة", b.startswith("{") and len(json.loads(b)) > 2, len(b))

# ٨. المصحف والسرعة في فتح التطبيق
sh("input keyevent 4"); sh(f"am force-stop {PKG}"); time.sleep(2)
for i in range(4):
    sh(f"am force-stop {PKG}"); time.sleep(1); say("فتح بارد", re.findall(r"TotalTime: (\d+)", sh(f"am start -W -n {ACT}"))); time.sleep(4)
say("الذاكرة:", sh(f"dumpsys meminfo {PKG} | grep -E 'TOTAL PSS|Java Heap|Graphics'"))
sh(f"dumpsys gfxinfo {PKG} reset")
for _ in range(5): swipe(); swipe(False)
say("الإطارات:", sh(f"dumpsys gfxinfo {PKG} | grep -E 'Total frames|Janky|percentile'"))
crash("النهاية")
c = pull("final"); 
for t in ("day", "session"): check("البيانات بعد كل هذا: " + t, set(was[t]) <= set(rows(c, t)))
say("نواقص:", bad or "لا شيء")
open(OUT + "/logcat.txt", "w").write(sh("logcat -d *:E | tail -300"))
sys.exit(1 if bad else 0)
