package app.wird.data

import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.update
import android.content.Context
import app.wird.domain.Mushaf
import app.wird.domain.MushafText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * خطوط صفحات المصحف: 604 خطًّا رسميًّا من مجمع الملك فهد، محفوظة في صفحة إصدارات وِرد على GitHub.
 * تنزل كل صفحة أول مرة تُفتح وتبقى على الجهاز، ويمكن تنزيل المصحف كله دفعة واحدة.
 */
object MushafFonts {
    private const val BASE = "https://github.com/abood2596/baqaraApp/releases/download/mushaf-fonts-v2"
    /** المساحة التقريبية للخطوط كلها على الجهاز. */
    const val TOTAL_MB = 200

    private val _have = MutableStateFlow<Set<Int>>(emptySet())
    /** الصفحات التي خطّها على الجهاز. */
    val have: StateFlow<Set<Int>> = _have

    /** تقدّم تنزيل المصحف كاملًا: عدد الصفحات المنزّلة، أو null إن لم يكن جاريًا. */
    val bulk = MutableStateFlow<Int?>(null)

    /** تقدّم تنزيل كل صفحة جارٍ تنزيلها، من 0 إلى 1. */
    val progress = MutableStateFlow<Map<Int, Float>>(emptyMap())

    /** هل الهاتف متصل بالإنترنت الآن؟ */
    fun online(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }.getOrDefault(true)

    /** في الاختبارات نمنع النت، فلا تنزل الخطوط إلا مما يُوفَّر يدويًا. */
    @Volatile var allowNetwork = true

    private val inFlight = ConcurrentHashMap<Int, Boolean>()

    /** بصمات ملفات الخطوط الرسمية، صفحة صفحة، محفوظة داخل التطبيق. تُستبدل في الاختبارات فقط. */
    @Volatile internal var prints: List<String>? = null

    private fun prints(context: Context): List<String> =
        prints ?: synchronized(this) {
            prints ?: context.assets.open("mushaf/v2.sha256").bufferedReader().use { it.readLines() }.filter { it.isNotBlank() }.also { prints = it }
        }

    /** ما فُحص في هذا التشغيل: الصفحة وبجانبها حجم ملفها ووقته، فلو تغيّر الملف فُحص من جديد. */
    private val checked = ConcurrentHashMap<Int, Pair<Long, Long>>()

    private fun stamp(f: File) = f.length() to f.lastModified()

