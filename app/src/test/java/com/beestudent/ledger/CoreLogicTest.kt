package com.beestudent.ledger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {

    @Test
    fun formatMoney_formatsWithCurrencyAndCommas() {
        assertEquals("¥0.00", formatMoney(0.0))
        assertEquals("¥1,234.50", formatMoney(1234.5))
        assertEquals("¥12.34", formatMoney(12.34))
    }

    @Test
    fun classifyMerchant_respectsLearnedRuleFirst() {
        val rules = mapOf("某神秘小店" to "学习办公")
        assertEquals("学习办公", classifyMerchant("某神秘小店", "expense", rules))
    }

    @Test
    fun classifyMerchant_matchesBuiltInKeywords() {
        assertEquals("正餐", classifyMerchant("二食堂麻辣烫", "expense", emptyMap()))
        assertEquals("交通", classifyMerchant("地铁通勤卡", "expense", emptyMap()))
        assertEquals("交通", classifyMerchant("美团单车骑行卡", "expense", emptyMap()))
        assertEquals("交通", classifyMerchant("美团打车快车", "expense", emptyMap()))
    }

    @Test
    fun computeCarryover_calculatesPriorMonthBalances() {
        val items = listOf(
            TransactionItem(id = "1", date = "2026-10-05", type = "income", amount = 2000.0, category = "生活费", note = "", method = "微信支付"),
            TransactionItem(id = "2", date = "2026-10-12", type = "expense", amount = 1200.0, category = "正餐", note = "", method = "微信支付"),
            TransactionItem(id = "3", date = "2026-11-01", type = "expense", amount = 500.0, category = "正餐", note = "", method = "微信支付")
        )
        val carryAll = computeCarryover(items, targetYear = 2026, targetMonthZeroBased = 10, mode = "all")
        assertEquals(800.0, carryAll, 0.001)
    }

    @Test
    fun computeCarryover_returnsZeroWhenDisabled() {
        val items = listOf(
            TransactionItem(id = "1", date = "2026-10-05", type = "income", amount = 2000.0, category = "生活费", note = "", method = "微信支付")
        )
        assertEquals(0.0, computeCarryover(items, 2026, 10, "none"), 0.001)
    }

    @Test
    fun defaultStages_hasPositiveAmountsAndValidDays() {
        val stages = defaultStages()
        assertTrue(stages.isNotEmpty())
        assertTrue(stages.all { it.amount > 0 && it.startDay in 1..31 && it.endDay in 1..31 })
    }

    @Test
    fun buildSampleTransactions_returnsNonEmptyValidEntries() {
        val samples = buildSampleTransactions()
        assertTrue(samples.isNotEmpty())
        assertTrue(samples.all { it.amount > 0 && (it.type == "income" || it.type == "expense") })
    }

    @Test
    fun migrateCategoryName_mapsLegacyNamesAccurately() {
        assertEquals("正餐", migrateCategoryName("食堂餐饮", "", "expense"))
        assertEquals("正餐", migrateCategoryName("外卖", "", "expense"))
        assertEquals("零食饮品", migrateCategoryName("饮品", "", "expense"))
        assertEquals("零食饮品", migrateCategoryName("零食水果", "", "expense"))
        assertEquals("零食饮品", migrateCategoryName("外卖奶茶", "瑞幸生椰拿铁", "expense"))
        assertEquals("正餐", migrateCategoryName("外卖奶茶", "美团黄焖鸡米饭", "expense"))
        assertEquals("交通", migrateCategoryName("交通出行", "", "expense"))
        assertEquals("日用", migrateCategoryName("日用百货", "", "expense"))
        assertEquals("学习", migrateCategoryName("学习资料", "", "expense"))
        assertEquals("娱乐", migrateCategoryName("娱乐社交", "", "expense"))
        assertEquals("服饰美妆", migrateCategoryName("服饰", "", "expense"))
        assertEquals("医疗", migrateCategoryName("医疗健康", "", "expense"))
        assertEquals("住宿水电", migrateCategoryName("住宿水电", "", "expense"))
    }
}
