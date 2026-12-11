'use strict';
/* وِرد: تطبيق متابعة الوِرد اليومي والختمة. كل البيانات محفوظة على الجهاز (localStorage). */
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

  // بيانات البداية: فارغة. كل ما تسجّله يبقى على جهازك فقط.
  const SEED = {
    v: 1, last: 0, start: null,
    times: { fajr: '04:55', dhuhr: '11:35', asr: '14:20', maghrib: '16:40', isha: '18:00' },
    days: {}};

  let S;
  const ui = { tab: 'home', win: null, sheet: false, sWin: 0, withB: true, to: 0, mode: 'urge', step: 0 };

  function load() {
    try { const d = JSON.parse(localStorage.getItem(KEY)); if (d && d.v === 1) return d; } catch (e) {}
    const d = JSON.parse(JSON.stringify(SEED)); d.start = ymd(new Date()); return d;
  }
  function save() { try { localStorage.setItem(KEY, JSON.stringify(S)); } catch (e) { toast('تعذّر الحفظ على الجهاز'); } }

  const pad = (n) => String(n).padStart(2, '0');
  const ymd = (d) => d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate());
  const mins = (t) => { const [h, m] = t.split(':').map(Number); return h * 60 + m; };
  // يبدأ اليوم عند الفجر، فما قبل الفجر من الليل يتبع اليوم السابق (مثل قيام الليل)
  function dayKey(now = new Date()) {
    const d = new Date(now);
    if (now.getHours() * 60 + now.getMinutes() < mins(S.times.fajr)) d.setDate(d.getDate() - 1);
    return ymd(d);
  }
  function nowWin(now = new Date()) {
    const m = now.getHours() * 60 + now.getMinutes(), t = S.times;
    if (m < mins(t.fajr)) return 4;
    if (m < mins(t.dhuhr)) return 0;
    if (m < mins(t.asr)) return 1;
    if (m < mins(t.maghrib)) return 2;
    if (m < mins(t.isha)) return 3;
    return 4;
  }
  const keyDate = (k) => { const [y, m, d] = k.split('-').map(Number); return new Date(y, m - 1, d); };
  const today = () => { const k = dayKey(); if (!S.days[k]) S.days[k] = { b: 0, h: {}, log: [] }; return S.days[k]; };
  const isFriday = () => keyDate(dayKey()).getDay() === 5;
  const juzOf = (p) => p < 22 ? 1 : Math.min(30, Math.floor((p - 2) / 20) + 1);
  const hizbOf = (p) => Math.min(60, Math.floor((Math.max(p, 2) - 2) / 10) + 1);
  const juzEnd = (j) => j === 30 ? TOTAL : 21 + (j - 1) * 20;
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

  function streak() {
    let n = 0; const d = keyDate(dayKey());
    if (!(S.days[ymd(d)] && S.days[ymd(d)].b > 0)) d.setDate(d.getDate() - 1);
    while (S.days[ymd(d)] && S.days[ymd(d)].b > 0) { n++; d.setDate(d.getDate() - 1); }
    return n;
  }
  function rate() {
    const ks = Object.keys(S.days).filter((k) => S.days[k].log.length).sort();
    if (!ks.length) return { v: 20, est: true };
    const span = Math.max(1, Math.round((keyDate(dayKey()) - keyDate(ks[0])) / 864e5) + 1);
    const pages = ks.reduce((a, k) => a + S.days[k].log.reduce((x, l) => x + (l.to - l.from + 1), 0), 0);
    return { v: Math.max(1, Math.round(pages / span)), est: span < 3 };
  }
  const logPages = (t) => t.log.reduce((a, l) => a + Math.max(0, l.to - l.from + 1), 0);

  // ===== الشاشات =====
  function home() {
    const t = today(), cur = nowWin(), sel = ui.win ?? cur, next = Math.min(TOTAL, S.last + 1), j = juzOf(S.last);
    const fri = isFriday(), kp = logPages(t);
    const tot = t.b * BQ + kp + (t.h.kahf ? KH : 0) + (t.h.mulk ? ML : 0);
    const done = HABITS.filter(([k]) => t.h[k]).length, count = fri ? HABITS.length : HABITS.length - 1;
    const ledger = [
      ['سورة البقرة', t.b + ' × ' + BQ + ' صفحة', t.b * BQ],
      ['الختمة', t.log.length + (t.log.length === 1 ? ' جلسة' : ' جلسات'), kp],
      ['سورة الكهف', t.h.kahf ? 'الصفحات 293–304' : (fri ? 'لم تُقرأ بعد' : 'يوم الجمعة'), t.h.kahf ? KH : 0],
      ['سورة الملك', t.h.mulk ? 'الصفحات 562–564' : 'لم تُقرأ بعد', t.h.mulk ? ML : 0]];
    return `<section class="screen">
<div class="hero"><span class="orb" aria-hidden="true"></span>
<div class="kick"><span>الصفحة التالية في ختمتك</span><span class="num">${next} / ${TOTAL}</span></div>
<div class="giant">${next}</div>
<div class="chip glass"><div><b>${j}</b><span>الجزء</span></div><div><b>${hizbOf(S.last)}</b><span>الحزب</span></div><div><b>${Math.max(0, juzEnd(j) - S.last)}</b><span>صفحة لنهاية الجزء</span></div></div>
</div>
${S.last === 0 && !Object.keys(S.days).some((k) => S.days[k].log.length) ? `<div class="row" style="margin-top:18px;border-top:1.5px solid var(--ink)"><span class="txt"><b>هل بدأت ختمتك من قبل؟</b><small>اكتب آخر صفحة قرأتها لتبدأ الجلسات بعدها</small></span><button class="btn-line" data-act="tab" data-t="set">ضبط</button></div>` : ''}
<div class="ribbon" role="group" aria-label="أوقات اليوم">${WINS.map((w, i) => `<button data-act="win" data-i="${i}" aria-pressed="${i === sel}" aria-label="${w[0]}" class="${i === sel ? 'on' : i < cur ? 'past' : ''} ${i === cur ? 'now' : ''}"><i></i><em>${w[1]}</em></button>`).join('')}</div>
<div class="stats"><div><b>${t.b}</b><span>البقرة اليوم</span></div><div><b>${tot}</b><span>صفحة قرأتها اليوم</span></div><div><b>${streak()}</b><span>${streak() === 1 ? 'يوم' : 'يومًا'} متتالية مع البقرة</span></div></div>
<button class="cta" data-act="open"><span><strong>سجّل جلسة قراءة</strong><small>${WINS[sel][0]} · من الصفحة ${next}</small></span><span class="arr">←</span></button>
<div class="sec"><h2>وِرد اليوم</h2><span class="num">${done} / ${count}</span></div>
${HABITS.map(([k, n, w], i) => { const lock = k === 'kahf' && !fri, on = !!t.h[k];
  return `<button class="row ${on ? 'done' : ''} ${lock ? 'locked' : ''}" role="checkbox" aria-checked="${on}" ${lock ? 'aria-disabled="true"' : ''} data-act="habit" data-k="${k}"><span class="idx">${pad(i + 1)}</span><span class="txt"><b>${n}</b><small>${lock ? 'تُفتح يوم الجمعة' : w}</small></span><span class="box">${on ? '✓' : ''}</span></button>`; }).join('')}
<div class="sec"><h2>حساب اليوم</h2><span>بالصفحات، مصحف المدينة</span></div>
${ledger.map(([n, c, v]) => `<div class="row ${v ? '' : 'zero'}"><span class="txt"><b>${n}</b><small>${c}</small></span><span class="val">${v} ص</span></div>`).join('')}
<div class="total"><span style="font-size:14px;font-weight:600">المجموع</span><b>${tot} ص</b></div>
<p class="note">${tot ? 'كل قراءة كاملة للبقرة تساوي 48 صفحة، أي جزءين وثلثي جزء تقريبًا.' : 'لم تسجّل قراءة اليوم بعد. أول جلسة تبدأ من الصفحة ' + next + '.'}</p>
${t.log.length ? `<div class="sec"><h2>جلسات اليوم</h2><span>يمكنك حذف آخر جلسة فقط</span></div>
${t.log.map((l, i) => `<div class="row"><span class="txt"><b>${WINS[l.w][1]}<span class="muted"> · ${l.b ? 'البقرة والختمة' : (l.to >= l.from ? 'الختمة' : 'البقرة')}</span></b><small>${l.at}</small></span><span class="val">${l.to >= l.from ? l.from + '–' + l.to : '—'}</span>${i === t.log.length - 1 ? `<button class="x" data-act="undo" aria-label="حذف آخر جلسة">×</button>` : ''}</div>`).join('')}` : ''}
<p class="quote">«اقرؤوا سورة البقرة، فإنّ أخذها بركة، وتركها حسرة»</p><p class="note" style="margin-top:2px">رواه مسلم</p>
</section>`;
  }

  function path() {
    const t = today(), todaySet = new Set();
    t.log.forEach((l) => { for (let p = l.from; p <= l.to; p++) todaySet.add(p); });
    let cells = ''; for (let p = 1; p <= TOTAL; p++) cells += `<i class="${todaySet.has(p) ? 't' : p <= S.last ? 'r' : ''}"></i>`;
    const r = rate(), left = TOTAL - S.last, j = juzOf(S.last);
    return `<section class="screen">
<div class="kick"><span>صفحات قرأتها من الختمة</span><span class="num">${Math.round(S.last / TOTAL * 100)}%</span></div>
<div class="giant">${S.last}</div>
<p class="note" style="font-size:13px;color:var(--ink);margin-top:18px">كل مربع صفحة، وكل سطر عشرون صفحة، أي جزء تقريبًا.</p>
<div class="pages" aria-label="${S.last} صفحة مقروءة من ${TOTAL}">${cells}</div>
<div class="legend"><span><i style="background:var(--ink);border-color:var(--ink)"></i>مقروءة</span><span><i style="background:var(--accent);border-color:var(--accent)"></i>اليوم</span><span><i></i>متبقية</span></div>
<div class="stats" style="margin-top:24px;grid-template-columns:repeat(2,minmax(0,1fr))"><div><b>${r.v}</b><span>صفحة يوميًا في المتوسط</span></div><div><b class="acc">${left ? Math.ceil(left / r.v) : 0}</b><span>يومًا تقريبًا حتى تختم</span></div></div>
<div class="stats two" style="margin:0 20px"><div><b>${Math.max(0, juzEnd(j) - S.last)}</b><span>صفحة لتختم الجزء ${j}</span></div><div><b>${left}</b><span>صفحة متبقية من المصحف</span></div></div>
<p class="note">${r.est ? 'المعدّل تقديري، ويصبح أدق كلما سجّلت جلسات أكثر. ' : 'المعدّل محسوب من جلساتك المسجّلة. '}في مصحف المدينة: البقرة 48 صفحة (2–49)، والكهف 12 صفحة (293–304)، والملك 3 صفحات (562–564).</p>
<button class="cta" data-act="open"><span><strong>سجّل جلسة الآن</strong><small>من الصفحة ${Math.min(TOTAL, S.last + 1)}</small></span><span class="arr">←</span></button>
</section>`;
  }

  function trace() {
    const end = keyDate(dayKey()), list = [];
    for (let i = 7; i >= 0; i--) { const d = new Date(end); d.setDate(d.getDate() - i); list.push(ymd(d)); }
    const keys = Object.keys(S.days).filter((k) => !S.start || k >= S.start);
    const bTotal = keys.reduce((a, k) => a + S.days[k].b, 0);
    const kTotal = keys.reduce((a, k) => a + logPages(S.days[k]), 0);
    const row = (name, k) => `<div class="grid-row"><span>${name}</span><div>${list.map((d, i) => `<i class="${S.days[d] && S.days[d].h[k] ? 'y' : ''} ${i === 7 ? 't' : ''}"></i>`).join('')}</div></div>`;
    return `<section class="screen">
<div class="kick"><span>مرّة قرأت فيها سورة البقرة منذ البداية</span><span class="num">${bTotal * BQ} ص</span></div>
<div class="giant">${bTotal}</div>
<div class="days">${list.map((d, i) => `<div class="${i === 7 ? 'today' : ''}"><b>${S.days[d] ? S.days[d].b : 0}</b><span>${i === 7 ? 'اليوم' : DAYN[keyDate(d).getDay()].replace('ال', '')}</span></div>`).join('')}</div>
<div class="stats two" style="margin:0 20px"><div><b>${kTotal}</b><span>صفحة في الختمة منذ البداية</span></div><div><b>${bTotal * BQ + kTotal}</b><span>صفحة قرأتها إجمالًا</span></div></div>
<div class="sec"><h2>ثبات العبادات</h2><span>آخر 8 أيام</span></div>
${row('الفجر', 'fajr')}${row('الضحى', 'duha')}${row('العشاء', 'isha')}${row('القيام', 'qiyam')}${row('الملك', 'mulk')}
<p class="quote">«تشفع لصاحبها يوم القيامة»</p>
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
<p style="margin:0;font-family:'Amiri',serif;font-size:22px;text-align:center">﴿لَا تَقْنَطُوا مِن رَّحْمَةِ اللَّهِ﴾</p>
</section>`;
  }

  function settings() {
    const T = [['fajr', 'الفجر'], ['dhuhr', 'الظهر'], ['asr', 'العصر'], ['maghrib', 'المغرب'], ['isha', 'العشاء']];
    return `<section class="screen">
<div class="sec" style="margin-top:24px"><h2>مواقيت الصلاة</h2><span>تحدد وقت كل جلسة</span></div>
${T.map(([k, n]) => `<label class="field"><span>${n}</span><input type="time" data-time="${k}" value="${S.times[k]}"></label>`).join('')}
<p class="note">عدّلها حسب مدينتك، فالمواقيت تتغير خلال السنة. يبدأ يومك في التطبيق عند الفجر، فقيام الليل يُحسب لليوم الذي قبله.</p>
<div class="sec"><h2>الختمة</h2><span>آخر صفحة قرأتها</span></div>
<label class="field"><span>آخر صفحة</span><input type="number" inputmode="numeric" min="0" max="${TOTAL}" data-last value="${S.last}"></label>
<div class="sec"><h2>البيانات</h2><span>محفوظة على هذا الجهاز فقط</span></div>
<div class="actions"><button class="btn-ink" data-act="export">تنزيل نسخة احتياطية</button>
<button class="btn-line" style="min-height:52px" data-act="import">استعادة من نسخة احتياطية</button>
<input type="file" accept="application/json" id="file" hidden></div>
<p class="note">التطبيق لا يرسل بياناتك إلى أي مكان. إن مسحت بيانات المتصفح ضاعت، فنزّل نسخة احتياطية كل فترة. للتنبيهات، اضبط منبّه الهاتف على مواعيد الضحى والملك وإخراج الهاتف من الغرفة.</p>
</section>`;
  }

  function sheet() {
    const next = Math.min(TOTAL, S.last + 1), n = ui.to - S.last;
    return `<div class="scrim" data-act="close-bg"><div class="sheet glass-d" role="dialog" aria-modal="true" aria-label="جلسة جديدة">
<div class="head"><span>جلسة جديدة</span><span>${WINS[ui.sWin][0]}</span></div>
<div class="wins">${WINS.map((w, i) => `<button class="${i === ui.sWin ? 'on' : ''}" data-act="swin" data-i="${i}">${w[1]}</button>`).join('')}</div>
<button class="chk ${ui.withB ? 'on' : ''}" role="checkbox" aria-checked="${ui.withB}" data-act="toggleB"><span><b>قرأتُ سورة البقرة كاملة</b><small>تُضاف مرة إلى عدّاد اليوم، 48 صفحة</small></span><span class="tick">${ui.withB ? '✓' : ''}</span></button>
<p style="margin:0;font-size:13px;opacity:.7">${S.last >= TOTAL ? 'أتممتَ الختمة، الحمد لله.' : 'ثم أكملتُ الختمة من الصفحة ' + next + ' حتى'}</p>
<div class="stepper"><button data-act="to" data-d="-1" aria-label="صفحة أقل">−</button><div class="mid"><b>${ui.to}</b><span>${n > 0 ? n + (n === 1 ? ' صفحة' : n <= 10 ? ' صفحات' : ' صفحة') : 'بلا صفحات من الختمة'}</span></div><button class="plus" data-act="to" data-d="1" aria-label="صفحة أكثر">+</button></div>
<div class="quick">${[5, 10, 20].map((q) => `<button data-act="to" data-d="${q}">+${q}</button>`).join('')}<button data-act="tojuz">نهاية الجزء</button></div>
<div class="btns"><button class="cancel" data-act="close">إلغاء</button><button class="save" data-act="save">حفظ الجلسة</button></div>
</div></div>`;
  }

  // ===== العرض =====
  const TABS = [['home', 'اليوم'], ['path', 'الختمة'], ['shield', 'الدرع'], ['trace', 'الأثر'], ['set', 'الإعدادات']];
  function render() {
    const d = keyDate(dayKey());
    document.getElementById('date').textContent = DAYN[d.getDay()] + ' ' + d.getDate() + ' ' + MON[d.getMonth()] + ' · ' + WINS[nowWin()][1];
    document.getElementById('top').style.background = ui.tab === 'shield' ? 'var(--accent)' : '';
    const main = document.getElementById('main');
    main.innerHTML = { home, path, trace, shield, set: settings }[ui.tab]();
    document.getElementById('tabs').innerHTML = TABS.map(([k, l]) => `<button class="${ui.tab === k ? 'on' : ''} ${k === 'shield' ? 'sh' : ''}" data-act="tab" data-t="${k}" ${ui.tab === k ? 'aria-current="page"' : ''}><i></i>${l}</button>`).join('');
    document.getElementById('layer').innerHTML = ui.sheet ? sheet() : '';
  }
  function toast(msg) {
    const el = document.createElement('div'); el.className = 'toast glass-d'; el.textContent = msg; el.setAttribute('role', 'status');
    document.body.appendChild(el); setTimeout(() => el.remove(), 2200);
  }

  document.addEventListener('click', (e) => {
    const b = e.target.closest('[data-act]'); if (!b) return;
    const a = b.dataset.act, t = today();
    if (a === 'close-bg' && e.target !== b) return;
    switch (a) {
      case 'tab': ui.tab = b.dataset.t; ui.step = 0; window.scrollTo({ top: 0 }); break;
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
        const now = new Date();
        t.log.push({ w: ui.sWin, b: ui.withB, from: S.last + 1, to: ui.to, at: pad(now.getHours()) + ':' + pad(now.getMinutes()) });
        if (ui.withB) t.b++;
        S.last = ui.to; ui.sheet = false; ui.win = ui.sWin; save();
        toast(S.last >= TOTAL ? 'أتممتَ الختمة، تقبّل الله منك' : 'حُفظت الجلسة. التالية من الصفحة ' + (S.last + 1));
        break; }
      case 'undo': {
        const l = t.log.pop(); if (!l) return;
        if (l.b) t.b = Math.max(0, t.b - 1);
        if (l.to >= l.from) S.last = l.from - 1;
        save(); toast('حُذفت آخر جلسة'); break; }
      case 'mode': ui.mode = b.dataset.m; ui.step = 0; break;
      case 'next': if (ui.step < 2) ui.step++; else { ui.tab = 'home'; ui.step = 0; } break;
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
    else if (el.dataset.last !== undefined) { const v = Math.round(+el.value); if (v >= 0 && v <= TOTAL) { S.last = v; save(); toast('آخر صفحة الآن ' + v); } render(); }
    else if (el.id === 'file' && el.files[0]) {
      el.files[0].text().then((txt) => { const d = JSON.parse(txt); if (!d || d.v !== 1 || !d.days) throw 0; S = d; save(); toast('استُعيدت بياناتك'); render(); })
        .catch(() => toast('الملف غير صالح'));
    }
  });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape' && ui.sheet) { ui.sheet = false; render(); } });
  // يحدّث الوقت والنافذة الحالية كل دقيقة، ويبدأ يومًا جديدًا عند الفجر
  setInterval(() => { if (!ui.sheet && !document.activeElement.matches('input')) render(); }, 60000);
  document.addEventListener('visibilitychange', () => { if (!document.hidden) render(); });

  S = load(); save();
  render();
  if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});
})();
