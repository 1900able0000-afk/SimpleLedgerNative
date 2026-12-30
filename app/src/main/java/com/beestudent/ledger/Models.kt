package com.beestudent.ledger

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.UUID

data class TransactionItem(
    val id: String = UUID.randomUUID().toString().take(12),
    val type: String = "expense", // "expense" | "income"
    val amount: Double = 0.0,
    val category: String = "正餐",
    val date: String = "", // yyyy-MM-dd
    val method: String = "微信支付",
    val note: String = "",
    val offsetTargetId: String = ""
)

data class BudgetStage(
    val id: String = UUID.randomUUID().toString().take(8),
    val label: String = "前半月",
    val startDay: Int = 1,
    val endDay: Int = 15,
    val amount: Double = 1000.0
)

data class CustomCategory(
    val id: String = UUID.randomUUID().toString().take(8),
    val type: String = "expense",
    val name: String = "",
    val iconKey: String = "restaurant",
    val colorHex: String = "#5A8569",
    val customIconStrokes: String = ""
)

data class LedgerState(
    val transactions: List<TransactionItem> = emptyList(),
    val budget: Double = 2000.0,
    val budgetMode: String = "monthly", // "monthly" | "staged"
    val budgetStages: List<BudgetStage> = defaultStages(),
    val carryoverMode: String = "none", // "none" | "positive" | "all"
    val themeMode: String = "system", // "system" | "light" | "dark"
    val themeColor: String = "teal",
    val customCategories: List<CustomCategory> = emptyList(),
    val learnedRules: Map<String, String> = emptyMap(),
    val ocrMerchantAliases: Map<String, String> = emptyMap(),
    val isSample: Boolean = false,
    val welcomed: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 22,
    val reminderMinute: Int = 0
)

fun defaultStages(): List<BudgetStage> = listOf(
    BudgetStage(id = "st1", label = "前半月", startDay = 1, endDay = 15, amount = 1000.0),
    BudgetStage(id = "st2", label = "后半月", startDay = 16, endDay = 31, amount = 1000.0)
)

data class CategoryMeta(
    val name: String,
    val iconKey: String,
    val color: Color,
    val colorHex: String,
    val customIconStrokes: String = ""
)

val EXPENSE_CATEGORIES = listOf(
    CategoryMeta("正餐", "restaurant", Color(0xFFE06C5A), "#E06C5A"),
    CategoryMeta("零食饮品", "coffee", Color(0xFFE5A048), "#E5A048"),
    CategoryMeta("社交人情", "gift", Color(0xFFD9788F), "#D9788F"),
    CategoryMeta("服饰美妆", "shirt", Color(0xFFB47BA8), "#B47BA8"),
    CategoryMeta("交通", "bus", Color(0xFF5B88C9), "#5B88C9"),
    CategoryMeta("学习", "book", Color(0xFF6C72C4), "#6C72C4"),
    CategoryMeta("娱乐", "game", Color(0xFF8E73C7), "#8E73C7"),
    CategoryMeta("日用", "bag", Color(0xFF58A095), "#58A095"),
    CategoryMeta("通讯订阅", "phone", Color(0xFF4E99B5), "#4E99B5"),
    CategoryMeta("住宿水电", "home", Color(0xFF8A9668), "#8A9668"),
    CategoryMeta("医疗", "health", Color(0xFF5C9E7A), "#5C9E7A"),
    CategoryMeta("其他支出", "more", Color(0xFF8B93A0), "#8B93A0")
)

val INCOME_CATEGORIES = listOf(
    CategoryMeta("生活费", "wallet", Color(0xFF548C72), "#548C72"),
    CategoryMeta("兼职收入", "work", Color(0xFF4E82A8), "#4E82A8"),
    CategoryMeta("奖学金", "award", Color(0xFFC4914A), "#C4914A"),
    CategoryMeta("红包转账", "gift", Color(0xFFC46C7B), "#C46C7B"),
    CategoryMeta("其他收入", "more", Color(0xFF7A8694), "#7A8694")
)

val PAYMENT_METHODS = listOf("微信支付", "支付宝", "校园卡", "银行卡", "现金")

