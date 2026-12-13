#!/usr/bin/env bash
# يصنع مفتاح النشر الخاص بـ«وِرد» ويضعه في أسرار GitHub. شغّله مرة واحدة فقط في حياة التطبيق.
# يعمل في GitHub Codespaces أو أي جهاز فيه Java (keytool) وgh.
# المفتاح لا يُحفظ داخل المستودع أبدًا: يُكتب في ~/wird-key خارج المستودع.
set -euo pipefail

REPO="${REPO:-abood2596/baqaraApp}"
DIR="$HOME/wird-key"
KS="$DIR/wird-release.jks"

if [ -e "$KS" ]; then
  echo "يوجد مفتاح سابق في $KS. لن أصنع مفتاحًا جديدًا فوقه." >&2
  exit 1
fi
command -v keytool >/dev/null || { echo "keytool غير موجود: يلزم Java (JDK)." >&2; exit 1; }

echo "اختر كلمة مرور قوية للمفتاح (12 حرفًا على الأقل). لن تظهر وأنت تكتبها."
read -r -s -p "كلمة المرور: " PW; echo
read -r -s -p "أعدها للتأكيد: " PW2; echo
[ "$PW" = "$PW2" ] || { echo "كلمتا المرور غير متطابقتين." >&2; exit 1; }
[ "${#PW}" -ge 12 ] || { echo "كلمة المرور أقصر من 12 حرفًا." >&2; exit 1; }

mkdir -p "$DIR"; chmod 700 "$DIR"
keytool -genkeypair -v -storetype PKCS12 -keystore "$KS" -alias wird \
  -keyalg RSA -keysize 4096 -validity 36500 \
  -storepass "$PW" -keypass "$PW" -dname "CN=Wird, O=Wird, C=PS" >/dev/null 2>&1
base64 -w0 "$KS" > "$DIR/wird-release.jks.b64.txt"
echo "✓ صُنع المفتاح: $KS"

# رفع السرّين إلى GitHub. في Codespaces يلزم تسجيل دخول gh بصلاحية كاملة مرة واحدة.
GH="env -u GITHUB_TOKEN gh"
if ! $GH auth status >/dev/null 2>&1; then
  echo "سجّل دخول gh الآن (سيعطيك رمزًا تفتحه على github.com/login/device):"
  $GH auth login -h github.com -p https -w
fi
$GH secret set WIRD_KEYSTORE_B64 -R "$REPO" < "$DIR/wird-release.jks.b64.txt"
printf '%s' "$PW" | $GH secret set WIRD_KEYSTORE_PASSWORD -R "$REPO"
unset PW PW2
echo "✓ أُضيف السرّان WIRD_KEYSTORE_B64 وWIRD_KEYSTORE_PASSWORD إلى $REPO"
echo
echo "مهم جدًا: نزّل الملف $KS واحفظه مع كلمة المرور في مكان آمن خارج GitHub"
echo "(مثل Google Drive خاص). إن ضاع المفتاح فلن تستطيع تحديث التطبيق عند الناس أبدًا."
