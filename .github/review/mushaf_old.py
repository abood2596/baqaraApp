"""مؤقت: هل ينطفئ المحاكي نفسه عند المصحف في النسخة المنشورة أيضًا؟"""
import subprocess, time
sh = lambda c: subprocess.run("adb " + c, shell=True, capture_output=True).stdout.decode().strip()
f = open("out/mushaf-old.txt", "w")
print(sh("uninstall app.wird.debug"), sh("install old.apk"), file=f)
sh("shell wm size reset"); sh("shell wm density reset")
sh("shell am start -W -n app.wird.debug/app.wird.MainActivity"); time.sleep(6)
sh("shell am start -W -n app.wird.debug/app.wird.MainActivity --es app.wird.OPEN_ISG baqara")
for i in range(8):
    time.sleep(5); print(i * 5 + 5, sh("get-state") or "المحاكي انطفأ", sh("shell pidof app.wird.debug"), file=f, flush=True)
