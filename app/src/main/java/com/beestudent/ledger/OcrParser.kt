package com.beestudent.ledger

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import java.util.Locale
import java.util.regex.Pattern

data class OcrResult(
    val amount: Double?,
    val merchant: String,
    val date: String,
    val method: String,
    val type: String,
    val hintCategory: String = ""
)

private data class PositionedLine(val text: String, val top: Int)

fun runOfflineOcr(
    context: Context,
    imageUri: Uri,
    onResult: (OcrResult) -> Unit,
    onError: (String) -> Unit
) {
    try {
        val image = InputImage.fromFilePath(context, imageUri)
        val imgHeight = image.height
        val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val minY = if (imgHeight > 0) (imgHeight * 0.065f).toInt() else 0
                val positioned = visionText.textBlocks
                    .flatMap { it.lines }
                    .mapNotNull { line ->
                        val t = line.text.trim()
                        val top = line.boundingBox?.top ?: 0
                        if (t.isEmpty() || top < minY) null else PositionedLine(t, top)
                    }
                    .sortedBy { it.top }
                val lines = if (positioned.isNotEmpty()) {
                    positioned.map { it.text }
                } else {
                    visionText.textBlocks
                        .flatMap { it.lines }
                        .sortedBy { it.boundingBox?.top ?: 0 }
                        .map { it.text.trim() }
                        .filter { it.isNotEmpty() }
                }
                onResult(parseBillLines(lines))
            }
            .addOnFailureListener { e ->
                onError(e.message ?: "识别失败")
            }
    } catch (e: Exception) {
        onError(e.message ?: "无法读取图片")
    }
}

