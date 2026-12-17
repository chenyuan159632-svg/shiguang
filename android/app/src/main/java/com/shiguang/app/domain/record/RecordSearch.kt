package com.shiguang.app.domain.record

/**
 * 一条命中的记录：[excerpt] 是命中处前后的一段文字（过长时两端用「…」），
 * [highlights] 是摘录里每个关键字出现的位置（起点含、终点不含），供界面加亮。
 */
data class SearchHit(val record: Record, val excerpt: String, val highlights: List<IntRange>)

/**
 * 全文搜索：在本机全部记录里找关键字，不联网、不建索引（个人记录量很小，逐条比对足够快）。
 * 输入按空白拆成多个关键字，一条记录要包含全部关键字才算命中；不区分大小写。
 * [displayName] 是预设心情 / 分类在当前界面语言里的名字（英文界面里「开心」显示为 Happy），也一并参与搜索。
 */
object RecordSearch {
    /** 摘录在命中处前后各保留的字数。 */
    private const val CONTEXT = 18

    fun search(
        records: List<Record>,
        query: String,
        kind: RecordKind? = null,
        displayName: (String) -> String = { it },
    ): List<SearchHit> {
        val terms = terms(query)
        if (terms.isEmpty()) return emptyList()
        return records
            .asSequence()
            .filter { kind == null || it.kind == kind }
            .mapNotNull { hit(it, terms, displayName) }
            .sortedWith(compareByDescending<SearchHit> { it.record.meta.day }.thenByDescending { it.record.meta.createdAt })
            .toList()
    }

    fun terms(query: String): List<String> = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.distinct()

    /** 一条记录里可被搜索的文字，按展示的先后：主体在前，出处、感悟、分类等在后。 */
    fun fieldsOf(record: Record, displayName: (String) -> String = { it }): List<String> {
        fun named(name: String?) = name?.let { listOf(it, displayName(it)).distinct() }.orEmpty()
        return when (record) {
            is PlanRecord -> listOf(record.text)
            is SparkRecord -> listOf(record.text) + named(record.category)
            is QuoteRecord -> listOfNotNull(record.text, record.source, record.reflection) + named(record.category)
            is MoodRecord -> named(record.mood) + record.note
            is EssayRecord -> listOfNotNull(record.title, record.body)
        }.filter { it.isNotBlank() }
    }

    private fun hit(record: Record, terms: List<String>, displayName: (String) -> String): SearchHit? {
        val fields = fieldsOf(record, displayName)
        val all = fields.joinToString("\n")
        if (terms.any { !all.contains(it, ignoreCase = true) }) return null
        // 摘录取第一个关键字最早出现的那一栏
        val field = fields.first { it.contains(terms.first(), ignoreCase = true) }
        return excerpt(field.replace('\n', ' '), terms)
            .let { (text, ranges) -> SearchHit(record, text, ranges) }
    }

    private fun excerpt(text: String, terms: List<String>): Pair<String, List<IntRange>> {
        val at = text.indexOf(terms.first(), ignoreCase = true)
        val start = (at - CONTEXT).coerceAtLeast(0)
        val end = (at + terms.first().length + CONTEXT * 2).coerceAtMost(text.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < text.length) "…" else ""
        val shown = prefix + text.substring(start, end) + suffix
        return shown to highlights(shown, terms)
    }

    /** 摘录里所有关键字的出现位置，按起点排序，重叠的合并。 */
    fun highlights(text: String, terms: List<String>): List<IntRange> {
        val ranges = terms.flatMap { term ->
            generateSequence(text.indexOf(term, ignoreCase = true)) { prev ->
                text.indexOf(term, prev + term.length, ignoreCase = true).takeIf { it >= 0 }
            }.takeWhile { it >= 0 }.map { it until it + term.length }.toList()
        }.sortedBy { it.first }
        return ranges.fold(mutableListOf()) { merged, r ->
            val last = merged.lastOrNull()
            if (last != null && r.first <= last.last + 1) merged[merged.size - 1] = last.first..maxOf(last.last, r.last)
            else merged += r
            merged
        }
    }
}
