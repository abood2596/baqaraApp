"""يبني ملف صفحات المصحف من بيانات QUL (يُشغَّل يدويًا، والناتج محفوظ في المستودع).

المدخلات:
  qpc-v2-15-lines.db  : ترتيب أسطر صفحات مصحف المدينة (KFGQPC V2, 1421H)، رخصة CC BY 4.0
  qpc-v2.json         : أكواد كلمات خطوط صفحات QPC V2، كلمة كلمة، حسب شروط مجمع الملك فهد
الناتج: app/src/main/assets/mushaf/v2.txt
  سطر لكل سطر من المصحف:  صفحة|سطر|نوع(a/s/b)|توسيط(0/1)|سورة|الأكواد مفصولة بمسافة|موضع أول كلمة
"""
import json, sqlite3, sys

db, words_json, out = sys.argv[1:4]
words = {w["id"]: w for w in json.load(open(words_json, encoding="utf-8")).values()}
con = sqlite3.connect(db)
rows = con.execute(
    "select page_number,line_number,line_type,is_centered,first_word_id,last_word_id,surah_number "
    "from pages order by page_number,line_number"
).fetchall()
kind = {"ayah": "a", "surah_name": "s", "basmallah": "b"}
with open(out, "w", encoding="utf-8") as f:
    for p, l, t, c, a, b, s in rows:
        glyphs, loc = "", ""
        if t == "ayah":
            ids = range(int(a), int(b) + 1)
            glyphs = " ".join(words[i]["text"] for i in ids)
            loc = words[int(a)]["location"]
        f.write(f"{p}|{l}|{kind[t]}|{int(c or 0)}|{s or ''}|{glyphs}|{loc}\n")
print("lines", len(rows))
