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

@step("الترحيب بالعرض، وهل يضيع عند التدوير")
def _():
    launch(wait=8); shot("00-onboard"); say(texts()[:8]); tap("أبدأ من أول المصحف", 2); say("قبل التدوير", texts()[:4])
    rot(1); shot("00-onboard-land"); say("بعد التدوير", texts()[:6])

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

@step("المصحف: طول ثم عرض ثم طول")
def _():
    sh("wm size 1080x2400"); launch("mushaf:185"); time.sleep(3); shot("full-10-reader-port"); rot(1); shot("full-11-reader-land"); say("شريط الحالة:", sh("dumpsys window | grep -iE 'mAppearance|LIGHT_STATUS' | head -4"))
    sh("input tap 1200 540"); time.sleep(1); shot("12-reader-land-bars"); tap("خطوط المصحف", 2); shot("13-library-land"); say("أزرار المكتبة", where("التنزيل"), where("نزّل المصحف"), where("افحص"))
    sh("input keyevent 4"); time.sleep(1); sh("input tap 1200 540"); time.sleep(1); tap("فهرس السور", 2); shot("14-index-land"); sh("input keyevent 4"); time.sleep(1)
    rot(3); shot("15-reader-land-flip"); rot(0); shot("16-reader-back-port")

@step("صفحات بعناوين سور بالعرض")
def _():
    sh("wm size 1080x2400"); rot(1)
    for p in (1, 2, 604): launch(f"mushaf:{p}"); time.sleep(3); shot(f"17-land-p{p}")

@step("وقت القراءة عبر التدوير")
def _():
    sh("wm size 1080x2400"); a = acts("a0"); launch("mushaf:185"); time.sleep(20); rot(1); time.sleep(18); rot(0); time.sleep(3)
    sh("input keyevent 4"); time.sleep(2); shot("20-log-sheet"); say(texts()[:6]); say("جلسات جديدة بعد قعدة واحدة:", brief(acts("a1")[len(a):]))
    tap("سجّل الجلسة", 3); say("بعد التسجيل:", brief(acts("a2")[len(a):]))

@step("داكن بالعرض")
def _():
    sh("wm size 1080x2400"); sh("cmd uimode night yes"); launch("mushaf:185"); time.sleep(3); rot(1); shot("21-reader-land-dark"); rot(0); shot("22-reader-port-dark")

for s in ("1.3", "1.5", "2.0"):
    @step("خط الجهاز " + s)
    def _():
        sh("wm size 1080x2400"); sh(f"settings put system font_scale {s}"); launch("mushaf:185"); time.sleep(3); shot(f"full-30-reader-font{s}"); sh("input keyevent 4"); time.sleep(1); stop()
        launch(); shot(f"31-today-font{s}")
        if s != "1.5":
            tap("الختمة", 2); shot(f"32-khatma-font{s}"); tap("الذكر", 2); shot(f"33-dhikr-font{s}"); tap("الأثر", 2); shot(f"34-trace-font{s}"); tap("الإعدادات", 2); shot(f"35-settings-font{s}")
            stop(); launch("counter:2"); shot(f"36-counter-font{s}"); stop(); launch("pace:-1"); shot(f"37-pace-font{s}")

for nm, wh, den in (("169", "1080x1920", "440"), ("small", "720x1280", "320"), ("split", "1080x1150", "440"), ("tablet", "1600x2560", "320")):
    @step("مقاس " + nm)
    def _():
        sh(f"wm size {wh}"); sh(f"wm density {den}"); time.sleep(3); launch("mushaf:185"); time.sleep(3); shot(f"full-40-reader-{nm}"); stop()
        launch(); shot(f"41-today-{nm}"); stop(); launch("counter:2"); shot(f"42-counter-{nm}"); stop()
        if nm == "tablet": rot(1); launch("mushaf:185"); time.sleep(3); shot("43-reader-tablet-land"); stop(); launch(); shot("44-today-tablet-land")