private fun parseBillLines(lines: List<String>): OcrResult {
    val full = lines.joinToString("\n")
    val isAlipay = full.contains("支付宝") ||
        full.contains("账单详情") ||
        full.contains("账户余额") ||
        full.contains("付款方式") ||
        full.contains("商品说明") ||
        full.contains("交易成功")
    val isWechat = !isAlipay && (
        full.contains("微信") ||
            full.contains("当前状态") ||
            full.contains("支付成功") ||
            full.contains("商户全称")
        )
    // Detect income receipts (e.g., WeChat "已收钱" / "收款时间" / "已存入零钱")
    val isIncomeReceipt = full.contains("已收钱") ||
        full.contains("收款时间") ||
        full.contains("收款单号") ||
        full.contains("已存入零钱") ||
        full.contains("收款成功") ||
        full.contains("收到转账") ||
        full.contains("转入零钱") ||
        full.contains("已退款") ||
        full.contains("退款成功")
    val method = when {
        isAlipay -> "支付宝"
        isWechat -> "微信支付"
        else -> "微信支付"
    }

    var amount: Double? = null
    var amountLineIdx = -1
    var type = if (isIncomeReceipt) "income" else "expense"

    // Priority 1: Signed bill amount like -17.10, -37.00, +200.00
    val signedPattern = Pattern.compile("([+-])\\s*[¥￥]?\\s*(\\d+(?:\\.\\d{1,2})?)")
    for ((idx, line) in lines.withIndex().take(18)) {
        if (line.contains("余额") || line.contains("优惠") || line.contains("积分")) continue
        val m = signedPattern.matcher(line)
        if (m.find()) {
            val v = m.group(2)?.toDoubleOrNull()
            if (v != null && v > 0) {
                type = if (m.group(1) == "+") "income" else "expense"
                amount = v
                amountLineIdx = idx
                break
            }
        }
    }
    // Priority 2: Currency symbol line
    if (amount == null) {
        val yuanPattern = Pattern.compile("[¥￥]\\s*(\\d+(?:\\.\\d{1,2})?)")
        for ((idx, line) in lines.withIndex()) {
            if (line.contains("余额") || line.contains("优惠") || line.contains("积分")) continue
            val m = yuanPattern.matcher(line)
            if (m.find()) {
                val v = m.group(1)?.toDoubleOrNull()
                if (v != null && v > 0) {
                    amount = v
                    amountLineIdx = idx
                    break
                }
            }
        }
    }

    // Date extraction
    var date = todayDateStr()
    val cnDate = Pattern.compile("(20\\d{2})\\s*年\\s*(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*日").matcher(full)
    val dashDate = Pattern.compile("(20\\d{2})[-/]\\s*(\\d{1,2})[-/]\\s*(\\d{1,2})").matcher(full)
    if (cnDate.find()) {
        date = String.format(
            Locale.US, "%04d-%02d-%02d",
            cnDate.group(1)!!.toInt(), cnDate.group(2)!!.toInt(), cnDate.group(3)!!.toInt()
        )
    } else if (dashDate.find()) {
        date = String.format(
            Locale.US, "%04d-%02d-%02d",
            dashDate.group(1)!!.toInt(), dashDate.group(2)!!.toInt(), dashDate.group(3)!!.toInt()
        )
    }

    // Garbage / status-bar / boilerplate filters
    val skipWords = listOf(
        "全部账单", "账单详情", "支付成功", "交易成功", "当前状态", "支付时间",
        "付款方式", "支付方式", "商户全称", "收单机构", "交易单号", "商户单号",
        "订单号", "账单分类", "账户余额", "组合支付", "支付奖励", "账单管理",
        "账单服务", "对此订单", "对订单有疑问", "申请电子凭证", "发起群收款",
        "在此商户", "为您推荐", "计入收支", "查看往来", "AA收款", "标签",
        "备注", "添加", "更多", "立即领取", "商家小程序", "收钱吧", "商品说明", "交易详情", "已收钱", "收款时间", "收款单号", "添加备忘", "交易记录", "用经营码收款", "以上是近"
    )
    fun isInvalidMerchant(raw: String): Boolean {
        val s = raw.trim()
        if (s.length < 2 || s.length > 28) return true
        if (skipWords.any { s.contains(it) }) return true
        if (s == "商品" || s == "收" || s == "支" || s == "付" || s == "转") return true
        // Status bar clock times like 20:32, 09:55:12
        if (s.matches(Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$"))) return true
        // Network speed / signal / battery / plain numbers
        if (s.matches(Regex("^[+-]?[¥￥]?\\d+(\\.\\d{1,2})?%?$"))) return true
        if (s.contains("KB/s", ignoreCase = true) || s.contains("MB/s", ignoreCase = true)) return true
        if (s.matches(Regex("^[2345]G.*$"))) return true
        // Date/timestamp lines
        if (s.matches(Regex(".*20\\d{2}[-/年]\\d{1,2}[-/月]\\d{1,2}.*"))) return true
        // Symbols only
        if (s.matches(Regex("^[xX×<>〈〉—\\-·•\\s]+$"))) return true
        return false
    }

    // Strategy 1: Anchor right above the amount line (works for BOTH WeChat & Alipay!)
    var merchant = ""
    if (amountLineIdx > 0) {
        for (i in (amountLineIdx - 1) downTo 0) {
            val cand = lines[i]
            if (!isInvalidMerchant(cand)) {
                merchant = cand
                break
            }
        }
    }

    // Strategy 2: Explicit "商品" / "商品说明" labeled value (also used for dual-source check)
    var goodsMerchant = ""
    for ((idx, line) in lines.withIndex()) {
        if (line == "商品" || line == "商品说明") {
            val next = lines.getOrNull(idx + 1)?.trim().orEmpty()
            if (!isInvalidMerchant(next)) {
                goodsMerchant = next
                break
            }
        } else if (line.startsWith("商品 ") || line.startsWith("商品说明 ")) {
            val v = line.removePrefix("商品说明").removePrefix("商品").trim()
            if (!isInvalidMerchant(v)) {
                goodsMerchant = v
                break
            }
        }
    }
    if (merchant.isBlank() && goodsMerchant.isNotBlank()) {
        merchant = goodsMerchant
    } else if (merchant.isNotBlank() && goodsMerchant.isNotBlank() && merchant != goodsMerchant) {
        val commonChars = merchant.toSet().intersect(goodsMerchant.toSet()).size
        if (commonChars >= 2 && goodsMerchant.length >= merchant.length) {
            merchant = goodsMerchant
        }
    }

    // Strategy 3: First clean non-garbage line
    if (merchant.isBlank()) {
        merchant = lines.firstOrNull { !isInvalidMerchant(it) }.orEmpty()
    }

    // Alipay category hint (e.g. "餐饮美食")
    var hintCat = ""
    if (full.contains("餐饮美食") || full.contains("下馆子") || full.contains("三餐")) {
        hintCat = "餐饮美食"
    } else if (full.contains("交通出行")) {
        hintCat = "交通出行"
    } else if (full.contains("日用百货")) {
        hintCat = "日用百货"
    }

    return OcrResult(
        amount = amount,
        merchant = merchant,
        date = date,
        method = method,
        type = type,
        hintCategory = hintCat
    )
}
