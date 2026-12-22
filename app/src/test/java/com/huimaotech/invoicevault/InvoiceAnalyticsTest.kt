package com.huimaotech.invoicevault

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class InvoiceAnalyticsTest {
    private val sampleRows = listOf(
        InvoiceEntity(id = 1, date = "2026-01-15", totalCents = 12000, createdAt = 100, categoryId = Category.FOOD.id),
        InvoiceEntity(id = 2, date = "2025-12-20", totalCents = 50000, createdAt = 200, categoryId = Category.LODGING.id),
        InvoiceEntity(id = 3, date = "2026-01-03", totalCents = 8000, createdAt = 300, categoryId = Category.FOOD.id),
        InvoiceEntity(id = 4, date = "2026-02-10", totalCents = 30000, createdAt = 400, categoryId = Category.TRANSPORT.id),
        InvoiceEntity(id = 5, date = "2026-04-02", totalCents = 150000, createdAt = 500, categoryId = ""),
        InvoiceEntity(id = 6, date = "", totalCents = 2500, createdAt = 600, categoryId = Category.OTHER.id),
    )

    @Test fun filterByTimeHandlesPeriodsCrossYearAndCustomMonth() {
        val janToday = LocalDate.of(2026, 1, 25)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L), InvoiceAnalytics.filterByTime(sampleRows, TimePeriod.ALL, today = janToday).map { it.id })
        assertEquals(listOf(1L, 3L), InvoiceAnalytics.filterByTime(sampleRows, TimePeriod.THIS_MONTH, today = janToday).map { it.id })
        assertEquals(listOf(2L), InvoiceAnalytics.filterByTime(sampleRows, TimePeriod.LAST_MONTH, today = janToday).map { it.id })
        assertEquals(listOf(1L, 3L, 4L), InvoiceAnalytics.filterByTime(sampleRows, TimePeriod.THIS_QUARTER, today = janToday).map { it.id })
        assertEquals(listOf(1L, 3L, 4L, 5L), InvoiceAnalytics.filterByTime(sampleRows, TimePeriod.THIS_YEAR, today = janToday).map { it.id })
        assertEquals(listOf(4L), InvoiceAnalytics.filterByTime(sampleRows, TimePeriod.THIS_YEAR, customMonth = "2026-02", today = janToday).map { it.id })
    }

    @Test fun sortingSupportsAllModesAndKeepsBlankDatesAtEnd() {
        assertEquals(listOf(5L, 4L, 1L, 3L, 2L, 6L), InvoiceAnalytics.sort(sampleRows, InvoiceSort.DATE_DESC).map { it.id })
        assertEquals(listOf(2L, 3L, 1L, 4L, 5L, 6L), InvoiceAnalytics.sort(sampleRows, InvoiceSort.DATE_ASC).map { it.id })
        assertEquals(listOf(5L, 2L, 4L, 1L, 3L, 6L), InvoiceAnalytics.sort(sampleRows, InvoiceSort.AMOUNT_DESC).map { it.id })
        assertEquals(listOf(6L, 3L, 1L, 4L, 2L, 5L), InvoiceAnalytics.sort(sampleRows, InvoiceSort.AMOUNT_ASC).map { it.id })
        assertEquals(listOf(6L, 5L, 4L, 3L, 2L, 1L), InvoiceAnalytics.sort(sampleRows, InvoiceSort.CREATED_DESC).map { it.id })
    }

    @Test fun categoryBreakdownAggregatesSharesAndUncategorized() {
        val stats = InvoiceAnalytics.categoryBreakdown(sampleRows)
        assertEquals(5, stats.size)
        assertNull(stats[0].category)
        assertEquals(150000L, stats[0].totalCents)
        assertEquals(1, stats[0].count)

        val food = stats.first { it.category == Category.FOOD }
        assertEquals(2, food.count)
        assertEquals(20000L, food.totalCents)
        assertEquals(1.0f, stats.sumOf { it.share.toDouble() }.toFloat(), 0.01f)
    }

    @Test fun monthlyTrendSortsChronologicallyAndLimitsMaxMonths() {
        val trend = InvoiceAnalytics.monthlyTrend(sampleRows, maxMonths = 3)
        assertEquals(listOf("2026-01", "2026-02", "2026-04"), trend.map { it.yearMonth })
        assertEquals(listOf("1月", "2月", "4月"), trend.map { it.label })
        assertEquals(20000L, trend[0].totalCents)
        assertEquals(2, trend[0].count)

        val crossYear = InvoiceAnalytics.monthlyTrend(sampleRows, maxMonths = 6)
        assertEquals(listOf("25/12月", "26/1月", "26/2月", "26/4月"), crossYear.map { it.label })
    }

    @Test fun availableMonthsMatchesCategoryAndCompactMoney() {
        assertEquals(listOf("2026-04", "2026-02", "2026-01", "2025-12"), InvoiceAnalytics.availableMonths(sampleRows))
        assertTrue(InvoiceAnalytics.matchesCategory(sampleRows[4], InvoiceAnalytics.UNCATEGORIZED_FILTER))
        assertFalse(InvoiceAnalytics.matchesCategory(sampleRows[0], InvoiceAnalytics.UNCATEGORIZED_FILTER))
        assertTrue(InvoiceAnalytics.matchesCategory(sampleRows[0], Category.FOOD.id))
        assertEquals("¥80", InvoiceAnalytics.compactMoney(8000))
        assertEquals("¥12.5", InvoiceAnalytics.compactMoney(1250))
        assertEquals("¥1.5k", InvoiceAnalytics.compactMoney(150000))
        assertEquals("¥1.2万", InvoiceAnalytics.compactMoney(1200000))
        assertEquals("2026-02", InvoiceAnalytics.timeFilterLabel(TimePeriod.THIS_MONTH, "2026-02"))
        assertEquals("本月", InvoiceAnalytics.timeFilterLabel(TimePeriod.THIS_MONTH, ""))
        assertEquals("时间", InvoiceAnalytics.timeFilterLabel(TimePeriod.ALL, ""))
    }

    @Test fun reimbursementSummaryAndBatchFilteringWork() {
        val rows = listOf(
            InvoiceEntity(id = 1, totalCents = 10000, reimbursementStatus = ReimbursementStatus.UNREIMBURSED.id, reimbursementBatch = "2026-12 杭州出差"),
            InvoiceEntity(id = 2, totalCents = 25000, reimbursementStatus = ReimbursementStatus.REIMBURSED.id, reimbursementBatch = "2026-11 北京会议"),
            InvoiceEntity(id = 3, totalCents = 5000, reimbursementStatus = ReimbursementStatus.PERSONAL.id, reimbursementBatch = ""),
            InvoiceEntity(id = 4, totalCents = 8000, reimbursementStatus = "unknown_legacy", reimbursementBatch = "2026-12 杭州出差"),
        )
        val summary = InvoiceAnalytics.reimbursementSummary(rows)
        assertEquals(2, summary.unreimbursedCount)
        assertEquals(18000L, summary.unreimbursedCents)
        assertEquals(1, summary.reimbursedCount)
        assertEquals(25000L, summary.reimbursedCents)
        assertEquals(1, summary.personalCount)
        assertEquals(5000L, summary.personalCents)

        assertEquals(listOf("2026-12 杭州出差", "2026-11 北京会议"), InvoiceAnalytics.availableBatches(rows))
        assertEquals(listOf(1L, 4L), rows.filter { InvoiceAnalytics.matchesReimbursement(it, "", "2026-12 杭州出差") }.map { it.id })
        assertEquals(listOf(2L), rows.filter { InvoiceAnalytics.matchesReimbursement(it, ReimbursementStatus.REIMBURSED.id, "") }.map { it.id })
        assertEquals("2026-12 杭州出差", InvoiceAnalytics.reimbursementFilterLabel("", "2026-12 杭州出差"))
        assertEquals("已报销", InvoiceAnalytics.reimbursementFilterLabel(ReimbursementStatus.REIMBURSED.id, ""))
        assertEquals("报销", InvoiceAnalytics.reimbursementFilterLabel("", ""))
    }

    @Test fun printPackLayoutComputesSlotsAspectFitPagesAndTitle() {
        val slots = PrintPackLayout.twoUpSlots()
        assertEquals(2, slots.size)
        assertTrue(slots[0].bottom < slots[1].top)
        assertEquals(slots[0].height, slots[1].height, 0.01f)

        val wideFit = PrintPackLayout.fitInside(2000, 1000, BoxRect(0f, 0f, 500f, 400f))
        assertEquals(500f, wideFit.width, 0.01f)
        assertEquals(250f, wideFit.height, 0.01f)
        assertEquals(75f, wideFit.top, 0.01f)

        val tallFit = PrintPackLayout.fitInside(500, 1000, BoxRect(0f, 0f, 500f, 400f))
        assertEquals(200f, tallFit.width, 0.01f)
        assertEquals(400f, tallFit.height, 0.01f)
        assertEquals(150f, tallFit.left, 0.01f)

        assertEquals(0, PrintPackLayout.totalPages(0))
        assertEquals(2, PrintPackLayout.totalPages(1))
        assertEquals(2, PrintPackLayout.totalPages(2))
        assertEquals(3, PrintPackLayout.totalPages(3))
        assertEquals(14, PrintPackLayout.totalPages(23))

        val sameBatch = listOf(
            InvoiceEntity(id = 1, reimbursementBatch = "2026-12 出差"),
            InvoiceEntity(id = 2, reimbursementBatch = "2026-12 出差")
        )
        assertEquals("2026-12 出差 · 报销打印包", PrintPackLayout.resolveTitle(sameBatch))
        assertEquals("报销发票打印包", PrintPackLayout.resolveTitle(sameBatch + InvoiceEntity(id = 3, reimbursementBatch = "另一批次")))
        assertEquals("自定义标题", PrintPackLayout.resolveTitle(sameBatch, " 自定义标题 "))
    }
}
