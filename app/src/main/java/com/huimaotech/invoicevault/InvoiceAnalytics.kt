package com.huimaotech.invoicevault

import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

enum class TimePeriod(val label: String) {
    ALL("全部"),
    THIS_MONTH("本月"),
    LAST_MONTH("上月"),
    THIS_QUARTER("本季度"),
    THIS_YEAR("本年")
}

enum class InvoiceSort(val label: String) {
    DATE_DESC("开票日期 ↓"),
    DATE_ASC("开票日期 ↑"),
    AMOUNT_DESC("金额从高到低"),
    AMOUNT_ASC("金额从低到高"),
    CREATED_DESC("最近导入")
}

data class CategoryStat(
    val category: Category?,
    val count: Int,
    val totalCents: Long,
    val share: Float
)

data class MonthStat(
    val yearMonth: String,
    val label: String,
    val count: Int,
    val totalCents: Long
)

object InvoiceAnalytics {
    private val ISO_DATE = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")

    fun parseDate(raw: String): LocalDate? {
        val m = ISO_DATE.matchEntire(raw.trim()) ?: return null
        return runCatching {
            LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }.getOrNull()
    }

    fun yearMonthKey(raw: String): String? = parseDate(raw)?.let { "%04d-%02d".format(Locale.US, it.year, it.monthValue) }

    fun filterByTime(
        rows: List<InvoiceEntity>,
        period: TimePeriod,
        customMonth: String = "",
        today: LocalDate = LocalDate.now()
    ): List<InvoiceEntity> {
        val month = customMonth.trim()
        if (month.isNotEmpty()) {
            return rows.filter { yearMonthKey(it.date) == month }
        }
        if (period == TimePeriod.ALL) return rows
        return rows.filter { row ->
            val d = parseDate(row.date) ?: return@filter false
            when (period) {
                TimePeriod.ALL -> true
                TimePeriod.THIS_MONTH -> d.year == today.year && d.monthValue == today.monthValue
                TimePeriod.LAST_MONTH -> {
                    val last = YearMonth.from(today).minusMonths(1)
                    d.year == last.year && d.monthValue == last.monthValue
                }
                TimePeriod.THIS_QUARTER -> {
                    val qToday = (today.monthValue - 1) / 3
                    val qDate = (d.monthValue - 1) / 3
                    d.year == today.year && qDate == qToday
                }
                TimePeriod.THIS_YEAR -> d.year == today.year
            }
        }
    }

    fun sort(rows: List<InvoiceEntity>, sort: InvoiceSort): List<InvoiceEntity> = when (sort) {
        InvoiceSort.DATE_DESC -> rows.sortedWith(
            compareBy<InvoiceEntity> { parseDate(it.date) == null }
                .thenByDescending { parseDate(it.date) }
                .thenByDescending { it.createdAt }
                .thenByDescending { it.id }
        )
        InvoiceSort.DATE_ASC -> rows.sortedWith(
            compareBy<InvoiceEntity> { parseDate(it.date) == null }
                .thenBy { parseDate(it.date) }
                .thenByDescending { it.createdAt }
                .thenByDescending { it.id }
        )
        InvoiceSort.AMOUNT_DESC -> rows.sortedWith(
            compareByDescending<InvoiceEntity> { it.totalCents }
                .thenByDescending { parseDate(it.date) ?: LocalDate.MIN }
                .thenByDescending { it.createdAt }
                .thenByDescending { it.id }
        )
        InvoiceSort.AMOUNT_ASC -> rows.sortedWith(
            compareBy<InvoiceEntity> { it.totalCents }
                .thenByDescending { parseDate(it.date) ?: LocalDate.MIN }
                .thenByDescending { it.createdAt }
                .thenByDescending { it.id }
        )
        InvoiceSort.CREATED_DESC -> rows.sortedWith(
            compareByDescending<InvoiceEntity> { it.createdAt }
                .thenByDescending { it.id }
        )
    }

    fun availableMonths(rows: List<InvoiceEntity>): List<String> =
        rows.mapNotNull { yearMonthKey(it.date) }.distinct().sortedDescending()

