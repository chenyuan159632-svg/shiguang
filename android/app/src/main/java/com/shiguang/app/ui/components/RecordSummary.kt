package com.shiguang.app.ui.components

import androidx.annotation.StringRes
import com.shiguang.app.R
import com.shiguang.app.domain.record.Attachments
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.MoodRecord
import com.shiguang.app.domain.record.PlanRecord
import com.shiguang.app.domain.record.QuoteRecord
import com.shiguang.app.domain.record.Record
import com.shiguang.app.domain.record.RecordKind
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.ui.navigation.Destination

/** 总览里一条记录的一行摘要。 */
fun summaryOf(record: Record): String = when (record) {
    is PlanRecord -> record.text
    is SparkRecord -> record.text
    is QuoteRecord -> record.source?.let { "${record.text} —— $it" } ?: record.text
    is MoodRecord -> if (record.note.isBlank()) presetLabel(record.mood) else "${presetLabel(record.mood)} · ${record.note}"
    is EssayRecord -> record.title?.takeIf { it.isNotBlank() }
        ?: record.body.takeIf { it.isNotBlank() }
        ?: record.attachments.count(Attachments::isImage).let { photos -> attachmentsText(photos, record.attachments.size - photos) }
}

@StringRes
fun RecordKind.label(): Int = when (this) {
    RecordKind.Plan -> R.string.kind_plan
    RecordKind.Spark -> R.string.kind_spark
    RecordKind.Quote -> R.string.kind_quote
    RecordKind.Mood -> R.string.kind_mood
    RecordKind.Essay -> R.string.kind_essay
}

fun RecordKind.destination(): Destination = when (this) {
    RecordKind.Plan -> Destination.Plan
    RecordKind.Spark -> Destination.Spark
    RecordKind.Quote -> Destination.Quote
    RecordKind.Mood -> Destination.Mood
    RecordKind.Essay -> Destination.Essay
}
