package com.beestudent.ledger

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.io.File
import java.util.zip.ZipInputStream
import java.util.Calendar
import java.util.Locale

class LedgerStore(context: Context) {
    private val file = File(context.filesDir, "ledger_state.json")
    private var lastLoadWarning: String? = null

    fun hasExistingData(): Boolean = file.exists() && file.length() > 10

    fun consumeLoadWarning(): String? {
        val msg = lastLoadWarning
        lastLoadWarning = null
        return msg
    }

    fun load(): LedgerState {
        if (!file.exists()) {
            return LedgerState(
                transactions = emptyList(),
                isSample = false,
                welcomed = false
            )
        }
        return try {
            val rawText = file.readText(Charsets.UTF_8)
            val legacyMarkers = listOf(
                "食堂餐饮", "外卖奶茶", "零食水果", "交通出行", "日用百货",
                "学习资料", "娱乐社交", "医疗健康", "数码电器", "服饰鞋帽",
                "\"外卖\"", "\"饮品\"", "\"零食\"", "\"服饰\""
            )
            val rawHasLegacy = legacyMarkers.any { rawText.contains(it) }
            var backupOk = true
            if (rawHasLegacy) {
                try {
                    val backup = File(file.parentFile, "ledger_state.pre_cat_migrate.json")
                    if (!backup.exists()) {
                        backup.writeText(rawText, Charsets.UTF_8)
                    }
                } catch (backupErr: Exception) {
                    backupOk = false
                    Log.e("SimpleLedger", "Failed to back up before category migration", backupErr)
                    lastLoadWarning = "迁移前自动备份失败，已保留原账本文件未覆盖"
                }
            }
            val loaded = parseJson(rawText)
            val (migrated, changed) = migrateLedgerState(loaded)
            if ((rawHasLegacy || changed) && backupOk) {
                save(migrated)
            }
            migrated
        } catch (e: Exception) {
            Log.e("SimpleLedger", "Failed to parse ledger_state.json, backing up corrupt file", e)
            try {
                val backup = File(file.parentFile, "ledger_state.corrupt.${System.currentTimeMillis()}.json")
                file.copyTo(backup, overwrite = true)
                lastLoadWarning = "本地账本文件读取异常，已自动备份原文件：${backup.name}"
            } catch (backupErr: Exception) {
                Log.e("SimpleLedger", "Failed to back up corrupt ledger file", backupErr)
                lastLoadWarning = "本地账本文件读取异常，请尽快检查或从备份恢复"
            }
            LedgerState(transactions = emptyList(), isSample = false, welcomed = true)
        }
    }

    private val saveExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

    fun save(state: LedgerState, onError: ((String) -> Unit)? = null) {
        saveExecutor.execute {
            try {
                val json = toJson(state)
                val tmp = File(file.parentFile, "ledger_state.json.tmp")
                tmp.writeText(json, Charsets.UTF_8)
                if (!tmp.renameTo(file)) {
                    file.writeText(json, Charsets.UTF_8)
                    tmp.delete()
                }
            } catch (e: Exception) {
                Log.e("SimpleLedger", "Failed to save ledger_state.json", e)
                onError?.invoke("账本保存失败：${e.message ?: "请检查存储空间"}")
            }
        }
    }

    fun exportBackupJson(state: LedgerState): String = toJson(state)

    fun importBackupJson(raw: String, current: LedgerState): LedgerState {
        // Category names are normalized automatically on import
        val parsed = parseJson(raw)
        return parsed.copy(welcomed = true, isSample = false, themeColor = parsed.themeColor.ifBlank { current.themeColor })
    }