    fun categoryBreakdown(rows: List<InvoiceEntity>): List<CategoryStat> {
        if (rows.isEmpty()) return emptyList()
        val grandTotal = rows.sumOf { it.totalCents.coerceAtLeast(0L) }
        return rows
            .groupBy { Category.fromId(it.categoryId) }
            .entries
            .map { (cat, items) ->
                val sum = items.sumOf { it.totalCents }
                val share = if (grandTotal > 0L) (sum.coerceAtLeast(0L).toFloat() / grandTotal.toFloat()).coerceIn(0f, 1f) else 0f
                CategoryStat(cat, items.size, sum, share)
            }
            .sortedWith(compareByDescending<CategoryStat> { it.totalCents }.thenByDescending { it.count })
    }

    fun monthlyTrend(rows: List<InvoiceEntity>, maxMonths: Int = 6): List<MonthStat> {
        if (rows.isEmpty() || maxMonths <= 0) return emptyList()
        val grouped = rows.mapNotNull { row -> yearMonthKey(row.date)?.let { it to row } }
            .groupBy({ it.first }, { it.second })
        val recentKeys = grouped.keys.sortedDescending().take(maxMonths).sorted()
        val multiYear = recentKeys.map { it.substring(0, 4) }.distinct().size > 1
        return recentKeys.map { ym ->
            val items = grouped.getValue(ym)
            val monthNum = ym.substring(5, 7).toInt()
            val label = if (multiYear) "${ym.substring(2, 4)}/${monthNum}月" else "${monthNum}月"
            MonthStat(ym, label, items.size, items.sumOf { it.totalCents })
        }
    }

    fun compactMoney(cents: Long): String {
        val yuan = cents / 100.0
        val absYuan = kotlin.math.abs(yuan)
        return when {
            absYuan >= 10_000.0 -> "¥%.1f万".format(Locale.US, yuan / 10_000.0)
            absYuan >= 1_000.0 -> "¥%.1fk".format(Locale.US, yuan / 1_000.0)
            absYuan == kotlin.math.floor(absYuan) -> "¥%.0f".format(Locale.US, yuan)
            else -> "¥%.1f".format(Locale.US, yuan)
        }
    }

    const val UNCATEGORIZED_FILTER = "__uncategorized__"

    fun matchesCategory(v: InvoiceEntity, categoryFilter: String): Boolean = when {
        categoryFilter.isBlank() -> true
        categoryFilter == UNCATEGORIZED_FILTER -> Category.fromId(v.categoryId) == null
        else -> v.categoryId == categoryFilter
    }

    fun availableBatches(rows: List<InvoiceEntity>): List<String> =
        rows.map { it.reimbursementBatch.trim() }.filter { it.isNotEmpty() }.distinct().sortedDescending()

    fun matchesReimbursement(v: InvoiceEntity, statusFilter: String, batchFilter: String): Boolean {
        val statusOk = statusFilter.isBlank() || ReimbursementStatus.fromId(v.reimbursementStatus).id == statusFilter
        val batchOk = batchFilter.isBlank() || v.reimbursementBatch.trim() == batchFilter.trim()
        return statusOk && batchOk
    }

    fun reimbursementFilterLabel(statusFilter: String, batchFilter: String): String = when {
        batchFilter.isNotBlank() -> batchFilter.trim()
        statusFilter.isNotBlank() -> ReimbursementStatus.fromId(statusFilter).label
        else -> "报销"
    }

    fun reimbursementSummary(rows: List<InvoiceEntity>): ReimbursementSummary {
        var unreimbursedCount = 0; var unreimbursedCents = 0L
        var reimbursedCount = 0; var reimbursedCents = 0L
        var personalCount = 0; var personalCents = 0L
        rows.forEach { row ->
            when (ReimbursementStatus.fromId(row.reimbursementStatus)) {
                ReimbursementStatus.UNREIMBURSED -> { unreimbursedCount++; unreimbursedCents += row.totalCents }
                ReimbursementStatus.REIMBURSED -> { reimbursedCount++; reimbursedCents += row.totalCents }
                ReimbursementStatus.PERSONAL -> { personalCount++; personalCents += row.totalCents }
            }
        }
        return ReimbursementSummary(unreimbursedCount, unreimbursedCents, reimbursedCount, reimbursedCents, personalCount, personalCents)
    }

    fun timeFilterLabel(period: TimePeriod, customMonth: String): String =
        if (customMonth.isNotBlank()) customMonth else if (period == TimePeriod.ALL) "时间" else period.label
}

data class ReimbursementSummary(
    val unreimbursedCount: Int,
    val unreimbursedCents: Long,
    val reimbursedCount: Int,
    val reimbursedCents: Long,
    val personalCount: Int,
    val personalCents: Long
)