fun resolveIcon(key: String): ImageVector = when (key) {
    "restaurant", "utensils" -> Icons.Outlined.Restaurant
    "takeout" -> Icons.Outlined.DeliveryDining
    "coffee", "cup-soda" -> Icons.Outlined.LocalCafe
    "snack" -> Icons.Outlined.Icecream
    "apple", "shopping-basket" -> Icons.Outlined.Icecream
    "cake" -> Icons.Outlined.Cake
    "bar" -> Icons.Outlined.LocalBar
    "spa" -> Icons.Outlined.Spa
    "flight" -> Icons.Outlined.Flight
    "hotel" -> Icons.Outlined.Hotel
    "music" -> Icons.Outlined.MusicNote
    "camera" -> Icons.Outlined.CameraAlt
    "bus" -> Icons.Outlined.DirectionsBus
    "train", "train-front" -> Icons.Outlined.Train
    "car" -> Icons.Outlined.DirectionsCar
    "bike" -> Icons.Outlined.PedalBike
    "book", "book-open" -> Icons.Outlined.MenuBook
    "printer" -> Icons.Outlined.Print
    "package" -> Icons.Outlined.Inventory2
    "bag", "shopping-bag" -> Icons.Outlined.ShoppingBag
    "cart", "shopping-cart" -> Icons.Outlined.ShoppingCart
    "game", "gamepad-2" -> Icons.Outlined.SportsEsports
    "film" -> Icons.Outlined.Movie
    "shirt" -> Icons.Outlined.Checkroom
    "health", "heart-pulse" -> Icons.Outlined.MedicalServices
    "bolt", "zap" -> Icons.Outlined.Bolt
    "water", "droplets" -> Icons.Outlined.WaterDrop
    "phone", "smartphone" -> Icons.Outlined.Smartphone
    "fitness", "dumbbell" -> Icons.Outlined.FitnessCenter
    "wallet" -> Icons.Outlined.AccountBalanceWallet
    "work", "briefcase" -> Icons.Outlined.WorkOutline
    "award" -> Icons.Outlined.WorkspacePremium
    "gift" -> Icons.Outlined.CardGiftcard
    "pets", "cat" -> Icons.Outlined.Pets
    "home" -> Icons.Outlined.Home
    else -> Icons.Outlined.MoreHoriz
}

val CURATED_CUSTOM_ICONS = listOf(
    "cake", "bar", "water", "spa", "cart", "package",
    "printer", "phone", "train", "car", "bike", "flight",
    "hotel", "film", "music", "camera", "fitness", "pets"
)

val MORANDI_COLOR_CHOICES = listOf(
    "#5A8569", "#5A80B8", "#C97580", "#C98A54",
    "#8E7DB8", "#5C9B95", "#C47E96", "#7A8694"
)

fun parseHexColor(hex: String, fallback: Color = Color(0xFF7A8694)): Color {
    return try {
        val clean = hex.removePrefix("#")
        val value = clean.toLong(16)
        Color(0xFF000000L or value)
    } catch (_: Exception) {
        fallback
    }
}

fun getAllCategories(state: LedgerState, type: String): List<CategoryMeta> {
    val builtins = if (type == "income") INCOME_CATEGORIES else EXPENSE_CATEGORIES
    val builtinNames = builtins.map { it.name }.toSet()
    val custom = state.customCategories
        .filter { it.type == type && it.name.isNotBlank() && it.name !in builtinNames }
        .distinctBy { it.name }
        .map { CategoryMeta(it.name, it.iconKey, parseHexColor(it.colorHex), it.colorHex, it.customIconStrokes) }
    return builtins.dropLast(1) + custom + builtins.last()
}

fun getCatMeta(state: LedgerState, name: String, type: String): CategoryMeta {
    val all = getAllCategories(state, type)
    return all.firstOrNull { it.name == name } ?: all.last()
}

private val DRINK_OR_SNACK_HINT_KEYWORDS = listOf(
    "瑞幸", "星巴克", "奶茶", "喜茶", "蜜雪", "茶百道", "霸王茶姬", "古茗",
    "一点点", "咖啡", "拿铁", "果茶", "柠檬茶", "冰淇淋", "甜品", "蛋糕", "面包", "酸奶", "零食", "水果"
)

fun migrateCategoryName(oldName: String, note: String = "", type: String = "expense"): String {
    if (type == "income") return oldName
    return when (oldName) {
        "食堂餐饮", "外卖" -> "正餐"
        "饮品", "零食", "零食水果" -> "零食饮品"
        "外卖奶茶" -> {
            val lower = note.lowercase()
            if (DRINK_OR_SNACK_HINT_KEYWORDS.any { lower.contains(it.lowercase()) }) "零食饮品" else "正餐"
        }
        "交通出行" -> "交通"
        "日用百货", "数码电器" -> "日用"
        "学习资料" -> "学习"
        "娱乐社交" -> "娱乐"
        "服饰", "服饰鞋帽" -> "服饰美妆"
        "医疗健康" -> "医疗"
        "住宿水电" -> "住宿水电"
        else -> oldName
    }
}

