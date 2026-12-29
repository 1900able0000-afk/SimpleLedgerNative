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
    val category: String = "食堂餐饮",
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
    CategoryMeta("食堂餐饮", "restaurant", Color(0xFF5A8569), "#5A8569"),
    CategoryMeta("外卖", "takeout", Color(0xFFD0824F), "#D0824F"),
    CategoryMeta("饮品", "coffee", Color(0xFFC98A54), "#C98A54"),
    CategoryMeta("零食", "snack", Color(0xFF5C9B84), "#5C9B84"),
    CategoryMeta("交通出行", "bus", Color(0xFF5A80B8), "#5A80B8"),
    CategoryMeta("学习资料", "book", Color(0xFF787CB5), "#787CB5"),
    CategoryMeta("日用百货", "bag", Color(0xFFC47E96), "#C47E96"),
    CategoryMeta("娱乐社交", "game", Color(0xFF8E7DB8), "#8E7DB8"),
    CategoryMeta("服饰", "shirt", Color(0xFFC97580), "#C97580"),
    CategoryMeta("医疗健康", "health", Color(0xFF5C9B95), "#5C9B95"),
    CategoryMeta("住宿水电", "home", Color(0xFFC49F4D), "#C49F4D"),
    CategoryMeta("其他支出", "more", Color(0xFF7A8694), "#7A8694")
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
    val custom = state.customCategories
        .filter { it.type == type }
        .map { CategoryMeta(it.name, it.iconKey, parseHexColor(it.colorHex), it.colorHex, it.customIconStrokes) }
    return builtins.dropLast(1) + custom + builtins.last()
}

fun getCatMeta(state: LedgerState, name: String, type: String): CategoryMeta {
    val all = getAllCategories(state, type)
    return all.firstOrNull { it.name == name } ?: all.last()
}

fun classifyMerchant(text: String, type: String, learnedRules: Map<String, String>): String {
    val lower = text.lowercase()
    for ((kw, cat) in learnedRules) {
        if (kw.isNotBlank() && lower.contains(kw.lowercase())) return cat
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
    // Restaurant priority before delivery platforms
    if (listOf("食堂", "餐饮美食", "下馆子", "三餐", "拉面", "牛肉面", "隆江", "猪脚饭", "麻辣烫", "麻辣香锅", "麦当劳", "肯德基", "汉堡", "餐厅", "饭店", "小馆", "面馆", "米线", "盖浇饭", "早餐", "午饭", "晚饭", "夜宵", "小吃", "烧烤", "火锅", "新白鹿").any { lower.contains(it) }) {
        return "食堂餐饮"
    }
    return when {
        listOf("瑞幸", "星巴克", "奶茶", "喜茶", "蜜雪", "茶百道", "霸王茶姬", "古茗", "一点点", "咖啡", "美团", "饿了么", "外卖").any { lower.contains(it) } -> "外卖奶茶"
        listOf("水果", "零食", "酸奶", "面包", "甜品", "蛋糕", "好利来", "三只松鼠", "沃尔玛", "盒马").any { lower.contains(it) } -> "零食水果"
        listOf("地铁", "公交", "滴滴", "打车", "高铁", "火车", "机票", "市民卡", "单车", "哈啰", "青桔", "加油", "12306").any { lower.contains(it) } -> "交通出行"
        listOf("打印", "复印", "书", "教材", "资料", "文具", "高数", "考研", "课程", "考试").any { lower.contains(it) } -> "学习资料"
        listOf("steam", "valve", "游戏", "电影", "猫眼", "淘票票", "ktv", "聚餐", "剧本杀", "网吧", "bilibili", "会员", "腾讯视频", "网易云", "qq音乐").any { lower.contains(it) } -> "娱乐社交"
        listOf("药", "医院", "门诊", "体检", "牙科", "口罩", "维生素", "健身").any { lower.contains(it) } -> "医疗健康"
        listOf("电费", "水费", "宿舍", "房租", "物业", "宽带", "话费", "流量").any { lower.contains(it) } -> "住宿水电"
        listOf("衣服", "卫衣", "鞋", "优衣库", "美妆", "护肤", "理发", "剪发").any { lower.contains(it) } -> "服饰美妆"
        listOf("洗衣", "纸巾", "抽纸", "洗发", "牙膏", "超市", "便利店", "全家", "罗森", "拼多多", "淘宝", "京东", "快递").any { lower.contains(it) } -> "日用百货"
        else -> "其他支出"
    }
}
