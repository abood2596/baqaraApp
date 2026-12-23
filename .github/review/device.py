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
launch(); shot("2-upgraded"); crash("الترقية")
c = pull("after")
check("القاعدة صارت 3", c.execute("pragma user_version").fetchone()[0] == 3)
for t, v in was.items(): check("بقي كما هو: " + t, rows(c, t) == v, len(v))
check("الدفتر موجود وفارغ", rows(c, "act") == [])

# ٣. بلا لمس: عددها 20، والشاشة مطفأة والجهاز في السكون العميق
launch("pace:-1"); shot("3-pace-setup"); tap("ابدأ الجلسة"); time.sleep(4); shot("4-pace-run")
s0 = session(); say("start", {k: s0.get(k) for k in ("phase", "count", "goal", "perMinute", "stopAtGoal")})
t0 = time.time(); n0 = s0.get("count", 0)
sh("input keyevent 223"); sh("dumpsys battery unplug"); say(sh("dumpsys deviceidle force-idle"))
for _ in range(3):
    time.sleep(60); s = session(); say(f"  +{time.time()-t0:.0f}s", s.get("phase"), s.get("count"), s.get("stop"))
s = session(); want = (time.time() - t0) * s.get("perMinute", 60) / 60
check("كملت بعد عددها والشاشة مطفأة", s.get("phase") == "RUNNING" and s.get("count", 0) > s.get("goal", 0) + 50, (s.get("goal"), s.get("count")))
check("العدد على قد الوقت", abs(s.get("count", 0) - n0 - want) <= 10, f"{s.get('count',0)-n0} / {want:.0f}")
sh("dumpsys deviceidle unforce"); sh("dumpsys battery reset")

# ٤. النظام يغلق التطبيق وسطها
sh(f"kill -9 {sh(f'pidof {PKG}')}"); time.sleep(25)
m = [l.strip() for l in sh("dumpsys notification --noredact").splitlines() if "android.title=" in l]
check("خبّر أنها توقفت", any("انتهت الجلسة عند" in x for x in m), m[:6])
sh("input keyevent 224"); sh("wm dismiss-keyguard"); launch("pace:-1"); shot("5-killed")
done = session(); say("done", done.get("phase"), done.get("count"), done.get("stop"))
tap(f"احفظ {done.get('count')}"); time.sleep(3); shot("6-saved"); crash("الحفظ")
c = pull("paced"); a = rows(c, "act")
check("حُفظت في اليوم", total(c, key(0)) == 4980 + done.get("count", 0), (total(c, key(0)), done.get("count")))
check("وفي الدفتر", len(a) == 1 and a[0][8] == done.get("count"), a)

# ٥. المسبحة بالنقر، وتقريرها
launch("counter:-1"); W, H = map(int, re.findall(r"\d+", sh("wm size"))[:2])
sh(f"i=0; while [ $i -lt 125 ]; do input tap {W//2} {int(H*0.42)}; i=$((i+1)); done", t=400); time.sleep(1)
shot("7-beads"); sh("input keyevent 4"); time.sleep(3); shot("8-sitting"); sh("input keyevent 4"); time.sleep(2)
c = pull("beads"); bead = [x for x in rows(c, "act") if "measured" in x and "isg" in x]
check("جلسة النقر في الدفتر", len(bead) == 1 and bead[0][8] >= 100, bead)

# ٧. اليوم، وصفحته، والحذف
sh(f"am force-stop {PKG}"); launch(); shot("11-today"); tap("شمسة اليوم"); shot("12-day")
if bead:
    t1 = total(pull("x"), key(0))
    tap(f"حذف {bead[0][8]:,} استغفار"); shot("13-ask"); tap("احذفها", 3); shot("14-deleted")
    t2 = total(pull("y"), key(0))
    check("الحذف ينقص يومها", t1 - t2 == bead[0][8], (t1, t2, bead[0][8]))
# ٦. البقرة من المصحف
sh("input keyevent 4")
sh("wm size 540x1170; wm density 210"); time.sleep(5); W, H = 540, 1170
launch("baqara"); crash("فتح المصحف"); time.sleep(16); shot("9-mushaf")
for _ in range(2):
    sh(f"input swipe {int(W*0.2)} {H//2} {int(W*0.85)} {H//2} 250"); time.sleep(16)
sh("input keyevent 4"); time.sleep(2); shot("10-after-read"); crash("القراءة")
a = [x for x in rows(pull("read"), "act") if "baqara" in x]; check("دفعة البقرة بوقتها", len(a) == 1 and a[0][8] >= 3, a)

crash("النهاية")
say("نواقص:", bad or "لا شيء")
open(OUT + "/logcat.txt", "w").write(sh("logcat -d *:E | tail -200"))
sys.exit(1 if bad else 0)
