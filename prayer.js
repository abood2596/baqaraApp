'use strict';
/* حساب مواقيت الصلاة فلكيًا دون اتصال (خوارزمية praytimes.org المعروفة).
   الدالة times(date, lat, lng, method) تعيد الدقائق منذ منتصف الليل بتوقيت الجهاز. */
(function (root) {
  const D2R = Math.PI / 180, R2D = 180 / Math.PI;
  const sin = (d) => Math.sin(d * D2R), cos = (d) => Math.cos(d * D2R), tan = (d) => Math.tan(d * D2R);
  const asin = (x) => Math.asin(x) * R2D, acos = (x) => Math.acos(x) * R2D, atan2 = (y, x) => Math.atan2(y, x) * R2D;
  const arccot = (x) => Math.atan(1 / x) * R2D;
  const fix = (a, b) => { a -= b * Math.floor(a / b); return a < 0 ? a + b : a; };

  // زوايا الفجر والعشاء لكل طريقة (isha بالدقائق بعد المغرب إن كانت > 30)
  const METHODS = {
    egypt: { name: 'الهيئة المصرية العامة للمساحة', fajr: 19.5, isha: 17.5 },
    mwl: { name: 'رابطة العالم الإسلامي', fajr: 18, isha: 17 },
    makkah: { name: 'أم القرى', fajr: 18.5, isha: '90 min' },
    karachi: { name: 'جامعة العلوم الإسلامية، كراتشي', fajr: 18, isha: 18 },
    isna: { name: 'أمريكا الشمالية', fajr: 15, isha: 15 },
  };

  function julian(y, m, d) {
    if (m <= 2) { y -= 1; m += 12; }
    const A = Math.floor(y / 100), B = 2 - A + Math.floor(A / 4);
    return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + B - 1524.5;
  }
  function sunPos(jd) {
    const D = jd - 2451545.0, g = fix(357.529 + 0.98560028 * D, 360), q = fix(280.459 + 0.98564736 * D, 360);
    const L = fix(q + 1.915 * sin(g) + 0.020 * sin(2 * g), 360), e = 23.439 - 0.00000036 * D;
    const RA = fix(atan2(cos(e) * sin(L), cos(L)) / 15, 24);
    return { decl: asin(sin(e) * sin(L)), eqt: q / 15 - RA };
  }

  function times(date, lat, lng, methodKey, opts) {
    opts = opts || {};
    const m = METHODS[methodKey] || METHODS.egypt;
    const tz = -new Date(date.getFullYear(), date.getMonth(), date.getDate(), 12).getTimezoneOffset() / 60;
    const jd = julian(date.getFullYear(), date.getMonth() + 1, date.getDate()) - lng / (15 * 24);
    const at = (angleDeg, hour, ccw) => {
      const p = sunPos(jd + hour / 24), noon = fix(12 - p.eqt, 24);
      const c = (-sin(angleDeg) - sin(p.decl) * sin(lat)) / (cos(p.decl) * cos(lat));
      if (c < -1 || c > 1) return NaN; // لا يوجد وقت (مناطق قطبية)
      return noon + (ccw ? -1 : 1) * acos(c) / 15;
    };
    const asr = (hour) => {
      const p = sunPos(jd + hour / 24), a = -arccot((opts.hanafi ? 2 : 1) + tan(Math.abs(lat - p.decl)));
      return at(a, hour, false);
    };
    const noonH = fix(12 - sunPos(jd + 0.5).eqt, 24);
    const rise = 0.833;
    let f = at(m.fajr, 5, true), sr = at(rise, 6, true), dh = noonH, as = asr(13), ss = at(rise, 18, false), is;
    is = typeof m.isha === 'string' ? ss + parseFloat(m.isha) / 60 : at(m.isha, 18, false);
    const adj = tz - lng / 15, tweak = opts.tweak || {};
    const out = {};
    [['fajr', f], ['sunrise', sr], ['dhuhr', dh + 1 / 60], ['asr', as], ['maghrib', ss], ['isha', is]].forEach(([k, h]) => {
      out[k] = Math.round((h + adj) * 60 + (tweak[k] || 0));
    });
    return out;
  }

  const api = { times, METHODS };
  if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.Prayer = api;
})(typeof self !== 'undefined' ? self : this);