fun migrateLedgerState(state: LedgerState): Pair<LedgerState, Boolean> {
    var changed = false
    val builtinExpenseNames = EXPENSE_CATEGORIES.map { it.name }.toSet()
    val migratedTx = state.transactions.map { tx ->
        val nextCat = migrateCategoryName(tx.category, tx.note, tx.type)
        if (nextCat != tx.category) {
            changed = true
            tx.copy(category = nextCat)
        } else {
            tx
        }
    }
    val migratedRules = state.learnedRules.mapValues { (kw, oldCat) ->
        val nextCat = migrateCategoryName(oldCat, kw, "expense")
        if (nextCat != oldCat) changed = true
        nextCat
    }
    val filteredCustom = state.customCategories.filterNot { custom ->
        val collides = custom.type == "expense" && custom.name in builtinExpenseNames
        if (collides) changed = true
        collides
    }
    val nextState = if (changed) {
        state.copy(
            transactions = migratedTx,
            learnedRules = migratedRules,
            customCategories = filteredCustom
        )
    } else state
    return nextState to changed
}

fun classifyMerchant(text: String, type: String, learnedRules: Map<String, String>): String {
    val lower = text.lowercase()
    for ((kw, cat) in learnedRules) {
        if (kw.isNotBlank() && lower.contains(kw.lowercase())) {
            return migrateCategoryName(cat, text, type)
        }
    }
    if (type == "income") {
        return when {
            listOf("生活费", "父母", "爸爸", "妈妈").any { lower.contains(it) } -> "生活费"
            listOf("兼职", "家教", "工资", "稿费", "实习").any { lower.contains(it) } -> "兼职收入"
            listOf("奖学金", "助学金", "补贴").any { lower.contains(it) } -> "奖学金"
            listOf("红包", "转账", "退款").any { lower.contains(it) } -> "红包转账"
            else -> "其他收入"
        }
    }
    return when {
        listOf("聚餐", "请客", "礼物", "随礼", "红包", "生日").any { lower.contains(it) } -> "社交人情"
        listOf("话费", "流量", "宽带", "会员", "订阅", "bilibili", "腾讯视频", "网易云", "qq音乐", "icloud", "spotify").any { lower.contains(it) } -> "通讯订阅"
        listOf("美团单车", "美团打车", "地铁", "公交", "滴滴", "打车", "高铁", "火车", "机票", "市民卡", "单车", "哈啰", "青桔", "加油", "12306").any { lower.contains(it) } -> "交通"
        listOf("瑞幸", "星巴克", "奶茶", "喜茶", "蜜雪", "茶百道", "霸王茶姬", "古茗", "一点点", "咖啡", "拿铁", "水果", "零食", "酸奶", "面包", "甜品", "蛋糕", "好利来", "三只松鼠", "盒马").any { lower.contains(it) } -> "零食饮品"
        listOf("食堂", "餐饮美食", "下馆子", "三餐", "拉面", "牛肉面", "隆江", "猪脚饭", "麻辣烫", "麻辣香锅", "麦当劳", "肯德基", "汉堡", "餐厅", "饭店", "小馆", "面馆", "米线", "盖浇饭", "早餐", "午饭", "晚饭", "夜宵", "小吃", "烧烤", "火锅", "新白鹿", "美团", "饿了么", "外卖").any { lower.contains(it) } -> "正餐"
        listOf("打印", "复印", "书", "教材", "资料", "文具", "高数", "考研", "课程", "考试").any { lower.contains(it) } -> "学习"
        listOf("steam", "valve", "游戏", "电影", "猫眼", "淘票票", "ktv", "剧本杀", "网吧").any { lower.contains(it) } -> "娱乐"
        listOf("药", "医院", "门诊", "体检", "牙科", "口罩", "维生素", "健身").any { lower.contains(it) } -> "医疗"
        listOf("电费", "水费", "宿舍", "房租", "物业").any { lower.contains(it) } -> "住宿水电"
        listOf("衣服", "卫衣", "鞋", "优衣库", "美妆", "护肤", "理发", "剪发").any { lower.contains(it) } -> "服饰美妆"
        listOf("洗衣", "纸巾", "抽纸", "洗发", "牙膏", "超市", "便利店", "全家", "罗森", "拼多多", "淘宝", "京东", "快递", "沃尔玛").any { lower.contains(it) } -> "日用"
        else -> "其他支出"
    }
}
