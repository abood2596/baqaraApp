'use strict';
/* وِرد: تطبيق متابعة الوِرد اليومي ومراكمة سورة البقرة والختمة. كل البيانات محفوظة على الجهاز (localStorage). */
(() => {
  const KEY = 'wird.v1';
  const BQ = 48, KH = 12, ML = 3, TOTAL = 604; // صفحات مصحف المدينة
  const WINS = [
    ['من الفجر إلى الظهر', 'فجر'], ['من الظهر إلى العصر', 'ظهر'], ['من العصر إلى المغرب', 'عصر'],
    ['من المغرب إلى العشاء', 'مغرب'], ['الليل', 'ليل']];
  const HABITS = [
    ['fajr', 'صلاة الفجر في وقتها', 'الفجر'], ['duha', 'الضحى، ركعتان على الأقل', 'الضحى'],
    ['kahf', 'سورة الكهف', 'يوم الجمعة'], ['isha', 'العشاء في جماعة', 'العشاء'],
    ['mulk', 'سورة الملك', 'قبل النوم'], ['qiyam', 'قيام الليل بسورة البقرة', 'الليل'],
    ['phone', 'الهاتف خارج الغرفة', 'قبل النوم']];
  const DAYN = ['الأحد', 'الاثنين', 'الثلاثاء', 'الأربعاء', 'الخميس', 'الجمعة', 'السبت'];
  const MON = ['يناير', 'فبراير', 'مارس', 'أبريل', 'مايو', 'يونيو', 'يوليو', 'أغسطس', 'سبتمبر', 'أكتوبر', 'نوفمبر', 'ديسمبر'];
  const FLOWS = {
    urge: [['انهض من مكانك الآن', 'لا تحاور الفكرة ولا تنتظر. غيّر مكانك، واخرج من الغرفة إن كان الهاتف معك.'],
      ['توضّأ', 'الماء البارد يكسر هذه الحالة، فتمهّل في وضوئك.'],
      ['اقرأ صفحة من البقرة', 'افتح المصحف من حيث توقفت، فكل صفحة تُضاف إلى ختمتك.']],
    fell: [['استغفر الله وتُب إليه', 'الزلّة ليست نهاية الطريق، فعُد إلى ربك الآن لا غدًا.'],
      ['اغتسل وتوضّأ', 'تطهّر وابدأ صفحة جديدة في الساعة نفسها.'],
      ['أكمل وردك اليوم', 'لا تترك سورة البقرة، فالشيطان يريد أن تهجر القرآن بحجة أنك لا تستحقه.']]};
  // منازل مراكمة البقرة: [العدد، العنوان]
  const MS = [[1, 'أول الطريق'], [3, 'ثلاث بقرات'], [7, 'سبع بقرات'], [10, 'عشر بقرات'], [20, 'عشرون بقرة'], [40, 'أربعون بقرة'],
    [70, 'سبعون بقرة'], [100, 'مئة بقرة'], [200, 'مئتا بقرة'], [300, 'ثلاثمئة بقرة'], [500, 'خمسمئة بقرة'], [1000, 'ألف بقرة']];
  // آيات من سورة البقرة تتبدّل كل يوم: [النص، رقم الآية، وقفة]
  const AYAT = [
    ['فَاذْكُرُونِي أَذْكُرْكُمْ وَاشْكُرُوا لِي وَلَا تَكْفُرُونِ', 152, 'اذكر الله يذكرك، وحسبك بهذه المعيّة.'],
    ['يَا أَيُّهَا الَّذِينَ آمَنُوا اسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ ۚ إِنَّ اللَّهَ مَعَ الصَّابِرِينَ', 153, 'يومك طويل، فاستعن بالصلاة على ثباتك.'],
    ['وَإِذَا سَأَلَكَ عِبَادِي عَنِّي فَإِنِّي قَرِيبٌ ۖ أُجِيبُ دَعْوَةَ الدَّاعِ إِذَا دَعَانِ', 186, 'قريبٌ لا يحتاج إلى وسيط، فارفع حاجتك الآن.'],
    ['رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ', 201, 'دعاء جامع، ردّده بعد كل جلسة.'],
    ['وَعَسَىٰ أَن تَكْرَهُوا شَيْئًا وَهُوَ خَيْرٌ لَّكُمْ ۖ وَعَسَىٰ أَن تُحِبُّوا شَيْئًا وَهُوَ شَرٌّ لَّكُمْ ۗ وَاللَّهُ يَعْلَمُ وَأَنتُمْ لَا تَعْلَمُونَ', 216, 'ربما كان الخير فيما كرهتَه، فاصبر وأحسن الظن بربك.'],
    ['رَبَّنَا أَفْرِغْ عَلَيْنَا صَبْرًا وَثَبِّتْ أَقْدَامَنَا', 250, 'دعاء الثبات لمن اشتدّ عليه الطريق.'],
    ['اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ ۚ لَا تَأْخُذُهُ سِنَةٌ وَلَا نَوْمٌ', 255, 'آية الكرسي، أعظم آية في كتاب الله، فاقرأها بتدبّر.'],
    ['لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا ۚ لَهَا مَا كَسَبَتْ وَعَلَيْهَا مَا اكْتَسَبَتْ', 286, 'الله لا يكلّفك فوق طاقتك، فابدأ بما تقدر عليه.'],
    ['رَبَّنَا لَا تُؤَاخِذْنَا إِن نَّسِينَا أَوْ أَخْطَأْنَا', 286, 'إن فاتك وردٌ أو أخطأت، فعُد ولا تيأس.'],
    ['وَالصَّابِرِينَ فِي الْبَأْسَاءِ وَالضَّرَّاءِ وَحِينَ الْبَأْسِ ۗ أُولَٰئِكَ الَّذِينَ صَدَقُوا ۖ وَأُولَٰئِكَ هُمُ الْمُتَّقُونَ', 177, 'للصابرين في الشدة صدقٌ وتقوى.'],
    ['سَمِعْنَا وَأَطَعْنَا ۖ غُفْرَانَكَ رَبَّنَا وَإِلَيْكَ الْمَصِيرُ', 285, 'سمعٌ وطاعة، ثم استغفارٌ ورجوع.'],
    ['رَبَّنَا تَقَبَّلْ مِنَّا ۖ إِنَّكَ أَنتَ السَّمِيعُ الْعَلِيمُ', 127, 'قلها بعد كل عمل، فالقبول أغلى من الكثرة.'],
    ['ذَٰلِكَ الْكِتَابُ لَا رَيْبَ فِيهِ ۛ هُدًى لِّلْمُتَّقِينَ', 2, 'هدًى لمن اتقى، فاقرأه بقلب حاضر.'],
    ['اللَّهُ وَلِيُّ الَّذِينَ آمَنُوا يُخْرِجُهُم مِّنَ الظُّلُمَاتِ إِلَى النُّورِ', 257, 'وليّك يُخرجك من الظلمات إلى النور.']];
  const HADITH = [
    ['اقرؤوا سورة البقرة، فإنّ أخذها بركة، وتركها حسرة، ولا تستطيعها البطلة', 'رواه مسلم'],
    ['إنّ الشيطان ينفر من البيت الذي تُقرأ فيه سورة البقرة', 'رواه مسلم'],
    ['من قرأ بالآيتين من آخر سورة البقرة في ليلة كفتاه', 'متفق عليه'],
    ['أحبّ الأعمال إلى الله أدومها وإن قلّ', 'متفق عليه'],
    ['اقرؤوا القرآن، فإنه يأتي يوم القيامة شفيعًا لأصحابه', 'رواه مسلم'],
    ['يُؤتى بالقرآن يوم القيامة وأهله الذين كانوا يعملون به، تقدُمه سورة البقرة وآل عمران، تحاجّان عن صاحبهما', 'رواه مسلم']];
  // مدن للمواقيت التلقائية: [الاسم، خط العرض، خط الطول]
  const CITIES = [['خان يونس', 31.3462, 34.3063], ['غزة', 31.5017, 34.4668], ['رفح', 31.2969, 34.2435], ['دير البلح', 31.418, 34.351],
    ['جباليا', 31.5272, 34.4836], ['القدس', 31.7683, 35.2137], ['رام الله', 31.9038, 35.2034], ['الخليل', 31.5326, 35.0998],
    ['نابلس', 32.2211, 35.2544], ['عمّان', 31.9454, 35.9284], ['القاهرة', 30.0444, 31.2357], ['دمشق', 33.5138, 36.2765],
    ['بيروت', 33.8938, 35.5018], ['مكة المكرمة', 21.3891, 39.8579], ['المدينة المنورة', 24.4672, 39.6111], ['الرياض', 24.7136, 46.6753],
    ['الدوحة', 25.2854, 51.531], ['الكويت', 29.3759, 47.9774], ['دبي', 25.2048, 55.2708], ['إسطنبول', 41.0082, 28.9784]];

  // بيانات البداية: فارغة. كل ما تسجّله يبقى على جهازك فقط.
  const SEED = {
    v: 1, last: 0, start: null, theme: 'dark', goal: 1, base: 0, seen: null,
    auto: true, city: 'خان يونس', lat: 31.3462, lng: 34.3063, method: 'egypt',
    times: { fajr: '04:55', dhuhr: '11:35', asr: '14:20', maghrib: '16:40', isha: '18:00' },
    days: {}};

  let S;
  const ui = { tab: 'home', prev: 'home', win: null, sheet: false, sWin: 0, withB: true, to: 0, mode: 'urge', step: 0 };

  function migrate(d) {
    const m = Object.assign(JSON.parse(JSON.stringify(SEED)), d);
    m.times = Object.assign({}, SEED.times, d.times);
    // بيانات النسخة الأولى: إن عُدّلت المواقيت يدويًا فابقَ عليها يدويةً
    if (d.auto === undefined && d.times && JSON.stringify(d.times) !== JSON.stringify(SEED.times)) m.auto = false;
    if (!m.days || typeof m.days !== 'object') m.days = {};
    return m;
  }
  function load() {
    try { const d = JSON.parse(localStorage.getItem(KEY)); if (d && d.v === 1) return migrate(d); } catch (e) {}
    const d = JSON.parse(JSON.stringify(SEED)); d.start = ymd(new Date()); return d;
  }
  function save() { try { localStorage.setItem(KEY, JSON.stringify(S)); } catch (e) { toast('تعذّر الحفظ على الجهاز'); } }

  const pad = (n) => String(n).padStart(2, '0');
  const ymd = (d) => d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate());
  const mins = (t) => { const [h, m] = t.split(':').map(Number); return h * 60 + m; };
  const fmt = (m) => { m = ((Math.round(m) % 1440) + 1440) % 1440; const h = Math.floor(m / 60); return (h % 12 || 12) + ':' + pad(m % 60) + ' ' + (h < 12 ? 'ص' : 'م'); };
  const dur = (mm) => {
    const h = Math.floor(mm / 60), m = mm % 60, p = [];
    if (h) p.push(h === 1 ? 'ساعة' : h === 2 ? 'ساعتان' : h + (h <= 10 ? ' ساعات' : ' ساعة'));
    if (m) p.push(m === 1 ? 'دقيقة' : m === 2 ? 'دقيقتان' : m + (m <= 10 ? ' دقائق' : ' دقيقة'));
    return p.join(' و') || 'أقل من دقيقة';
  };
  const keyDate = (k) => { const [y, m, d] = k.split('-').map(Number); return new Date(y, m - 1, d); };
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const num = (n) => Number(n).toLocaleString('en');

  // ===== المواقيت (تلقائية بالحساب الفلكي، أو يدوية) =====
  const tcache = {};
  function timesFor(date) {
    const key = ymd(date) + '|' + S.auto + '|' + S.lat + '|' + S.lng + '|' + S.method + '|' + JSON.stringify(S.times);
    if (tcache[key]) return tcache[key];
    const man = S.times;
    let r = { fajr: mins(man.fajr), dhuhr: mins(man.dhuhr), asr: mins(man.asr), maghrib: mins(man.maghrib), isha: mins(man.isha), sunrise: mins(man.fajr) + 90 };
    if (S.auto && window.Prayer) {
      const t = Prayer.times(date, S.lat, S.lng, S.method);
      if (['fajr', 'dhuhr', 'asr', 'maghrib', 'isha'].every((k) => Number.isFinite(t[k]))) r = t;
    }
    return (tcache[key] = r);
  }
  // يبدأ اليوم عند الفجر، فما قبل الفجر من الليل يتبع اليوم السابق (مثل قيام الليل)
  function dayKey(now = new Date()) {
    const d = new Date(now);
    if (now.getHours() * 60 + now.getMinutes() < timesFor(now).fajr) d.setDate(d.getDate() - 1);
    return ymd(d);
  }
  function nowWin(now = new Date()) {
    const m = now.getHours() * 60 + now.getMinutes(), t = timesFor(now);
    if (m < t.fajr) return 4;
    if (m < t.dhuhr) return 0;
    if (m < t.asr) return 1;
    if (m < t.maghrib) return 2;
    if (m < t.isha) return 3;
    return 4;
  }
  function nextPrayer(now = new Date()) {
    const T = timesFor(now), m = now.getHours() * 60 + now.getMinutes() + now.getSeconds() / 60;
    for (const [n, t] of [['الفجر', T.fajr], ['الظهر', T.dhuhr], ['العصر', T.asr], ['المغرب', T.maghrib], ['العشاء', T.isha]]) if (t > m) return { n, left: Math.ceil(t - m) };
    const tm = new Date(now); tm.setDate(tm.getDate() + 1);
    return { n: 'الفجر', left: Math.ceil(1440 - m + timesFor(tm).fajr) };
  }
  // اليوم الهجري يبدأ عند المغرب
  function hijri(now = new Date()) {
    try {
      const d = new Date(now); if (now.getHours() * 60 + now.getMinutes() >= timesFor(now).maghrib) d.setDate(d.getDate() + 1);
      const s = new Intl.DateTimeFormat('ar-SA-u-ca-islamic-umalqura-nu-latn', { day: 'numeric', month: 'long', year: 'numeric' }).format(d);
      return s.replace(/\s*هـ\s*$/, '') + ' هـ';
    } catch (e) { return ''; }
  }

  const today = () => { const k = dayKey(); if (!S.days[k]) S.days[k] = { b: 0, h: {}, log: [] }; return S.days[k]; };
  const isFriday = () => keyDate(dayKey()).getDay() === 5;
  const juzOf = (p) => p < 22 ? 1 : Math.min(30, Math.floor((p - 2) / 20) + 1);
  const hizbOf = (p) => Math.min(60, Math.floor((Math.max(p, 2) - 2) / 10) + 1);
  const juzEnd = (j) => j === 30 ? TOTAL : 21 + (j - 1) * 20;
  const logPages = (t) => t.log.reduce((a, l) => a + Math.max(0, l.to - l.from + 1), 0);
  const dayNum = () => { const d = keyDate(dayKey()); return Math.floor(Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / 864e5); };

  function streak() {
    let n = 0; const d = keyDate(dayKey());
    if (!(S.days[ymd(d)] && S.days[ymd(d)].b > 0)) d.setDate(d.getDate() - 1);
    while (S.days[ymd(d)] && S.days[ymd(d)].b > 0) { n++; d.setDate(d.getDate() - 1); }
    return n;
  }
  function bestStreak() {
    const ks = Object.keys(S.days).filter((k) => S.days[k].b > 0).sort(); let best = 0, cur = 0, prev = null;
    for (const k of ks) { cur = prev && Math.round((keyDate(k) - keyDate(prev)) / 864e5) === 1 ? cur + 1 : 1; best = Math.max(best, cur); prev = k; }
    return Math.max(best, streak());
  }
  function rate() {
    const ks = Object.keys(S.days).filter((k) => S.days[k].log.length).sort();
    if (!ks.length) return { v: 20, est: true };
    const span = Math.max(1, Math.round((keyDate(dayKey()) - keyDate(ks[0])) / 864e5) + 1);
    const pages = ks.reduce((a, k) => a + S.days[k].log.reduce((x, l) => x + (l.to - l.from + 1), 0), 0);
    return { v: Math.max(1, Math.round(pages / span)), est: span < 3 };
  }
  // رصيد البقرة: ما سجّلته في التطبيق + رصيد سابق تضبطه من الإعدادات
  function tot() {
    let b = Math.max(0, +S.base || 0), kp = 0;
    for (const k in S.days) { b += S.days[k].b; kp += logPages(S.days[k]); }
    return { b, kp, pages: b * BQ + kp };
  }
  function recent(n) {
    const end = keyDate(dayKey()); let b = 0;
    for (let i = 0; i < n; i++) { const d = new Date(end); d.setDate(d.getDate() - i); const x = S.days[ymd(d)]; if (x) b += x.b; }
    return b;
  }

  // ===== رسوم =====
  const ICON = {
    home: '<circle cx="12" cy="12" r="4"/><path d="M12 2.5v2.2M12 19.3v2.2M2.5 12h2.2M19.3 12h2.2M5.3 5.3l1.6 1.6M17.1 17.1l1.6 1.6M5.3 18.7l1.6-1.6M17.1 6.9l1.6-1.6"/>',
    path: '<path d="M2.5 5.8C5 4.4 8.6 4.6 12 7c3.4-2.4 7-2.6 9.5-1.2v12.6c-2.5-1.4-6.1-1.2-9.5 1.2-3.4-2.4-7-2.6-9.5-1.2z"/><path d="M12 7v12.6"/>',
    shield: '<path d="M12 2.8l7.4 2.9v5.7c0 4.6-3 8-7.4 9.8-4.4-1.8-7.4-5.2-7.4-9.8V5.7z"/><path d="M8.7 11.8l2.3 2.3 4.3-4.5"/>',
    acct: '<path d="M12 3.2l9 4.4-9 4.4-9-4.4z"/><path d="M3 12l9 4.4 9-4.4"/><path d="M3 16.4L12 20.8l9-4.4"/>',
    trace: '<path d="M3 17.5l5.6-5.6 3.8 3.8L21 7"/><path d="M15.5 7H21v5.5"/>'};
  const svg = (n, extra = '') => `<svg viewBox="0 0 24 24" aria-hidden="true" ${extra}>${ICON[n]}</svg>`;
  const star = (cx, cy, R) => { const p = []; for (let i = 0; i < 16; i++) { const r = i % 2 ? R * .7654 : R, a = (i * 22.5 - 90) * Math.PI / 180; p.push((cx + r * Math.cos(a)).toFixed(1) + ',' + (cy + r * Math.sin(a)).toFixed(1)); } return p.join(' '); };
  const badge = (n, title, on) => `<div class="badge ${on ? '' : 'lock'}"><svg viewBox="0 0 64 64" aria-hidden="true"><polygon points="${star(32, 32, 30)}" fill="${on ? 'var(--gold-soft)' : 'none'}" stroke="${on ? 'var(--gold)' : 'var(--line2)'}" stroke-width="${on ? 1.8 : 1.2}" stroke-linejoin="round"/><polygon points="${star(32, 32, 21)}" fill="none" stroke="${on ? 'var(--gold)' : 'var(--line2)'}" stroke-width=".8" opacity=".55" stroke-linejoin="round"/><text x="32" y="${String(n).length > 3 ? 37 : 38}" text-anchor="middle" font-family="Alexandria,sans-serif" font-weight="800" font-size="${String(n).length > 3 ? 13 : String(n).length > 2 ? 15 : 18}" fill="${on ? 'var(--gold)' : 'var(--muted)'}">${n}</text></svg><small>${title}</small></div>`;
  const orn = '<div class="orn" aria-hidden="true"><svg><use href="#rub"/></svg></div>';
  const pat = '<div class="pat" aria-hidden="true"><svg><rect width="100%" height="100%" fill="url(#khatam)"/></svg></div>';

  // ===== الشاشات =====
  function home() {
    const now = new Date(), T = timesFor(now), t = today(), cur = nowWin(), sel = ui.win ?? cur, next = Math.min(TOTAL, S.last + 1), j = juzOf(S.last);
    const fri = isFriday(), kp = logPages(t), nx = nextPrayer(now), TT = tot();
    const tdy = t.b * BQ + kp + (t.h.kahf ? KH : 0) + (t.h.mulk ? ML : 0);
    const done = HABITS.filter(([k]) => t.h[k]).length, count = fri ? HABITS.length : HABITS.length - 1;
    const starts = [T.fajr, T.dhuhr, T.asr, T.maghrib, T.isha], dn = dayNum();
    const ay = AYAT[dn % AYAT.length], hd = HADITH[dn % HADITH.length], pct = Math.round(S.last / TOTAL * 100);
    return `<section class="screen">
<div class="hero">${pat}<span class="orb" aria-hidden="true"></span>
<div class="bism qur" aria-label="بسم الله الرحمن الرحيم">بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ</div>
<div class="kick"><span>الصفحة التالية في ختمتك</span><span class="num">${next} / ${TOTAL}</span></div>
<div class="giant">${next}</div>
<div class="chip"><div class="cols"><div><b>${j}</b><span>الجزء</span></div><div><b>${hizbOf(S.last)}</b><span>الحزب</span></div><div><b>${Math.max(0, juzEnd(j) - S.last)}</b><span>صفحة لنهاية الجزء</span></div></div>
<div class="prog"><span>${pct}% من الختمة</span><div class="bar" role="progressbar" aria-valuenow="${pct}" aria-valuemin="0" aria-valuemax="100"><i style="width:${pct}%"></i></div></div></div>
</div>
${S.last === 0 && !Object.keys(S.days).some((k) => S.days[k].log.length) ? `<div class="row" style="margin-top:18px;border-top:1.5px solid var(--line2)"><span class="txt"><b>هل بدأت ختمتك من قبل؟</b><small>اكتب آخر صفحة قرأتها لتبدأ الجلسات بعدها</small></span><button class="btn-line" data-act="tab" data-t="set">ضبط</button></div>` : ''}
<div class="ribhead"><b>${nx.n} بعد ${dur(nx.left)}</b><span>${S.auto ? esc(S.city) + ' · تلقائي' : 'مواقيت يدوية'}</span></div>
<div class="ribbon" role="group" aria-label="أوقات اليوم">${WINS.map((w, i) => `<button data-act="win" data-i="${i}" aria-pressed="${i === sel}" aria-label="${w[0]}" class="${i === sel ? 'on' : ''} ${i < cur ? 'past' : ''} ${i === cur ? 'now' : ''}"><i></i><em>${w[1]}</em><small>${fmt(starts[i])}</small></button>`).join('')}</div>
<div class="stats"><div><b class="${t.b >= S.goal ? 'gold' : ''}">${t.b}<small>/ ${S.goal}</small></b><span>البقرة اليوم</span></div><div><b>${tdy}</b><span>صفحة قرأتها اليوم</span></div><div><b>${streak()}</b><span>${streak() === 1 ? 'يوم' : 'أيام'} متتالية مع البقرة</span></div></div>
<button class="cta" data-act="open"><span><strong>سجّل جلسة قراءة</strong><small>${WINS[sel][0]} · من الصفحة ${next}</small></span><span class="arr"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M19 12H5M11 6l-6 6 6 6"/></svg></span></button>
<button class="bank" data-act="tab" data-t="acct" aria-label="مجموع سور البقرة"><svg class="oct" style="color:var(--gold)"><use href="#rub"/></svg><span class="t"><b>مجموع سور البقرة</b><small>رصيدك منذ بدأت · افتح الحساب</small></span><span class="v">${num(TT.b)}</span></button>
<div class="sec"><h2>وِرد اليوم</h2><span class="num">${done} / ${count}</span></div>
${HABITS.map(([k, n, w], i) => { const lock = k === 'kahf' && !fri, on = !!t.h[k];
  return `<button class="row ${on ? 'done' : ''} ${lock ? 'locked' : ''}" role="checkbox" aria-checked="${on}" ${lock ? 'aria-disabled="true"' : ''} data-act="habit" data-k="${k}"><span class="idx">${pad(i + 1)}</span><span class="txt"><b>${n}</b><small>${lock ? 'تُفتح يوم الجمعة' : w}</small></span><span class="box">${on ? '✓' : ''}</span></button>`; }).join('')}
${t.log.length ? `<div class="sec"><h2>جلسات اليوم</h2><span>يمكنك حذف آخر جلسة فقط</span></div>
${t.log.map((l, i) => `<div class="row"><span class="txt"><b>${WINS[l.w][1]}<span class="muted"> · ${l.b ? 'البقرة والختمة' : (l.to >= l.from ? 'الختمة' : 'البقرة')}</span></b><small>${l.at}</small></span><span class="val">${l.to >= l.from ? l.from + '–' + l.to : '—'}</span>${i === t.log.length - 1 ? `<button class="x" data-act="undo" aria-label="حذف آخر جلسة">×</button>` : ''}</div>`).join('')}` : ''}
${orn}
<div class="ayah"><span class="tag">آية اليوم من سورة البقرة</span><div class="qur">﴿${ay[0]}﴾</div><div class="src">البقرة · الآية ${ay[1]}</div><p class="ref">${ay[2]}</p></div>
<div class="hadith"><p>«${hd[0]}»</p><small>${hd[1]}</small></div>
</section>`;
  }

  function path() {
    const t = today(), todaySet = new Set();
    t.log.forEach((l) => { for (let p = l.from; p <= l.to; p++) todaySet.add(p); });
    let cells = ''; for (let p = 1; p <= TOTAL; p++) cells += `<i class="${todaySet.has(p) ? 't' : p <= S.last ? 'r' : p >= 2 && p <= 49 ? 'b' : ''}"></i>`;
    const r = rate(), left = TOTAL - S.last, j = juzOf(S.last);
    return `<section class="screen">
<div class="kick" style="padding-top:22px"><span>صفحات قرأتها من الختمة</span><span class="num">${Math.round(S.last / TOTAL * 100)}%</span></div>
<div class="giant">${S.last}</div>
<p class="note" style="font-size:13px;color:var(--ink);margin-top:18px">كل مربع صفحة، وكل سطر عشرون صفحة، أي جزء تقريبًا.</p>
<div class="pages" aria-label="${S.last} صفحة مقروءة من ${TOTAL}">${cells}</div>
<div class="legend"><span><i style="background:var(--gold);border-color:var(--gold)"></i>مقروءة</span><span><i style="background:var(--accent);border-color:var(--accent)"></i>اليوم</span><span><i></i>متبقية</span><span><i style="border-color:var(--gold)"></i>سورة البقرة</span></div>
<div class="stats" style="margin-top:24px;grid-template-columns:repeat(2,minmax(0,1fr))"><div><b>${r.v}</b><span>صفحة يوميًا في المتوسط</span></div><div><b class="acc">${left ? Math.ceil(left / r.v) : 0}</b><span>يومًا تقريبًا حتى تختم</span></div></div>
<div class="stats two" style="margin:0 20px"><div><b>${Math.max(0, juzEnd(j) - S.last)}</b><span>صفحة لتختم الجزء ${j}</span></div><div><b>${left}</b><span>صفحة متبقية من المصحف</span></div></div>
<p class="note">${r.est ? 'المعدّل تقديري، ويصبح أدق كلما سجّلت جلسات أكثر. ' : 'المعدّل محسوب من جلساتك المسجّلة. '}في مصحف المدينة: البقرة 48 صفحة (2–49)، والكهف 12 صفحة (293–304)، والملك 3 صفحات (562–564).</p>
<button class="cta plain" data-act="open"><span><strong>سجّل جلسة الآن</strong><small>من الصفحة ${Math.min(TOTAL, S.last + 1)}</small></span><span class="arr"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M19 12H5M11 6l-6 6 6 6"/></svg></span></button>
</section>`;
  }

  function acct() {
    const T = tot(), t = today(), kp = logPages(t), fri = isFriday();
    const nxt = MS.find((m) => m[0] > T.b), prv = [...MS].reverse().find((m) => m[0] <= T.b);
    const from = prv ? prv[0] : 0, p = nxt ? (T.b - from) / (nxt[0] - from) : 1, C = 2 * Math.PI * 42;
    const tdy = t.b * BQ + kp + (t.h.kahf ? KH : 0) + (t.h.mulk ? ML : 0);
    const ledger = [
      ['سورة البقرة', t.b + ' × ' + BQ + ' صفحة', t.b * BQ],
      ['الختمة', t.log.length + (t.log.length === 1 ? ' جلسة' : ' جلسات'), kp],
      ['سورة الكهف', t.h.kahf ? 'الصفحات 293–304' : (fri ? 'لم تُقرأ بعد' : 'يوم الجمعة'), t.h.kahf ? KH : 0],
      ['سورة الملك', t.h.mulk ? 'الصفحات 562–564' : 'لم تُقرأ بعد', t.h.mulk ? ML : 0]];
    return `<section class="screen">
<div class="acct">${pat}<span class="orb" aria-hidden="true"></span>
<div class="kick" style="padding-top:24px"><span>مجموع سور البقرة التي قرأتَها</span><svg width="22" height="22" style="color:var(--gold)" aria-hidden="true"><use href="#rub"/></svg></div>
<div class="giant"><span>${num(T.b)}</span><small>${T.b === 1 ? 'مرّة' : T.b === 2 ? 'مرّتان' : T.b >= 3 && T.b <= 10 ? 'مرّات' : 'مرّة'}</small></div>
<p class="eq"><b>${num(T.pages)}</b> صفحة · تعادل نحو <b>${num(Math.round(T.pages / 20))}</b> جزءًا${T.pages >= TOTAL ? ' · <b>' + (T.pages / TOTAL).toFixed(1) + '</b> ختمة' : ''}</p>
<div class="next"><div class="rw" style="position:relative;width:84px;height:84px;flex:none"><svg class="ring" viewBox="0 0 100 100" aria-hidden="true"><circle cx="50" cy="50" r="42" fill="none" stroke="var(--line2)" stroke-width="7"/><circle cx="50" cy="50" r="42" fill="none" stroke="var(--gold)" stroke-width="7" stroke-dasharray="${(C * p).toFixed(1)} ${C.toFixed(1)}"/></svg><span class="num" style="position:absolute;inset:0;display:flex;align-items:center;justify-content:center;font-weight:800;font-size:19px">${Math.round(p * 100)}%</span></div>
<div class="t">${nxt ? `<small>المنزلة القادمة</small><b>${nxt[1]}</b><em>بقي ${nxt[0] - T.b} ${nxt[0] - T.b === 1 ? 'بقرة' : nxt[0] - T.b <= 10 ? 'بقرات' : 'بقرة'}</em>` : '<small>المنازل</small><b>أتممتَ كل المنازل</b><em>تقبّل الله منك</em>'}</div></div>
</div>
<div class="stats" style="margin-top:20px"><div><b>${recent(7)}</b><span>بقرة في آخر 7 أيام</span></div><div><b>${recent(30)}</b><span>بقرة في آخر 30 يومًا</span></div><div><b class="acc">${bestStreak()}</b><span>أطول سلسلة أيام</span></div></div>
<div class="sec"><h2>حساب اليوم</h2><span>بالصفحات، مصحف المدينة</span></div>
${ledger.map(([n, c, v]) => `<div class="row ${v ? '' : 'zero'}"><span class="txt"><b>${n}</b><small>${c}</small></span><span class="val">${v} ص</span></div>`).join('')}
<div class="total"><span style="font-size:14px;font-weight:600">المجموع</span><b>${tdy} ص</b></div>
<p class="note">كل قراءة كاملة للبقرة تساوي ${BQ} صفحة، أي جزءين وثلثي جزء تقريبًا.</p>
<div class="sec"><h2>المنازل</h2><span class="num">${MS.filter((m) => m[0] <= T.b).length} / ${MS.length}</span></div>
<div class="badges">${MS.map(([n, ti]) => badge(n, ti, n <= T.b)).join('')}</div>
${orn}
<div class="hadith" style="margin-top:14px"><p>«${HADITH[4][0]}»</p><small>${HADITH[4][1]}</small></div>
</section>`;
  }

  function trace() {
    const end = keyDate(dayKey()), list = [];
    for (let i = 7; i >= 0; i--) { const d = new Date(end); d.setDate(d.getDate() - i); list.push(ymd(d)); }
    const keys = Object.keys(S.days), T = tot();
    const row = (name, k) => `<div class="grid-row"><span>${name}</span><div>${list.map((d, i) => `<i class="${S.days[d] && S.days[d].h[k] ? 'y' : ''} ${i === 7 ? 't' : ''}"></i>`).join('')}</div></div>`;
    let heat = '';
    for (let i = 83; i >= 0; i--) {
      const d = new Date(end); d.setDate(d.getDate() - i); const x = S.days[ymd(d)], b = x ? x.b : 0;
      heat += `<i class="${b >= 4 ? 'l4' : b === 3 ? 'l3' : b === 2 ? 'l2' : b === 1 ? 'l1' : ''}" style="grid-row:${d.getDay() + 1}${i === 0 ? ';outline:1.5px solid var(--ink);outline-offset:1px' : ''}" title="${ymd(d)}: ${b}"></i>`;
    }
    return `<section class="screen">
<div class="kick" style="padding-top:22px"><span>مرّة قرأت فيها سورة البقرة منذ البداية</span><span class="num">${num(T.b * BQ)} ص</span></div>
<div class="giant">${num(T.b)}</div>
<div class="days">${list.map((d, i) => `<div class="${i === 7 ? 'today' : ''}"><b>${S.days[d] ? S.days[d].b : 0}</b><span>${i === 7 ? 'اليوم' : DAYN[keyDate(d).getDay()].replace('ال', '')}</span></div>`).join('')}</div>
<div class="stats two" style="margin:0 20px"><div><b>${num(T.kp)}</b><span>صفحة في الختمة منذ البداية</span></div><div><b>${num(T.pages)}</b><span>صفحة قرأتها إجمالًا</span></div></div>
<div class="sec"><h2>خريطة الثبات</h2><span>آخر 12 أسبوعًا</span></div>
<div class="heat" aria-label="عدد مرات قراءة البقرة في كل يوم من آخر 12 أسبوعًا">${heat}</div>
<div class="legend" style="margin-top:10px"><span>أقل</span><span><i style="background:var(--line)"></i></span><span><i style="background:color-mix(in srgb,var(--gold) 38%,transparent)"></i></span><span><i style="background:color-mix(in srgb,var(--gold) 70%,transparent)"></i></span><span><i style="background:var(--gold)"></i></span><span><i style="background:var(--accent)"></i></span><span>أكثر</span></div>
<div class="sec"><h2>ثبات العبادات</h2><span>آخر 8 أيام</span></div>
${row('الفجر', 'fajr')}${row('الضحى', 'duha')}${row('العشاء', 'isha')}${row('القيام', 'qiyam')}${row('الملك', 'mulk')}
${orn}
<div class="hadith" style="margin-top:14px"><p>«${HADITH[3][0]}»</p><small>${HADITH[3][1]}</small></div>
</section>`;
  }

  function shield() {
    const st = FLOWS[ui.mode][ui.step];
    return `<section class="shield">
<div style="display:flex;justify-content:space-between;align-items:center"><span style="font-size:12px;font-weight:600">الدرع</span><button class="btn-line" data-act="tab" data-t="home">إغلاق</button></div>
<span class="stop">قِف.</span>
<div class="breath" aria-hidden="true"><div></div><span>تنفّس ببطء</span></div>
<div class="seg"><button class="${ui.mode === 'urge' ? 'on' : ''}" data-act="mode" data-m="urge">راودتني فكرة</button><button class="${ui.mode === 'fell' ? 'on' : ''}" data-act="mode" data-m="fell">وقعتُ في زلّة</button></div>
<div class="step"><span class="n">${ui.step + 1}</span><div><b>${st[0]}</b><p>${st[1]}</p></div></div>
<button class="btn-ink" data-act="next">${ui.step < 2 ? 'فعلتُ ذلك، التالي' : 'العودة إلى يومي'}</button>
<p class="qur" style="margin:0;font-size:23px;text-align:center;line-height:1.9">﴿لَا تَقْنَطُوا مِن رَّحْمَةِ اللَّهِ﴾</p>
</section>`;
  }

  function settings() {
    const T = [['fajr', 'الفجر'], ['dhuhr', 'الظهر'], ['asr', 'العصر'], ['maghrib', 'المغرب'], ['isha', 'العشاء']], tt = timesFor(new Date());
    const known = CITIES.some((c) => c[0] === S.city);
    const M = Prayer.METHODS;
    return `<section class="screen">
<div class="sec" style="margin-top:24px"><h2>المظهر</h2><span>ليلي أو نهاري</span></div>
<div class="seg set"><button class="${S.theme === 'dark' ? 'on' : ''}" data-act="theme" data-v="dark">ليلي</button><button class="${S.theme === 'light' ? 'on' : ''}" data-act="theme" data-v="light">نهاري</button></div>
<div class="sec"><h2>مواقيت الصلاة</h2><span>تحدد وقت كل جلسة</span></div>
<div class="seg set"><button class="${S.auto ? 'on' : ''}" data-act="auto" data-v="1">تلقائي بالموقع</button><button class="${S.auto ? '' : 'on'}" data-act="auto" data-v="0">يدوي</button></div>
${S.auto ? `<label class="field"><span>المدينة</span><select data-city>${known ? '' : `<option selected>${esc(S.city)}</option>`}${CITIES.map((c) => `<option ${c[0] === S.city ? 'selected' : ''}>${c[0]}</option>`).join('')}</select></label>
<div class="field"><span>موقعي الحالي<small>يُحسب على جهازك ولا يُرسل لأي جهة</small></span><button class="btn-line" data-act="geo">تحديد</button></div>
<label class="field"><span>طريقة الحساب</span><select data-method>${Object.keys(M).map((k) => `<option value="${k}" ${k === S.method ? 'selected' : ''}>${M[k].name}</option>`).join('')}</select></label>
<div class="ptimes" aria-label="مواقيت اليوم">${T.map(([k, n]) => `<div>${n}<b>${fmt(tt[k])}</b></div>`).join('')}</div>
<p class="note">تُحسب المواقيت فلكيًا دون اتصال، بتوقيت جهازك. قد تختلف دقيقة أو دقيقتين عن تقويم مسجدك، فاعتمد اليدوي إن شئت.</p>`
      : `${T.map(([k, n]) => `<label class="field"><span>${n}</span><input type="time" data-time="${k}" value="${S.times[k]}"></label>`).join('')}
<p class="note">عدّلها حسب مدينتك، فالمواقيت تتغير خلال السنة. يبدأ يومك في التطبيق عند الفجر، فقيام الليل يُحسب لليوم الذي قبله.</p>`}
<div class="sec"><h2>الختمة</h2><span>آخر صفحة قرأتها</span></div>
<label class="field"><span>آخر صفحة</span><input type="number" inputmode="numeric" min="0" max="${TOTAL}" data-last value="${S.last}"></label>
<div class="sec"><h2>سورة البقرة</h2><span>هدفك ورصيدك</span></div>
<div class="field"><span>هدف اليوم<small>عدد مرات قراءة البقرة</small></span><div class="mini"><button data-act="goal" data-d="-1" aria-label="أقل">−</button><b>${S.goal}</b><button data-act="goal" data-d="1" aria-label="أكثر">+</button></div></div>
<label class="field"><span>رصيد سابق<small>مرات قرأتَ فيها البقرة قبل التطبيق</small></span><input type="number" inputmode="numeric" min="0" max="100000" data-base value="${S.base}"></label>
<div class="sec"><h2>البيانات</h2><span>محفوظة على هذا الجهاز فقط</span></div>
<div class="actions"><button class="btn-ink" data-act="export">تنزيل نسخة احتياطية</button>
<button class="btn-line" style="min-height:52px" data-act="import">استعادة من نسخة احتياطية</button>
<input type="file" accept="application/json" id="file" hidden></div>
<p class="note">التطبيق لا يرسل بياناتك إلى أي مكان. إن مسحت بيانات المتصفح ضاعت، فنزّل نسخة احتياطية كل فترة. للتنبيهات، اضبط منبّه الهاتف على مواعيد الضحى والملك وإخراج الهاتف من الغرفة.</p>
</section>`;
  }

  function sheet() {
    const next = Math.min(TOTAL, S.last + 1), n = ui.to - S.last;
    return `<div class="scrim" data-act="close-bg"><div class="sheet" role="dialog" aria-modal="true" aria-label="جلسة جديدة"><div class="grab"></div>
<div class="head"><span>جلسة جديدة</span><span>${WINS[ui.sWin][0]}</span></div>
<div class="wins">${WINS.map((w, i) => `<button class="${i === ui.sWin ? 'on' : ''}" data-act="swin" data-i="${i}">${w[1]}</button>`).join('')}</div>
<button class="chk ${ui.withB ? 'on' : ''}" role="checkbox" aria-checked="${ui.withB}" data-act="toggleB"><span><b>قرأتُ سورة البقرة كاملة</b><small>تُضاف مرة إلى عدّاد اليوم، 48 صفحة${ui.withB ? ' · رصيدك يصير ' + num(tot().b + 1) : ''}</small></span><span class="tick">${ui.withB ? '✓' : ''}</span></button>
<p style="margin:0;font-size:13px;opacity:.75">${S.last >= TOTAL ? 'أتممتَ الختمة، الحمد لله.' : 'ثم أكملتُ الختمة من الصفحة ' + next + ' حتى'}</p>
<div class="stepper"><button data-act="to" data-d="-1" aria-label="صفحة أقل">−</button><div class="mid"><b>${ui.to}</b><span>${n > 0 ? n + (n === 1 ? ' صفحة' : n <= 10 ? ' صفحات' : ' صفحة') : 'بلا صفحات من الختمة'}</span></div><button class="plus" data-act="to" data-d="1" aria-label="صفحة أكثر">+</button></div>
<div class="quick">${[5, 10, 20].map((q) => `<button data-act="to" data-d="${q}">+${q}</button>`).join('')}<button data-act="tojuz">نهاية الجزء</button></div>
<div class="btns"><button class="cancel" data-act="close">إلغاء</button><button class="save" data-act="save">حفظ الجلسة</button></div>
</div></div>`;
  }

  // ===== العرض =====
  const TABS = [['home', 'اليوم'], ['path', 'الختمة'], ['shield', 'الدرع'], ['acct', 'الحساب'], ['trace', 'الأثر']];
  function buildDock() {
    document.getElementById('dock').innerHTML = TABS.map(([k, l]) => k === 'shield'
      ? `<button class="mid" data-act="tab" data-t="${k}" aria-label="${l}"><i class="orb2">${svg(k)}</i><span>${l}</span></button>`
      : `<button data-act="tab" data-t="${k}" aria-label="${l}">${svg(k)}<span>${l}</span></button>`).join('');
  }
  function applyTheme() {
    document.documentElement.dataset.theme = S.theme === 'light' ? 'light' : 'dark';
    document.getElementById('themeColor').content = S.theme === 'light' ? '#ECEAE4' : '#0D0C0A';
  }
  function render() {
    const now = new Date(), d = keyDate(dayKey());
    const top = document.getElementById('top');
    top.className = 'top' + (ui.tab === 'shield' ? ' sh' : '');
    top.innerHTML = `<div class="brand"><svg aria-hidden="true"><use href="#rub"/></svg><span class="logo">وِرد</span></div><div class="when"><span>${DAYN[d.getDay()]} ${d.getDate()} ${MON[d.getMonth()]} · ${WINS[nowWin()][1]}</span><small>${hijri(now)}</small></div><button class="gear" data-act="gear" aria-label="${ui.tab === 'set' ? 'إغلاق الإعدادات' : 'الإعدادات'}"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" aria-hidden="true"><path d="M4 7h9M17.5 7H20M4 12h3M11.5 12H20M4 17h10M18.5 17H20"/><circle cx="15.2" cy="7" r="2.2"/><circle cx="9.2" cy="12" r="2.2"/><circle cx="16.2" cy="17" r="2.2"/></svg></button>`;
    document.getElementById('main').innerHTML = { home, path, acct, trace, shield, set: settings }[ui.tab]();
    document.querySelectorAll('#dock button').forEach((b) => {
      const on = b.dataset.t === ui.tab; b.classList.toggle('on', on);
      if (on) b.setAttribute('aria-current', 'page'); else b.removeAttribute('aria-current');
    });
    document.getElementById('layer').innerHTML = ui.sheet ? sheet() : '';
  }
  function toast(msg, ms = 2400) {
    const el = document.createElement('div'); el.className = 'toast'; el.textContent = msg; el.setAttribute('role', 'status');
    document.body.appendChild(el); setTimeout(() => el.remove(), ms);
  }
  function ensureSeen() { if (!Array.isArray(S.seen)) S.seen = MS.filter((m) => m[0] <= tot().b).map((m) => m[0]); }

  document.addEventListener('click', (e) => {
    const b = e.target.closest('[data-act]'); if (!b) return;
    const a = b.dataset.act, t = today();
    if (a === 'close-bg' && e.target !== b) return;
    switch (a) {
      case 'tab': ui.tab = b.dataset.t; ui.step = 0; window.scrollTo({ top: 0 }); break;
      case 'gear': if (ui.tab === 'set') ui.tab = ui.prev; else { ui.prev = ui.tab; ui.tab = 'set'; } window.scrollTo({ top: 0 }); break;
      case 'win': ui.win = +b.dataset.i; break;
      case 'habit': { const k = b.dataset.k; if (k === 'kahf' && !isFriday()) { toast('سورة الكهف تُفتح يوم الجمعة'); return; } t.h[k] = !t.h[k]; save(); break; }
      case 'open': ui.sheet = true; ui.sWin = ui.win ?? nowWin(); ui.withB = true; ui.to = Math.min(TOTAL, S.last + 7); break;
      case 'swin': ui.sWin = +b.dataset.i; break;
      case 'toggleB': ui.withB = !ui.withB; break;
      case 'to': ui.to = Math.max(S.last, Math.min(TOTAL, ui.to + +b.dataset.d)); break;
      case 'tojuz': ui.to = Math.min(TOTAL, juzEnd(juzOf(S.last + 1))); break;
      case 'close': case 'close-bg': ui.sheet = false; break;
      case 'save': {
        if (!ui.withB && ui.to <= S.last) { toast('لم تسجّل شيئًا في هذه الجلسة'); return; }
        const now = new Date(), before = tot().b;
        t.log.push({ w: ui.sWin, b: ui.withB, from: S.last + 1, to: ui.to, at: pad(now.getHours()) + ':' + pad(now.getMinutes()) });
        if (ui.withB) t.b++;
        S.last = ui.to; ui.sheet = false; ui.win = ui.sWin;
        const hit = MS.filter((m) => m[0] > before && m[0] <= tot().b && !S.seen.includes(m[0]));
        hit.forEach((m) => S.seen.push(m[0])); save();
        toast(hit.length ? 'بلغتَ «' + hit[hit.length - 1][1] + '»، تقبّل الله منك' : S.last >= TOTAL ? 'أتممتَ الختمة، تقبّل الله منك' : ui.withB ? 'تقبّل الله منك. رصيدك ' + num(tot().b) + ' بقرة' : 'حُفظت الجلسة. التالية من الصفحة ' + (S.last + 1), hit.length ? 4200 : 2400);
        break; }
      case 'undo': {
        const l = t.log.pop(); if (!l) return;
        if (l.b) t.b = Math.max(0, t.b - 1);
        if (l.to >= l.from) S.last = l.from - 1;
        S.seen = S.seen.filter((n) => n <= tot().b);
        save(); toast('حُذفت آخر جلسة'); break; }
      case 'mode': ui.mode = b.dataset.m; ui.step = 0; break;
      case 'next': if (ui.step < 2) ui.step++; else { ui.tab = 'home'; ui.step = 0; } break;
      case 'theme': S.theme = b.dataset.v; applyTheme(); save(); break;
      case 'auto': S.auto = b.dataset.v === '1'; save(); break;
      case 'goal': S.goal = Math.max(1, Math.min(10, S.goal + +b.dataset.d)); save(); break;
      case 'geo':
        if (!navigator.geolocation) { toast('المتصفح لا يدعم تحديد الموقع'); return; }
        toast('جارٍ تحديد موقعك…');
        navigator.geolocation.getCurrentPosition((p) => { S.lat = +p.coords.latitude.toFixed(4); S.lng = +p.coords.longitude.toFixed(4); S.city = 'موقعي الحالي'; S.auto = true; save(); toast('حُدّد موقعك وحُسبت المواقيت'); render(); },
          () => toast('تعذّر تحديد الموقع، اختر مدينتك من القائمة'), { timeout: 12000, maximumAge: 6e5 });
        return;
      case 'export': {
        const blob = new Blob([JSON.stringify(S, null, 1)], { type: 'application/json' });
        const u = URL.createObjectURL(blob), link = document.createElement('a');
        link.href = u; link.download = 'wird-' + dayKey() + '.json'; link.click(); setTimeout(() => URL.revokeObjectURL(u), 1000); return; }
      case 'import': document.getElementById('file').click(); return;
    }
    render();
  });
  document.addEventListener('change', (e) => {
    const el = e.target;
    if (el.dataset.time !== undefined && /^\d\d:\d\d$/.test(el.value)) { S.times[el.dataset.time] = el.value; save(); toast('حُفظ الوقت'); render(); }
    else if (el.dataset.city !== undefined) { const c = CITIES.find((x) => x[0] === el.value); if (c) { S.city = c[0]; S.lat = c[1]; S.lng = c[2]; save(); toast('حُسبت مواقيت ' + c[0]); } render(); }
    else if (el.dataset.method !== undefined) { S.method = el.value; save(); render(); }
    else if (el.dataset.base !== undefined) { const v = Math.round(+el.value); S.base = v >= 0 && v <= 100000 ? v : 0; S.seen = MS.filter((m) => m[0] <= tot().b).map((m) => m[0]); save(); toast('رصيدك الآن ' + num(tot().b) + ' بقرة'); render(); }
    else if (el.dataset.last !== undefined) { const v = Math.round(+el.value); if (v >= 0 && v <= TOTAL) { S.last = v; save(); toast('آخر صفحة الآن ' + v); } render(); }
    else if (el.id === 'file' && el.files[0]) {
      el.files[0].text().then((txt) => { const d = JSON.parse(txt); if (!d || d.v !== 1 || !d.days) throw 0; S = migrate(d); ensureSeen(); applyTheme(); save(); toast('استُعيدت بياناتك'); render(); })
        .catch(() => toast('الملف غير صالح'));
    }
  });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape' && ui.sheet) { ui.sheet = false; render(); } });
  // يحدّث الوقت والنافذة الحالية كل دقيقة، ويبدأ يومًا جديدًا عند الفجر
  setInterval(() => { if (!ui.sheet && !document.activeElement.matches('input,select')) render(); }, 60000);
  document.addEventListener('visibilitychange', () => { if (!document.hidden) render(); });

  S = load(); ensureSeen(); applyTheme(); save();
  buildDock(); render();
  if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});
})();