@step("بقية الشاشات بالعرض")
def _():
    sh("wm size 1080x2400"); launch(); rot(1); shot("50-today-land")
    tap("سجّل قراءة من مصحفك") if has("سجّل قراءة من مصحفك") else scroll_tap("سجّل قراءة من مصحفك", 12)
    time.sleep(1); shot("51-session-land"); say("زر الحفظ:", where("حفظ الجلسة"), "إلغاء:", where("إلغاء")); stop()
    launch(); tap("الختمة", 2); shot("52-khatma-land"); tap("الذكر", 2); shot("53-dhikr-land"); tap("الأثر", 2); shot("54-trace-land"); tap("الإعدادات", 2); shot("55-settings-land"); stop()
    launch("counter:2"); shot("56-counter-land"); say("نص الذكر والعدد:", [(box(n), n.get("text")[:30]) for n in nodes() if n.get("text")]); tap("تصحيح", 2); shot("57-dialog-land"); say("حوار:", [(box(n), n.get("text")[:20]) for n in nodes() if n.get("text")][:12]); stop()
    launch("reports"); shot("58-reports-land"); stop(); launch("speed"); shot("59-speed-land"); stop()
    launch("pace:-1"); shot("60-pace-setup-land"); stop()

@step("الملجأ والتسبيح بالعرض")
def _():
    sh("wm size 1080x2400"); launch(); tap("لحظة ضعف", 2); rot(1); shot("61-shelter-land"); rot(0); stop()
    launch(); tap("الذكر", 2); say(texts()[:30]); tap("التسبيح", 2); shot("62-tasbih-tab"); say(texts()[:40])
    if scroll_tap("بعد الصلاة", 4): rot(1); shot("63-afterprayer-land")

@step("بلا لمس: جلسة تعمل ثم تدوير")
def _():
    sh("wm size 1080x2400"); launch("pace:-1"); scroll_tap("بدون صوت", 6)
    for _i in range(6): swipe(False)
    say("بدأت:", scroll_tap("ابدأ الجلسة", 8)); time.sleep(6)
    g = lambda: json.loads((re.search(r'name="session">(.*?)</string>', sh(f"run-as {PKG} cat shared_prefs/wird_pace.xml"), re.S) or [0, "{}"])[1].replace("&quot;", '"').replace("&amp;", "&"))
    a = g(); rot(1); shot("64-pace-run-land"); say([(box(n), n.get("text")[:24]) for n in nodes() if n.get("text")]); time.sleep(5); b = g(); say("قبل", a.get("count"), "بعد", b.get("count"), b.get("phase"))
    rot(0); tap("إنهاء", 3); rot(1); shot("65-pace-done-land"); say("زر الحفظ", where("احفظ")); rot(0); tap("لا تحفظها", 2); tap("اتركها", 2)

@step("ما يضيع عند التدوير: حوار، محرر يوم، قياس سرعة، عدّاد")
def _():
    sh("wm size 1080x2400"); launch("counter:2"); tap("تصحيح", 2); say("الحوار مفتوح قبل:", has("عدد استغفار اليوم")); rot(1); say("بعد:", has("عدد استغفار اليوم")); rot(0); stop()
    n0 = len(acts("b0")); launch("counter:2")
    for _i in range(12): sh("input tap 540 1000"); time.sleep(0.25)
    time.sleep(1); rot(1)
    for _i in range(8): sh("input tap 1200 300"); time.sleep(0.25)
    time.sleep(2); sh("input keyevent 4"); time.sleep(3); say("صفوف جلسة عدّ واحدة:", brief(acts("b1")[n0:])); rot(0); stop()
    launch("speed"); say(texts()[:20])
    for t in ("قِس سرعتك", "قس سرعتك", "ابدأ القياس", "قياس"):
        if has(t): scroll_tap(t, 3); break
    shot("66-measure"); say(texts()[:12])
    for _i in range(6): sh("input tap 540 1000"); time.sleep(0.4)
    say("قبل التدوير:", texts()[:8]); rot(1); shot("67-measure-land"); say("بعد التدوير:", texts()[:8])

