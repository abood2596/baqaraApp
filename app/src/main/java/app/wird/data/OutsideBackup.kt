package app.wird.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import app.wird.domain.Fmt
import java.time.LocalDate

/**
 * نسخة كل يوم في مجلد يختاره صاحبها خارج التطبيق (التنزيلات أو بطاقة الذاكرة مثلًا)،
 * فتبقى ولو حُذف وِرد أو أُعيد ضبط الهاتف. سبعة ملفات تدور على أيام الأسبوع، ولا يُقرأ من المجلد غيرها.
 */
object OutsideBackup {
    private const val FILE = "wird_backup"
    private const val TREE = "tree"
    private const val LAST = "last"
    private const val BAD = "bad"
    private const val MIME = "application/json"

    fun folder(c: Context): Uri? = prefs(c).getString(TREE, null)?.let(Uri::parse)

    /** آخر يوم كُتبت فيه نسخة، أو null. */
    fun last(c: Context): LocalDate? = prefs(c).getString(LAST, null)?.let(Fmt::parseKey)

    /** فشلت آخر محاولة: المجلد حُذف أو سُحب الإذن. */
    fun failed(c: Context): Boolean = prefs(c).getBoolean(BAD, false)

    fun due(c: Context, today: LocalDate = LocalDate.now()): Boolean = folder(c) != null && last(c) != today

    /** اسم المجلد كما يعرفه صاحبه. */
    fun name(c: Context): String? = folder(c)?.let { u ->
        runCatching { DocumentsContract.getTreeDocumentId(u).substringAfterLast(':').substringAfterLast('/') }.getOrNull()?.ifBlank { "الذاكرة" }
    }

    fun choose(c: Context, tree: Uri) {
        c.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        folder(c)?.takeIf { it != tree }?.let { release(c, it) }
        prefs(c).edit().putString(TREE, tree.toString()).remove(LAST).putBoolean(BAD, false).apply()
    }

    fun stop(c: Context) {
        folder(c)?.let { release(c, it) }
        prefs(c).edit().clear().apply()
    }

    fun fileName(d: LocalDate): String = "wird-${d.dayOfWeek.value}.json"

    /** يكتب نسخة اليوم فوق نسخة اليوم نفسه من الأسبوع الماضي. يعيد: هل كُتبت. */
    fun write(c: Context, json: String, today: LocalDate = LocalDate.now()): Boolean {
        val tree = folder(c) ?: return false
        val ok = runCatching {
            val name = fileName(today)
            val root = DocumentsContract.getTreeDocumentId(tree)
            val doc = find(c, tree, root, name)
                ?: DocumentsContract.createDocument(c.contentResolver, DocumentsContract.buildDocumentUriUsingTree(tree, root), MIME, name)
                ?: error("no file")
            val bytes = json.toByteArray(Charsets.UTF_8)
            c.contentResolver.openOutputStream(doc, "wt")!!.use { it.write(bytes) }
            // نقرأ ما كُتب: نسخة ناقصة أسوأ من لا نسخة
            val size = c.contentResolver.openInputStream(doc)!!.use { it.readBytes().size }
            check(size == bytes.size)
        }.isSuccess
        prefs(c).edit().putBoolean(BAD, !ok).apply { if (ok) putString(LAST, Fmt.key(today)) }.apply()
        return ok
    }

    private fun find(c: Context, tree: Uri, root: String, name: String): Uri? {
        val cols = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        c.contentResolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, root), cols, null, null, null)?.use { q ->
            while (q.moveToNext()) if (q.getString(1) == name) return DocumentsContract.buildDocumentUriUsingTree(tree, q.getString(0))
        }
        return null
    }

    private fun release(c: Context, u: Uri) {
        runCatching { c.contentResolver.releasePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