    private fun toJson(state: LedgerState): String {
        val obj = JSONObject()
        obj.put("budget", state.budget)
        obj.put("budgetMode", state.budgetMode)
        obj.put("carryoverMode", state.carryoverMode)
        obj.put("themeMode", state.themeMode)
        obj.put("themeColor", state.themeColor)
        obj.put("isSample", state.isSample)
        obj.put("welcomed", state.welcomed)
        obj.put("reminderEnabled", state.reminderEnabled)
        obj.put("reminderHour", state.reminderHour)
        obj.put("reminderMinute", state.reminderMinute)

        val txArr = JSONArray()
        state.transactions.forEach { t ->
            txArr.put(JSONObject().apply {
                put("id", t.id)
                put("type", t.type)
                put("amount", t.amount)
                put("category", t.category)
                put("date", t.date)
                put("method", t.method)
                put("note", t.note)
            })
        }
        obj.put("transactions", txArr)

        val stageArr = JSONArray()
        state.budgetStages.forEach { s ->
            stageArr.put(JSONObject().apply {
                put("id", s.id)
                put("label", s.label)
                put("startDay", s.startDay)
                put("endDay", s.endDay)
                put("amount", s.amount)
            })
        }
        obj.put("budgetStages", stageArr)

        val catArr = JSONArray()
        state.customCategories.forEach { c ->
            catArr.put(JSONObject().apply {
                put("id", c.id)
                put("type", c.type)
                put("name", c.name)
                put("iconKey", c.iconKey)
                put("colorHex", c.colorHex)
                put("customIconStrokes", c.customIconStrokes)
            })
        }
        obj.put("customCategories", catArr)

        val rulesObj = JSONObject()
        state.learnedRules.forEach { (k, v) -> rulesObj.put(k, v) }
        obj.put("learnedRules", rulesObj)
        val aliasObj = JSONObject()
        state.ocrMerchantAliases.forEach { (k, v) -> aliasObj.put(k, v) }
        obj.put("ocrMerchantAliases", aliasObj)

        return obj.toString(2)
    }

    private fun parseJson(raw: String): LedgerState {
        val obj = JSONObject(raw)
        val txs = mutableListOf<TransactionItem>()
        val txArr = obj.optJSONArray("transactions") ?: JSONArray()
        for (i in 0 until txArr.length()) {
            val it = txArr.optJSONObject(i) ?: continue
            txs.add(
                TransactionItem(
                    id = it.optString("id", "tx_$i"),
                    type = it.optString("type", "expense"),
                    amount = it.optDouble("amount", 0.0),
                    category = migrateCategoryName(it.optString("category", "其他支出"), it.optString("note", ""), it.optString("type", "expense")),
                    date = it.optString("date", todayDateStr()),
                    method = it.optString("method", "微信支付"),
                    note = it.optString("note", "")
                )
            )
        }

        val stages = mutableListOf<BudgetStage>()
        val stArr = obj.optJSONArray("budgetStages")
        if (stArr != null && stArr.length() > 0) {
            for (i in 0 until stArr.length()) {
                val it = stArr.optJSONObject(i) ?: continue
                stages.add(
                    BudgetStage(
                        id = it.optString("id", "st_$i"),
                        label = it.optString("label", "阶段${i + 1}"),
                        startDay = it.optInt("startDay", 1),
                        endDay = it.optInt("endDay", 15),
                        amount = it.optDouble("amount", 1000.0)
                    )
                )
            }
        } else {
            stages.addAll(defaultStages())
        }

        val customCats = mutableListOf<CustomCategory>()
        val cArr = obj.optJSONArray("customCategories") ?: JSONArray()
        for (i in 0 until cArr.length()) {
            val it = cArr.optJSONObject(i) ?: continue
            customCats.add(
                CustomCategory(
                    id = it.optString("id", "cc_$i"),
                    type = it.optString("type", "expense"),
                    name = it.optString("name", ""),
                    iconKey = it.optString("iconKey", it.optString("icon", "restaurant")),
                    colorHex = it.optString("colorHex", it.optString("color", "#5A8569")),
                    customIconStrokes = it.optString("customIconStrokes", "")
                )
            )
        }

        val rules = mutableMapOf<String, String>()
        val rObj = obj.optJSONObject("learnedRules")
        if (rObj != null) {
            val keys = rObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                rules[k] = rObj.optString(k, "其他支出")
            }
        }