@step("موت العملية والمصحف مفتوح")
def _():
    sh("wm size 1080x2400"); launch("mushaf:185"); time.sleep(2); sh("input swipe 200 1200 900 1200 200"); time.sleep(3); sh("input tap 540 1200"); time.sleep(1); say("قبل:", [t for t in texts() if "الصفحة" in t])
    sh("input keyevent 3"); time.sleep(3); sh(f"am kill {PKG}"); time.sleep(2); say("العملية بعد القتل:", sh(f"pidof {PKG}") or "ميتة"); sh(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(6)
    shot("70-after-death"); sh("input tap 540 1200"); time.sleep(1); say("بعد:", [t for t in texts() if "الصفحة" in t or "محطتك" in t])

@step("شبكة مقطوعة ثم تعود")
def _():
    sh("wm size 1080x2400"); sh("svc wifi disable"); sh("svc data disable"); time.sleep(3); launch("mushaf:300"); time.sleep(8); shot("71-offline"); say(texts()[:8]); time.sleep(20); say("بعد ٢٨ث:", texts()[:8])
    sh("svc wifi enable"); sh("svc data enable"); time.sleep(25); shot("72-net-back"); say("عادت الشبكة منذ ٢٥ث، بلا لمس:", texts()[:8], "الملف:", sh(f"run-as {PKG} ls -l files/mushaf/v2/p300.ttf"))

@step("ملف خط تالف")
def _():
    sh("wm size 1080x2400"); b = open("fonts/p187.ttf", "rb").read()
    for nm, data in (("rand", os.urandom(200000)), ("half", b[:len(b) // 2]), ("html", b"<html>login</html>" * 400), ("bit", b[:60000] + os.urandom(4000) + b[64000:])):
        open("bad.ttf", "wb").write(data); stop(); put("bad.ttf", "files/mushaf/v2/p187.ttf"); launch("mushaf:187"); time.sleep(5); shot(f"73-bad-{nm}"); say(nm, "الملف بعد الفتح:", sh(f"run-as {PKG} ls -l files/mushaf/v2/p187.ttf"), texts()[:4])
        if nm == "rand":
            sh("input tap 540 1200"); time.sleep(1); tap("خطوط المصحف", 2); tap("افحص وأصلح", 4); say("افحص وأصلح:", [t for t in texts() if "سليمة" in t or "تالفة" in t])
    put("fonts/p187.ttf", "files/mushaf/v2/p187.ttf")

@step("أزرار النظام الثلاثة وثقب الكاميرا بالعرض")
def _():
    sh("wm size 1080x2400"); sh("cmd overlay enable com.android.internal.display.cutout.emulation.hole"); sh("cmd overlay enable com.android.internal.systemui.navbar.threebutton"); time.sleep(4)
    launch("mushaf:185"); time.sleep(3); rot(1); shot("74-reader-cutout-land"); rot(3); shot("75-reader-cutout-flip"); rot(0); shot("76-reader-3btn"); stop(); launch(); rot(1); shot("77-today-cutout-land"); launch("counter:2"); shot("78-counter-cutout-land")
    sh("cmd overlay disable com.android.internal.display.cutout.emulation.hole"); sh("cmd overlay enable com.android.internal.systemui.navbar.gestural"); time.sleep(3)

@step("شكل الإطار")
def _():
    sh("wm size 1080x2400"); x = sh(f"run-as {PKG} cat shared_prefs/wird_ui.xml"); x = re.sub(r'<string name="page_style">.*?</string>', "", x).replace("</map>", '<string name="page_style">framed</string></map>')
    open("p.xml", "w").write(x); put("p.xml", "shared_prefs/wird_ui.xml"); launch("mushaf:185"); time.sleep(3); shot("full-80-framed"); rot(1); shot("81-framed-land")

say("\nانتهت الجولة"); open(OUT + "/logcat.txt", "w").write(sh("logcat -d *:E | tail -200"))
