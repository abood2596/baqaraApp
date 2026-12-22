package app.wird.data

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

    /** في الاختبارات نمنع النت، فلا تنزل الخطوط إلا مما يُوفَّر يدويًا. */
    @Volatile var allowNetwork = true

    private val inFlight = ConcurrentHashMap<Int, Boolean>()

    /** يفتح خط الصفحة، ويحذفه إن كان تالفًا ليُنزَّل من جديد. */
    fun typeface(context: Context, page: Int): android.graphics.Typeface? {
        val f = file(context, page)
        val tf = runCatching { android.graphics.Typeface.createFromFile(f) }.getOrNull()
        if (tf == null) {
            f.delete()
            _have.value = _have.value - page
        }
        return tf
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
        if (f.length() > 1024) {
            if (page !in _have.value) _have.value = _have.value + page
            return@withContext true
        }
        if (!allowNetwork) return@withContext false
        if (inFlight.putIfAbsent(page, true) != null) return@withContext false
        try {
            val tmp = File(f.parentFile, "p$page.part")
            val ok = runCatching { fetch("$BASE/p$page.ttf", tmp) }.getOrDefault(false)
            if (ok && tmp.length() > 1024 && tmp.renameTo(f)) {
                _have.value = _have.value + page
                true
            } else {
                tmp.delete()
                false
            }
        } finally {
            inFlight.remove(page)
        }
    }

    /** ينزّل كل الصفحات الناقصة، أربعًا في وقت واحد، ويكمل من حيث وقف إن انقطع النت. */
    suspend fun downloadAll(context: Context): Boolean = coroutineScope {
        val missing = (1..Mushaf.TOTAL).filter { file(context, it).length() <= 1024 }
        val done = AtomicInteger(Mushaf.TOTAL - missing.size)
        bulk.value = done.get()
        val gate = Semaphore(4)
        val results = missing.map { p ->
            async {
                gate.withPermit {
                    val ok = ensure(context, p)
                    if (ok) bulk.value = done.incrementAndGet()
                    ok
                }
            }
        }.awaitAll()
        bulk.value = null
        results.all { it }
    }

    fun deleteAll(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
        _have.value = emptySet()
    }

    private fun fetch(url: String, to: File): Boolean {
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
                        c.inputStream.use { input -> to.outputStream().use { input.copyTo(it) } }
                        return true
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
