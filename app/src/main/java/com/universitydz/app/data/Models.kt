package com.universitydz.app.data

import androidx.annotation.StringRes
import com.universitydz.app.R
import java.text.Normalizer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val AppJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

/** One PDF, as written to data/catalog.json by scripts/hunter.py. */
@Serializable
data class PdfItem(
    val id: String,
    val domain: String,
    val level: String,
    val semester: String,
    val module: String,
    @SerialName("module_ar") val moduleAr: String? = null,
    val category: String,
    val title: String,
    val university: String? = null,
    val year: String? = null,
    val pages: Int = 0,
    val size: Long = 0,
    val sha256: String,
    val url: String,
) {
    fun moduleName(arabic: Boolean): String = moduleAr?.takeIf { arabic } ?: module
}

@Serializable
data class Catalog(
    @SerialName("updated_at") val updatedAt: String? = null,
    val items: List<PdfItem> = emptyList(),
)

enum class Domain(val code: String, @StringRes val label: Int, val hue: Float) {
    ST("ST", R.string.domain_ST, 24f),
    SM("SM", R.string.domain_SM, 268f),
    MI("MI", R.string.domain_MI, 214f),
    SNV("SNV", R.string.domain_SNV, 130f),
    STU("STU", R.string.domain_STU, 44f),
    SEGC("SEGC", R.string.domain_SEGC, 178f),
    DROIT("Droit", R.string.domain_Droit, 350f),
    LL("LL", R.string.domain_LL, 318f),
    SHS("SHS", R.string.domain_SHS, 238f),
    ;

    companion object {
        fun of(code: String): Domain? = entries.find { it.code == code }
    }
}

enum class Level(val code: String, val semesters: List<Semester>) {
    L1("L1", listOf(Semester("S1", 1), Semester("S2", 2))),
    L2("L2", listOf(Semester("S3", 3), Semester("S4", 4))),
    L3("L3", listOf(Semester("S5", 5), Semester("S6", 6))),
    M1("M1", listOf(Semester("M1S1", 1), Semester("M1S2", 2))),
    M2("M2", listOf(Semester("M2S1", 3), Semester("M2S2", 4))),
}

/** [code] is the value used in the catalog, [number] the one students see. */
data class Semester(val code: String, val number: Int)

/** Groups shown in a module. Exam papers and their corrections belong together. */
enum class Category(@StringRes val label: Int, val values: Set<String>) {
    COURS(R.string.cat_cours, setOf("Cours")),
    TD(R.string.cat_td, setOf("TD")),
    TP(R.string.cat_tp, setOf("TP")),
    EXAMS(R.string.cat_exams, setOf("Examens", "Corrigés")),
    SUMMARIES(R.string.cat_summaries, setOf("Résumés")),
    THESES(R.string.cat_theses, setOf("Mémoires")),
    ;

    companion object {
        fun of(item: PdfItem): Category = entries.find { item.category in it.values } ?: COURS
    }
}

@StringRes
fun PdfItem.badge(): Int = when (category) {
    "Examens" -> R.string.cat_exam
    "Corrigés" -> R.string.cat_solution
    else -> Category.of(this).label
}

private val combiningMarks = Regex("\\p{Mn}+")
private val separators = Regex("[^\\p{L}\\p{N}]+")

/** Makes "Algèbre" match "algebre", and "الإحصاء" match "الاحصاء". */
fun foldForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(combiningMarks, "")
        .lowercase()
        .replace('ة', 'ه')
        .replace('ى', 'ي')
        .replace(separators, " ")
        .trim()

class SearchIndex(items: List<PdfItem>) {
    private val entries = items.map { item ->
        item to foldForSearch(
            listOfNotNull(
                item.title, item.module, item.moduleAr, item.category, item.domain,
                item.level, item.semester, item.university, item.year,
            ).joinToString(" "),
        )
    }

    fun search(query: String, limit: Int = 100): List<PdfItem> {
        val words = foldForSearch(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return entries.asSequence()
            .filter { (_, text) -> words.all { it in text } }
            .map { (item, _) -> item }
            .take(limit)
            .toList()
    }
}
