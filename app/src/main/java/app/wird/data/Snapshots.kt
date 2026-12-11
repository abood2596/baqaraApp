package app.wird.data

import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** نسخة محفوظة تلقائيًا على الجهاز. */
data class SnapshotInfo(val name: String, val kind: SnapshotKind, val at: LocalDateTime, val bytes: Long)

enum class SnapshotKind(val prefix: String, val title: String, val keep: Int) {
    DAILY("auto", "نسخة يومية", 7),
    SAFETY("safety", "قبل الاستيراد أو الاستعادة", 3),
}

/**
 * نسخ احتياطية تلقائية داخل مساحة التطبيق الخاصة: نسخة كل يوم (آخر سبعة أيام)،
 * ونسخة قبل كل استيراد أو استعادة حتى يمكن التراجع عن خطأ.
 * الكتابة ذرّية: ملف مؤقت ثم إعادة تسمية، فلا تبقى نسخة نصف مكتوبة إن انقطع التطبيق.
 */
class Snapshots(root: File) {
    private val dir = File(root, "snapshots")
    private val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    fun list(): List<SnapshotInfo> {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") } ?: return emptyList()
        return files.mapNotNull(::info).sortedByDescending { it.at }
    }

    /** يكتب نسخة جديدة ويحذف الأقدم من النوع نفسه فوق الحد. */
    @Synchronized
    fun write(kind: SnapshotKind, json: String, now: LocalDateTime = LocalDateTime.now()): SnapshotInfo {
        dir.mkdirs()
        val name = "${kind.prefix}-${stamp.format(now)}.json"
        val tmp = File(dir, "$name.tmp")
        tmp.outputStream().use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        val target = File(dir, name)
        if (!tmp.renameTo(target)) {
            tmp.delete()
            throw java.io.IOException("تعذّر حفظ النسخة التلقائية")
        }
        prune(kind)
        return info(target)!!
    }

    /** هل كُتبت نسخة يومية في هذا اليوم؟ */
    fun hasDaily(now: LocalDateTime = LocalDateTime.now()): Boolean =
        list().any { it.kind == SnapshotKind.DAILY && it.at.toLocalDate() == now.toLocalDate() }

    fun read(name: String): String {
        // الاسم يأتي من القائمة نفسها، ونرفض أي مسار حتى لا يُقرأ ملف من خارج المجلد
        require(name.matches(Regex("[a-z]+-\\d{8}-\\d{6}\\.json"))) { "اسم نسخة غير صالح" }
        return File(dir, name).readText(Charsets.UTF_8)
    }

    private fun prune(kind: SnapshotKind) {
        list().filter { it.kind == kind }.drop(kind.keep).forEach { File(dir, it.name).delete() }
        // بقايا كتابة لم تكتمل
        dir.listFiles { f -> f.name.endsWith(".tmp") }?.forEach { it.delete() }
    }

    private fun info(f: File): SnapshotInfo? {
        val kind = SnapshotKind.entries.firstOrNull { f.name.startsWith(it.prefix + "-") } ?: return null
        val at = runCatching {
            LocalDateTime.parse(f.name.removePrefix(kind.prefix + "-").removeSuffix(".json"), stamp)
        }.getOrNull() ?: return null
        return SnapshotInfo(f.name, kind, at, f.length())
    }
}
