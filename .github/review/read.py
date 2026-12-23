"""مؤقت: ساعة البقرة في المصحف على محاكٍ. python read.py apk tag"""
import subprocess, sys, time, sqlite3, os, re
apk, tag = sys.argv[1:3]; P = "app.wird.debug"; A = P + "/app.wird.MainActivity"
os.makedirs("out", exist_ok=True); f = open(f"out/read-{tag}.txt", "w")
raw = lambda c: subprocess.run("adb " + c, shell=True, capture_output=True, timeout=120).stdout
sh = lambda c: raw(c).decode("utf8", "replace").strip()
def say(*a): print(*a, flush=True); print(*a, file=f, flush=True)
def shot(n): open(f"out/read-{tag}-{n}.png", "wb").write(raw("exec-out screencap -p"))
def alive(w):
    ok = sh("get-state") == "device"; say(w, "المحاكي", "حيّ" if ok else "انطفأ", "والتطبيق", sh(f"shell pidof {P}") or "مغلق"); return ok
say("sdk", sh("shell getprop ro.build.version.sdk"), sh(f"install {apk}"))
sh(f"shell am start -W -n {A}"); time.sleep(8); sh(f"shell am force-stop {P}")
def db():
    for x in ("", "-wal", "-shm"):
        b = raw(f"exec-out run-as {P} cat databases/wird.db{x}")
        if os.path.exists(f"r.db{x}"): os.remove(f"r.db{x}")
        if b and b"No such file" not in b[:200]: open(f"r.db{x}", "wb").write(b)
    return sqlite3.connect("r.db")
c = db(); c.execute("update settings set lastPage=60"); c.commit(); c.execute("pragma wal_checkpoint(truncate)"); c.close()
sh("push r.db /data/local/tmp/r"); sh("shell chmod 644 /data/local/tmp/r")
sh(f"shell run-as {P} rm -f databases/wird.db-wal databases/wird.db-shm"); sh(f"shell \"run-as {P} sh -c 'cat /data/local/tmp/r > databases/wird.db'\"")
sh(f"shell am start -W -n {A} --es app.wird.OPEN_ISG baqara")
W, H = map(int, re.findall(r"\d+", sh("shell wm size"))[:2])
for i in range(3):
    time.sleep(8); 
    if not alive(f"صفحة {i+1}"): sys.exit(1)
    shot(i + 1); time.sleep(9)
    if i < 2: sh(f"shell input swipe {W//5} {H//2} {W*17//20} {H//2} 250")
sh("shell input keyevent 4"); time.sleep(3); shot("today")
t = [r[0] for r in db().execute("select name from sqlite_master where type='table'")]
if "act" in t:
    a = [r for r in db().execute("select * from act")]; say("الدفتر", a)
    ok = len(a) == 1 and a[0][2] == "baqara" and a[0][8] == 3 and 40 <= a[0][5] <= 70
    say("PASS ساعة البقرة" if ok else "FAIL ساعة البقرة")
    # تكمل من مكانها، ثم تتمّ من آخر السورة
    sh(f"shell am start -W -n {A} --es app.wird.OPEN_ISG baqara"); time.sleep(15); shot("resume")
    sh("shell input keyevent 4"); time.sleep(2)
    a = [r for r in db().execute("select * from act")]; say("بعد المتابعة", a)
    ok2 = len(a) == 2 and len({r[13] for r in a}) == 1 and a[0][13] != 0
    say("PASS دفعتان لقراءة واحدة" if ok2 else "FAIL دفعتان لقراءة واحدة"); ok = ok and ok2
    c = sh("logcat -d -b crash | tail -30"); say("PASS لا انهيار" if P not in c else "FAIL انهيار " + c)
    sys.exit(0 if ok and P not in c else 1)