    private fun genuine(context: Context, page: Int, f: File): Boolean = runCatching {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) } == prints(context)[page - 1]
    }.getOrDefault(false)

    /** هل ملف الصفحة على الجهاز هو الملف الرسمي حرفًا حرفًا؟ */
    fun verified(context: Context, page: Int): Boolean {
        val f = file(context, page)
        if (!f.exists()) return false
        val now = stamp(f)
        if (checked[page] == now) return true
        if (!genuine(context, page, f)) return false
        checked[page] = now
        return true
    }

    private fun drop(context: Context, page: Int) {
        file(context, page).delete()
        checked.remove(page)
        _have.update { it - page }
    }

    /**
     * يفتح خط الصفحة بعد التأكد من بصمته. غير المطابق يُحذف ليُنزَّل من جديد.
     * لا يعيد خط النظام أبدًا: أندرويد يعيده بلا خطأ حين يتلف الملف، فتظهر مكان الآيات حروف لا علاقة لها بها.
     */
    fun typeface(context: Context, page: Int): android.graphics.Typeface? {
        if (!verified(context, page)) {
            drop(context, page)
            return null
        }
        return runCatching { android.graphics.Typeface.createFromFile(file(context, page)) }.getOrNull()
            ?.takeIf { it != android.graphics.Typeface.DEFAULT }
    }

    @Volatile private var text: MushafText? = null

    fun dir(context: Context): File = File(context.filesDir, "mushaf/v2").apply { mkdirs() }

    fun file(context: Context, page: Int): File = File(dir(context), "p$page.ttf")

    fun scan(context: Context) {
        _have.value = (1..Mushaf.TOTAL).filter { file(context, it).length() > 1024 }.toSet()
    }

    /** نص الصفحات من الأصول، يُقرأ مرة واحدة. */
    fun text(context: Context): MushafText =
        text ?: synchronized(this) {
            text ?: MushafText(context.assets.open("mushaf/v2.txt").bufferedReader().use { it.readText() }).also { text = it }
        }

    /** ينزّل خط صفحة إن لم يكن موجودًا. يعيد true إن صار موجودًا. */
    suspend fun ensure(context: Context, page: Int): Boolean = withContext(Dispatchers.IO) {
        if (page !in 1..Mushaf.TOTAL) return@withContext false
        val f = file(context, page)
        if (verified(context, page)) {
            if (page !in _have.value) _have.update { it + page }
            return@withContext true
        }
        if (!allowNetwork) return@withContext false
        if (inFlight.putIfAbsent(page, true) != null) return@withContext false
        try {
            // ملف تالف من قبل: يُحذف وينزل مكانه السليم
            if (f.exists()) drop(context, page)
            val tmp = File(f.parentFile, "p$page.part")
            val ok = runCatching {
                fetch("$BASE/p$page.ttf", tmp) { f -> progress.update { it + (page to f) } }
            }.getOrDefault(false)
            if (ok && genuine(context, page, tmp) && tmp.renameTo(f)) {
                checked[page] = stamp(f)
                _have.update { it + page }
                true
            } else {
                tmp.delete()
                false
            }
        } finally {
            inFlight.remove(page)
            progress.update { it - page }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    /** نتيجة آخر تنزيل كامل: تمّ أو وقف قبل آخره، وnull قبلها. */
    val bulkDone = MutableStateFlow<Boolean?>(null)

    /** يبدأ تنزيل المصحف كاملًا، ويكمل ولو أُغلقت النافذة أو القارئ ما دام وِرد مفتوحًا. */
    fun startAll(context: Context) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        bulkDone.value = null
        job = scope.launch { bulkDone.value = downloadAll(app) }
    }

    fun stopAll() {
        job?.cancel()
        job = null
    }

    /** ينزّل كل الصفحات الناقصة، أربعًا في وقت واحد، ويكمل من حيث وقف إن انقطع النت. */
    suspend fun downloadAll(context: Context): Boolean = coroutineScope {
        val gate = Semaphore(4)
        try {
            bulk.value = _have.value.size
            val missing = withContext(Dispatchers.IO) { (1..Mushaf.TOTAL).filterNot { verified(context, it) } }
            val done = AtomicInteger(Mushaf.TOTAL - missing.size)
            bulk.value = done.get()
            val results = missing.map { p ->
                async {
                    gate.withPermit {
                        val ok = ensure(context, p)
                        if (ok) bulk.value = done.incrementAndGet()
                        ok
                    }
                }
            }.awaitAll()
            // صفحة كانت تنزل من القارئ في اللحظة نفسها ليست فشلًا
            results.all { it } || missing.all { file(context, it).length() > 1024 || it in inFlight.keys }
        } finally {
            // عند الإيقاف المؤقت أو الانتهاء
            bulk.value = null
        }
    }

    /** يفحص كل الصفحات على الجهاز، ويحذف التالف منها ليُنزَّل من جديد. يعيد عدد ما حُذف. */
    suspend fun repair(context: Context): Int = withContext(Dispatchers.IO) {
        scan(context)
        val bad = _have.value.filterNot { verified(context, it) }
        bad.forEach { drop(context, it) }
        bad.size
    }

    /** الحجم التقريبي لصفحة واحدة بالميغا. */
    const val PAGE_MB = 0.33

    fun deleteAll(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
        checked.clear()
        _have.value = emptySet()
    }

    private fun fetch(url: String, to: File, onProgress: (Float) -> Unit = {}): Boolean {
        var u = URL(url)
        repeat(5) {
            val c = u.openConnection() as HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.instanceFollowRedirects = false
            try {
                when (c.responseCode) {
                    in 300..399 -> {
                        val next = c.getHeaderField("Location") ?: return false
                        u = URL(u, next)
                    }
                    200 -> {
                        val total = c.contentLengthLong.takeIf { it > 0 }
                        c.inputStream.use { input ->
                            to.outputStream().use { out ->
                                val buf = ByteArray(16 * 1024)
                                var got = 0L
                                while (true) {
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    out.write(buf, 0, n)
                                    got += n
                                    if (total != null) onProgress((got.toFloat() / total).coerceIn(0f, 1f))
                                }
                            }
                        }
                        // نت ضعيف قد يقطع الملف قبل آخره بلا خطأ، فلا نحفظ خطًّا ناقصًا
                        return total == null || to.length() == total
                    }
                    else -> return false
                }
            } finally {
                c.disconnect()
            }
        }
        return false
    }
}