        return LedgerState(
            transactions = txs,
            budget = obj.optDouble("budget", 2000.0),
            budgetMode = obj.optString("budgetMode", "monthly"),
            budgetStages = stages,
            carryoverMode = obj.optString("carryoverMode", "none"),
            themeMode = obj.optString("themeMode", "system"),
            themeColor = obj.optString("themeColor", "teal"),
            customCategories = customCats,
            learnedRules = rules,
            ocrMerchantAliases = buildMap {
                val aObj = obj.optJSONObject("ocrMerchantAliases")
                if (aObj != null) {
                    val keys = aObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = aObj.optString(k, "")
                        if (k.isNotBlank() && v.isNotBlank()) put(k, v)
                    }
                }
            },
            isSample = obj.optBoolean("isSample", false),
            welcomed = obj.optBoolean("welcomed", true),
            reminderEnabled = obj.optBoolean("reminderEnabled", false),
            reminderHour = obj.optInt("reminderHour", 22),
            reminderMinute = obj.optInt("reminderMinute", 0)
        )
    }


    fun importBillFile(bytes: ByteArray, current: LedgerState): Pair<LedgerState, Int> {
        val isZip = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        if (!isZip) {
            val decoded = try {
                val utf8 = Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString()
                if (utf8.contains("交易时间") || utf8.contains("日期")) utf8
                else String(bytes, Charset.forName("GB18030"))
            } catch (_: Exception) {
                String(bytes, Charset.forName("GB18030"))
            }
            return importBillCsv(decoded, current)
        }
        val rows = parseXlsxRows(bytes)
        if (rows.isEmpty()) return current to 0
        return importParsedTable(rows, current)
    }

    private fun parseXlsxRows(bytes: ByteArray): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name == "xl/sharedStrings.xml" || (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml"))) {
                    entries[name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetBytes = entries["xl/worksheets/sheet1.xml"]
            ?: entries.entries.firstOrNull { it.key.startsWith("xl/worksheets/sheet") }?.value
            ?: return emptyList()
        return parseSheetXml(sheetBytes, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inSi = false
        var inT = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> { inSi = true; sb.clear() }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> if (inSi && inT) sb.append(parser.text)
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> { inSi = false; list.add(sb.toString()) }
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseSheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var currentRow = mutableListOf<String>()
        var inCell = false
        var cellType = ""
        var cellCol = 0
        var inVal = false
        var inInlineT = false
        val sb = StringBuilder()

        fun colIndexFromRef(ref: String?): Int {
            if (ref.isNullOrBlank()) return currentRow.size
            var col = 0
            for (ch in ref) {
                if (ch in 'A'..'Z') col = col * 26 + (ch - 'A' + 1)
                else if (ch in 'a'..'z') col = col * 26 + (ch - 'a' + 1)
                else break
            }
            return (col - 1).coerceAtLeast(0)
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            inCell = true
                            cellType = parser.getAttributeValue(null, "t") ?: ""
                            cellCol = colIndexFromRef(parser.getAttributeValue(null, "r"))
                            sb.clear()
                        }
                        "v" -> if (inCell) inVal = true
                        "t" -> if (inCell && cellType == "inlineStr") inInlineT = true
                    }
                }
                XmlPullParser.TEXT -> if (inCell && (inVal || inInlineT)) sb.append(parser.text)
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inVal = false
                        "t" -> inInlineT = false
                        "c" -> {
                            val raw = sb.toString().trim()
                            val value = if (cellType == "s") {
                                raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                            } else raw
                            while (currentRow.size < cellCol) currentRow.add("")
                            currentRow.add(value.trim())
                            inCell = false
                        }
                        "row" -> {
                            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun excelSerialToDate(raw: String): String? {
        val serial = raw.trim().toDoubleOrNull() ?: return null
        if (serial < 30000.0 || serial > 80000.0) return null
        val days = serial.toInt()
        val cal = Calendar.getInstance()
        cal.set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, days)
        return String.format(Locale.US, "%04d-%02d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    private fun importParsedTable(rows: List<List<String>>, current: LedgerState): Pair<LedgerState, Int> {
        val headerIdx = rows.indexOfFirst { r ->
            val joined = r.joinToString(",")
            (joined.contains("交易时间") && (joined.contains("交易对方") || joined.contains("商品说明") || joined.contains("金额"))) ||
                (joined.contains("日期") && joined.contains("类型") && joined.contains("金额"))
        }
        if (headerIdx == -1) return current to 0

        val headers = rows[headerIdx]
        val isSimple = headers.any { it == "日期" } && headers.any { it == "分类" }
        val isWeChat = !isSimple && headers.any { it.contains("金额(元)") || it.contains("交易类型") }
        val isAlipay = !isSimple && !isWeChat && headers.any { it.contains("商品说明") || it.contains("收/付款方式") }
        fun col(namePart: String): Int = headers.indexOfFirst { it.contains(namePart) }
        fun normalizeDate(rawTime: String): String {
            excelSerialToDate(rawTime)?.let { return it }
            val m = Regex("(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})").find(rawTime) ?: return todayDateStr()
            val (y, mo, d) = m.destructured
            return String.format(Locale.US, "%04d-%02d-%02d", y.toInt(), mo.toInt(), d.toInt())
        }
        fun normalizeAmt(s: String): Double =
            s.replace("¥", "").replace("￥", "").replace(",", "").trim().toDoubleOrNull() ?: 0.0

        val existingKeys = current.transactions.map {
            "${it.date}|${String.format(Locale.US, "%.2f", it.amount)}|${it.type}|${it.note.trim()}"
        }.toMutableSet()

        val newItems = mutableListOf<TransactionItem>()
        for (idx in (headerIdx + 1) until rows.size) {
            val cols = rows[idx]
            if (cols.size < 4) continue
            val item = if (isSimple) {
                val date = normalizeDate(cols.getOrNull(col("日期")) ?: "")
                val tRaw = cols.getOrNull(col("类型")) ?: "支出"
                val type = if (tRaw.contains("收")) "income" else "expense"
                val cat = (cols.getOrNull(col("分类")) ?: "").ifBlank { if (type == "income") "其他收入" else "其他支出" }
                val amt = normalizeAmt(cols.getOrNull(col("金额")) ?: "")
                val method = (cols.getOrNull(col("支付方式")) ?: "微信支付").ifBlank { "微信支付" }
                val note = cols.getOrNull(col("备注")) ?: ""
                if (amt <= 0.0) null else TransactionItem(type = type, amount = amt, category = migrateCategoryName(cat, note, type), date = date, method = method, note = note)
            } else {
                val timeRaw = cols.getOrNull(col("交易时间")) ?: continue
                if (timeRaw.isBlank()) continue
                val date = normalizeDate(timeRaw)
                val ioRaw = cols.getOrNull(col("收/支")) ?: ""
                if (ioRaw.contains("不计收支") || ioRaw.contains("中性") || ioRaw == "/" || ioRaw.isBlank()) continue
                val type = if (ioRaw.contains("收入")) "income" else "expense"
                val amtCol = if (isWeChat) col("金额(元)") else col("金额")
                val amt = normalizeAmt(cols.getOrNull(amtCol) ?: "")
                if (amt <= 0.0) continue
                val peer = cols.getOrNull(col("交易对方")) ?: ""
                val goods = cols.getOrNull(if (isAlipay) col("商品说明") else col("商品")) ?: ""
                val note = listOf(peer, goods).filter { it.isNotBlank() && it != "/" }.distinct().joinToString(" · ").take(40)
                val methodCol = if (isAlipay) col("收/付款方式") else col("支付方式")
                val methodRaw = cols.getOrNull(methodCol) ?: ""
                val method = when {
                    methodRaw.contains("支付宝") || isAlipay -> "支付宝"
                    methodRaw.contains("银行") || methodRaw.contains("储蓄卡") || methodRaw.contains("信用卡") -> "银行卡"
                    methodRaw.contains("校园") -> "校园卡"
                    methodRaw.contains("现金") -> "现金"
                    else -> "微信支付"
                }
                val alipayCat = if (isAlipay) (cols.getOrNull(col("交易分类")) ?: "") else ""
                val cat = classifyMerchant("$peer $goods $alipayCat", type, current.learnedRules)
                TransactionItem(type = type, amount = amt, category = migrateCategoryName(cat, note, type), date = date, method = method, note = note)
            }
            if (item != null) {
                val sig = "${item.date}|${String.format(Locale.US, "%.2f", item.amount)}|${item.type}|${item.note.trim()}"
                if (existingKeys.add(sig)) newItems.add(item)
            }
        }
        if (newItems.isEmpty()) return current to 0
        val merged = (newItems + current.transactions).sortedByDescending { it.date }
        return current.copy(transactions = merged, isSample = false) to newItems.size
    }


    fun exportXlsx(state: LedgerState): ByteArray {
        fun escXml(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
            .replace(Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]"), "")

        fun cellStr(ref: String, text: String, style: Int = 0): String =
            "<c r=\"$ref\" t=\"inlineStr\" s=\"$style\"><is><t xml:space=\"preserve\">${escXml(text)}</t></is></c>"

        fun cellNum(ref: String, value: Double, style: Int = 2): String =
            "<c r=\"$ref\" s=\"$style\"><v>${String.format(Locale.US, "%.2f", value)}</v></c>"

        val offsetByTarget = state.transactions
            .filter { it.type == "income" && it.offsetTargetId.isNotBlank() }
            .groupBy { it.offsetTargetId }
            .mapValues { e -> e.value.sumOf { it.amount } }
        val txMap = state.transactions.associateBy { it.id }

        val rowsSb = StringBuilder()
        val headers = listOf("日期", "类型", "分类", "金额", "支付方式", "备注", "AA冲抵说明")
        rowsSb.append("<row r=\"1\" ht=\"22\" customHeight=\"1\">")
        headers.forEachIndexed { i, h ->
            rowsSb.append(cellStr("${('A' + i)}1", h, style = 1))
        }
        rowsSb.append("</row>")

        val sorted = state.transactions.sortedByDescending { it.date }
        sorted.forEachIndexed { idx, t ->
            val r = idx + 2
            val typeStr = if (t.type == "income") "收入" else "支出"
            val aaNote = when {
                t.type == "income" && t.offsetTargetId.isNotBlank() -> {
                    val target = txMap[t.offsetTargetId]
                    if (target != null) "冲抵：${target.date} ${target.note.ifBlank { target.category }}" else "已冲抵"
                }
                t.type == "expense" && (offsetByTarget[t.id] ?: 0.0) > 0.0 -> {
                    val off = offsetByTarget[t.id] ?: 0.0
                    "原付${String.format(Locale.US, "%.2f", t.amount)}，已回${String.format(Locale.US, "%.2f", off)}"
                }
                else -> ""
            }
            rowsSb.append("<row r=\"$r\">")
            rowsSb.append(cellStr("A$r", t.date))
            rowsSb.append(cellStr("B$r", typeStr))
            rowsSb.append(cellStr("C$r", t.category))
            rowsSb.append(cellNum("D$r", t.amount))
            rowsSb.append(cellStr("E$r", t.method))
            rowsSb.append(cellStr("F$r", t.note))
            rowsSb.append(cellStr("G$r", aaNote))
            rowsSb.append("</row>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="账单明细" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val styles = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Microsoft YaHei"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Microsoft YaHei"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF50725B"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment vertical="center"/></xf>
    <xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""

        val sheet1 = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <cols>
    <col min="1" max="1" width="13" customWidth="1"/>
    <col min="2" max="2" width="8" customWidth="1"/>
    <col min="3" max="3" width="13" customWidth="1"/>
    <col min="4" max="4" width="12" customWidth="1"/>
    <col min="5" max="5" width="12" customWidth="1"/>
    <col min="6" max="6" width="28" customWidth="1"/>
    <col min="7" max="7" width="26" customWidth="1"/>
  </cols>
  <sheetData>$rowsSb</sheetData>
</worksheet>"""

        val bos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(bos).use { zos ->
            fun put(name: String, content: String) {
                zos.putNextEntry(java.util.zip.ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rels)
            put("xl/workbook.xml", workbook)
            put("xl/_rels/workbook.xml.rels", wbRels)
            put("xl/styles.xml", styles)
            put("xl/worksheets/sheet1.xml", sheet1)
        }
        return bos.toByteArray()
    }

    fun exportCsv(state: LedgerState): String {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("日期,类型,分类,金额,支付方式,备注/商家")
        state.transactions.sortedByDescending { it.date }.forEach { t ->
            val typeLabel = if (t.type == "income") "收入" else "支出"
            val noteEsc = t.note.replace("\"", "\"\"")
            val catEsc = t.category.replace("\"", "\"\"")
            val methodEsc = t.method.replace("\"", "\"\"")
            sb.appendLine("${t.date},${typeLabel},\"${catEsc}\",${String.format(Locale.US, "%.2f", t.amount)},\"${methodEsc}\",\"${noteEsc}\"")
        }
        return sb.toString()
    }

    fun importBillCsv(raw: String, current: LedgerState): Pair<LedgerState, Int> {
        val clean = raw.removePrefix("\uFEFF")
        val lines = clean.lines().map { it.trimEnd('\r') }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return current to 0

        fun splitCsv(line: String): List<String> {
            val out = mutableListOf<String>()
            val cur = StringBuilder()
            var inQ = false
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                when {
                    ch == '"' && inQ && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                    ch == '"' -> inQ = !inQ
                    ch == ',' && !inQ -> { out.add(cur.toString().trim()); cur.clear() }
                    else -> cur.append(ch)
                }
                i++
            }
            out.add(cur.toString().trim())
            return out
        }

        val headerIdx = lines.indexOfFirst { l ->
            (l.contains("交易时间") && (l.contains("交易对方") || l.contains("商品说明") || l.contains("金额"))) ||
                (l.contains("日期") && l.contains("类型") && l.contains("金额"))
        }
        if (headerIdx == -1) return current to 0

        val headers = splitCsv(lines[headerIdx])
        val isSimple = headers.any { it == "日期" } && headers.any { it == "分类" }
        val isWeChat = !isSimple && headers.any { it.contains("金额(元)") || it.contains("交易类型") }
        val isAlipay = !isSimple && !isWeChat && headers.any { it.contains("商品说明") || it.contains("收/付款方式") }

        fun col(namePart: String): Int = headers.indexOfFirst { it.contains(namePart) }
        fun normalizeDate(rawTime: String): String {
            val m = Regex("(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})").find(rawTime) ?: return todayDateStr()
            val (y, mo, d) = m.destructured
            return String.format(Locale.US, "%04d-%02d-%02d", y.toInt(), mo.toInt(), d.toInt())
        }
        fun normalizeAmt(s: String): Double {
            return s.replace("¥", "").replace("￥", "").replace(",", "").trim().toDoubleOrNull() ?: 0.0
        }

        val existingKeys = current.transactions.map {
            "${it.date}|${String.format(Locale.US, "%.2f", it.amount)}|${it.type}|${it.note.trim()}"
        }.toMutableSet()

        val newItems = mutableListOf<TransactionItem>()
        for (idx in (headerIdx + 1) until lines.size) {
            val cols = splitCsv(lines[idx])
            if (cols.size < 4) continue

            val item = if (isSimple) {
                val date = normalizeDate(cols.getOrNull(col("日期")) ?: "")
                val tRaw = cols.getOrNull(col("类型")) ?: "支出"
                val type = if (tRaw.contains("收")) "income" else "expense"
                val cat = (cols.getOrNull(col("分类")) ?: "").ifBlank { if (type == "income") "其他收入" else "其他支出" }
                val amt = normalizeAmt(cols.getOrNull(col("金额")) ?: "")
                val method = (cols.getOrNull(col("支付方式")) ?: "微信支付").ifBlank { "微信支付" }
                val note = cols.getOrNull(col("备注")) ?: ""
                if (amt <= 0.0) null else TransactionItem(type = type, amount = amt, category = migrateCategoryName(cat, note, type), date = date, method = method, note = note)
            } else {
                val timeRaw = cols.getOrNull(col("交易时间")) ?: continue
                val date = normalizeDate(timeRaw)
                val ioRaw = cols.getOrNull(col("收/支")) ?: ""
                if (ioRaw.contains("不计收支") || ioRaw.isBlank()) continue
                val type = if (ioRaw.contains("收入")) "income" else "expense"
                val amtCol = if (isWeChat) col("金额(元)") else col("金额")
                val amt = normalizeAmt(cols.getOrNull(amtCol) ?: "")
                if (amt <= 0.0) continue
                val peer = cols.getOrNull(col("交易对方")) ?: ""
                val goods = cols.getOrNull(if (isAlipay) col("商品说明") else col("商品")) ?: ""
                val note = listOf(peer, goods).filter { it.isNotBlank() && it != "/" }.distinct().joinToString(" · ").take(40)
                val methodCol = if (isAlipay) col("收/付款方式") else col("支付方式")
                val methodRaw = cols.getOrNull(methodCol) ?: ""
                val method = when {
                    methodRaw.contains("支付宝") || isAlipay -> "支付宝"
                    methodRaw.contains("银行") || methodRaw.contains("储蓄卡") || methodRaw.contains("信用卡") -> "银行卡"
                    methodRaw.contains("校园") -> "校园卡"
                    methodRaw.contains("现金") -> "现金"
                    else -> "微信支付"
                }
                val alipayCat = if (isAlipay) (cols.getOrNull(col("交易分类")) ?: "") else ""
                val cat = classifyMerchant("$peer $goods $alipayCat", type, current.learnedRules)
                TransactionItem(type = type, amount = amt, category = migrateCategoryName(cat, note, type), date = date, method = method, note = note)
            }

            if (item != null) {
                val sig = "${item.date}|${String.format(Locale.US, "%.2f", item.amount)}|${item.type}|${item.note.trim()}"
                if (existingKeys.add(sig)) newItems.add(item)
            }
        }

        if (newItems.isEmpty()) return current to 0
        val merged = (newItems + current.transactions).sortedByDescending { it.date }
        return current.copy(transactions = merged, isSample = false) to newItems.size
    }

    fun reclassifyAll(state: LedgerState): Pair<LedgerState, Int> {
        var changed = 0
        val updated = state.transactions.map { tx ->
            val target = classifyMerchant("${tx.note} ${tx.method}", tx.type, state.learnedRules)
            if (target != tx.category && target != "其他支出" && target != "其他收入") {
                changed++
                tx.copy(category = target)
            } else tx
        }
        return state.copy(transactions = updated) to changed
    }
}

fun todayDateStr(): String {
    val c = Calendar.getInstance()
    return String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
}

fun formatMoney(amount: Double): String = String.format(Locale.US, "¥%,.2f", amount)

fun computeCarryover(transactions: List<TransactionItem>, targetYear: Int, targetMonthZeroBased: Int, mode: String): Double {
    if (mode == "none") return 0.0
    val targetKey = String.format(Locale.US, "%04d-%02d", targetYear, targetMonthZeroBased + 1)
    val byMonth = sortedMapOf<String, Double>()
    transactions.forEach { t ->
        val mk = t.date.take(7)
        if (mk.length == 7 && mk < targetKey) {
            val signed = if (t.type == "income") t.amount else -t.amount
            byMonth[mk] = (byMonth[mk] ?: 0.0) + signed
        }
    }
    var carry = 0.0
    for ((_, net) in byMonth) {
        val next = carry + net
        carry = if (mode == "positive") maxOf(0.0, next) else next
    }
    return carry
}

fun buildSampleTransactions(): List<TransactionItem> {
    val cal = Calendar.getInstance()
    val y = cal.get(Calendar.YEAR)
    val m = cal.get(Calendar.MONTH) + 1
    val today = cal.get(Calendar.DAY_OF_MONTH)
    fun d(offset: Int): String {
        val day = maxOf(1, today - offset)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, day)
    }
    return listOf(
        TransactionItem("s1", "income", 2000.0, "生活费", String.format(Locale.US, "%04d-%02d-01", y, m), "银行卡", "本月生活费"),
        TransactionItem("s2", "expense", 13.5, "正餐", d(0), "校园卡", "一食堂午饭两荤一素"),
        TransactionItem("s3", "expense", 16.0, "零食饮品", d(0), "微信支付", "瑞幸生椰拿铁"),
        TransactionItem("s4", "expense", 28.0, "正餐", d(1), "支付宝", "二食堂麻辣香锅"),
        TransactionItem("s5", "expense", 4.0, "交通", d(1), "支付宝", "地铁去市图书馆"),
        TransactionItem("s6", "expense", 49.8, "学习", d(2), "微信支付", "高数习题册+打印讲义"),
        TransactionItem("s7", "expense", 24.5, "零食饮品", d(3), "微信支付", "沃尔玛香蕉酸奶"),
        TransactionItem("s8", "expense", 88.0, "社交人情", d(4), "微信支付", "舍友聚餐 AA")
    )
}

fun buildOverBudgetSampleTransactions(): List<TransactionItem> {
    val cal = Calendar.getInstance()
    val y = cal.get(Calendar.YEAR)
    val m = cal.get(Calendar.MONTH) + 1
    val today = cal.get(Calendar.DAY_OF_MONTH)
    fun d(offset: Int): String {
        val day = maxOf(1, today - offset)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, day)
    }
    return buildSampleTransactions() + listOf(
        TransactionItem("so1", "expense", 1899.0, "日用", d(1), "支付宝", "二手 iPad（超额示例）"),
        TransactionItem("so2", "expense", 329.0, "服饰美妆", d(2), "微信支付", "换季外套（超额示例）")
    )
}
