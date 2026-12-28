package com.beestudent.ledger

import android.app.TimePickerDialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

@Composable
fun CategoryIconTile(
    iconKey: String,
    baseColor: Color,
    size: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    cornerRadius: Dp = 13.dp,
    customStrokes: String = ""
) {
    val c = LocalLedgerColors.current
    val bg = categoryTileBg(baseColor, c.isDark)
    val fg = categoryTileFg(baseColor, c.isDark)
    val ring = categoryTileRing(baseColor, c.isDark)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bg)
            .border(1.dp, ring, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        if (customStrokes.isNotBlank()) {
            val parsedStrokes = remember(customStrokes) { parseIconStrokes(customStrokes) }
            Canvas(modifier = Modifier.size(iconSize)) {
                val strokeStyle = Stroke(
                    width = 1.9.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                parsedStrokes.forEach { pts ->
                    if (pts.size == 1) {
                        drawCircle(
                            color = fg,
                            radius = 1.4.dp.toPx(),
                            center = Offset(pts[0].x * this.size.width, pts[0].y * this.size.height)
                        )
                    } else if (pts.size >= 2) {
                        val path = Path()
                        path.moveTo(pts[0].x * this.size.width, pts[0].y * this.size.height)
                        for (i in 1 until pts.size) {
                            path.lineTo(pts[i].x * this.size.width, pts[i].y * this.size.height)
                        }
                        drawPath(path = path, color = fg, style = strokeStyle)
                    }
                }
            }
        } else {
            Icon(
                imageVector = resolveIcon(iconKey),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

fun encodeIconStrokes(strokes: List<List<Offset>>): String =
    strokes.filter { it.isNotEmpty() }.joinToString("|") { stroke ->
        stroke.joinToString(";") { pt ->
            String.format(Locale.US, "%.3f,%.3f", pt.x.coerceIn(0f, 1f), pt.y.coerceIn(0f, 1f))
        }
    }

fun parseIconStrokes(raw: String): List<List<Offset>> {
    if (raw.isBlank()) return emptyList()
    return raw.split("|").mapNotNull { seg ->
        val pts = seg.split(";").mapNotNull { pair ->
            val xy = pair.split(",")
            if (xy.size == 2) {
                val x = xy[0].toFloatOrNull()
                val y = xy[1].toFloatOrNull()
                if (x != null && y != null) Offset(x, y) else null
            } else null
        }
        if (pts.isNotEmpty()) pts else null
    }
}

@Composable
fun TicketPerforationDivider(notchColor: Color, dashColor: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
    ) {
        val midY = size.height / 2f
        val notchRadius = 8.dp.toPx()
        // Dashed tear line
        drawLine(
            color = dashColor,
            start = Offset(14.dp.toPx(), midY),
            end = Offset(size.width - 14.dp.toPx(), midY),
            strokeWidth = 1.4.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        )
        // Left & right semi-circle cutouts matching page background
        drawCircle(color = notchColor, radius = notchRadius, center = Offset(0f, midY))
        drawCircle(color = notchColor, radius = notchRadius, center = Offset(size.width, midY))
    }
}

@Composable
fun WelcomeSplashOverlay(onProgress: (Float) -> Unit = {}, onFinish: () -> Unit) {
    val c = LocalLedgerColors.current
    val slideProgress = remember { Animatable(0f) } // 0 = visible, 1 = slid up offscreen
    val contentAlpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var dismissed by remember { mutableStateOf(false) }

    fun dismiss() {
        if (dismissed) return
        dismissed = true
        scope.launch {
            slideProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
            onFinish()
        }
    }

    LaunchedEffect(slideProgress.value) {
        onProgress(slideProgress.value)
    }

    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        delay(1750)
        dismiss()
    }

    val emojis = remember {
        listOf("😆", "🥰", "✨", "🧋", "🍜", "💰", "🧾", "📚", "🎉", "🍰", "🚇", "🛍️")
    }
    val bgBase = if (c.isDark) Color(0xFF0B1120) else Color(0xFFF8FAF9)
    val blobAlpha = if (c.isDark) 0.24f else 0.34f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = -slideProgress.value * size.height * 1.04f
                alpha = 1f - slideProgress.value * 0.1f
            }
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(bgBase)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { dismiss() }
    ) {
        // Multi-theme Morandi radial gradient mesh (100% GPU native, zero blur cost)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centers = listOf(
                Pair(Offset(size.width * 0.1f, size.height * 0.12f), Color(0xFF648C70)),
                Pair(Offset(size.width * 0.9f, size.height * 0.22f), Color(0xFF4E7CC9)),
                Pair(Offset(size.width * 0.15f, size.height * 0.85f), Color(0xFFE6A2B0)),
                Pair(Offset(size.width * 0.88f, size.height * 0.88f), Color(0xFFF08C4B)),
                Pair(Offset(size.width * 0.5f, size.height * 0.48f), Color(0xFF9C8CD4))
            )
            centers.forEach { (pt, color) ->
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = blobAlpha), Color.Transparent),
                        center = pt,
                        radius = size.maxDimension * 0.52f
                    ),
                    center = pt,
                    radius = size.maxDimension * 0.52f
                )
            }
        }

        // iOS 16-inspired dense staggered Emoji Wallpaper
        Column(
            modifier = Modifier
                .fillMaxSize()
                .rotate(-10f)
                .scale(1.18f)
                .alpha(if (c.isDark) 0.19f else 0.24f),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            for (r in 0 until 13) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(x = if (r % 2 == 0) 0.dp else 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    for (col in 0 until 6) {
                        Text(
                            text = emojis[(r * 3 + col) % emojis.size],
                            fontSize = 24.sp
                        )
                    }
                }
            }
        }

        // Foreground greeting
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    alpha = contentAlpha.value
                    translationY = (1f - contentAlpha.value) * 28f
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.size(68.dp),
                shape = RoundedCornerShape(22.dp),
                color = c.brand.p700,
                shadowElevation = 10.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BrandReceiptPieLogo(
                        brandColor = c.brand.p700,
                        modifier = Modifier.size(54.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "欢迎使用简易账本 🥰",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "本地离线 · 轻盈记账 · 开心花钱 😆",
                fontSize = 12.sp,
                color = c.textSecondary
            )
        }
    }
}

@Composable
fun QuickSetupSheet(
    state: LedgerState,
    onDismiss: () -> Unit,
    onSave: (budgetMode: String, budget: Double, stages: List<BudgetStage>, carryoverMode: String, reminderEnabled: Boolean, reminderHour: Int, reminderMinute: Int) -> Unit
) {
    val c = LocalLedgerColors.current
    var bMode by remember { mutableStateOf("monthly") }
    var monthlyText by remember { mutableStateOf(state.budget.toInt().toString()) }
    var stage1Text by remember { mutableStateOf((state.budgetStages.getOrNull(0)?.amount ?: 1000.0).toInt().toString()) }
    var stage2Text by remember { mutableStateOf((state.budgetStages.getOrNull(1)?.amount ?: 1000.0).toInt().toString()) }
    var carryMode by remember { mutableStateOf(state.carryoverMode) }
    var remEnabled by remember { mutableStateOf(state.reminderEnabled) }
    val ctx = LocalContext.current
    var remHour by remember { mutableIntStateOf(state.reminderHour) }
    var remMinute by remember { mutableIntStateOf(state.reminderMinute) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.pageBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = c.brand.p500.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = if (c.isDark) Color.White else c.brand.p700,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("跳过", color = c.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 24.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("快速设置一下", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                    Text("按你的生活费节奏选好，之后随时都能在「设置」里调整", fontSize = 13.sp, color = c.textSecondary)
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("预算方式", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                    SegmentedPills(
                        options = listOf("monthly" to "固定月预算", "staged" to "分段发放"),
                        selected = bMode,
                        onSelect = { bMode = it }
                    )
                    if (bMode == "monthly") {
                        OutlinedTextField(
                            value = monthlyText,
                            onValueChange = { monthlyText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("每月生活费预算 (¥)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = stage1Text,
                                onValueChange = { stage1Text = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("1–15 号 (¥)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = stage2Text,
                                onValueChange = { stage2Text = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("16–31 号 (¥)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text("进入「设置 → 预算」后可继续添加或删减更多阶段", fontSize = 11.sp, color = c.textSecondary)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("上月结余是否结转到下月？", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                    SegmentedPills(
                        options = listOf("none" to "不结转", "positive" to "仅正结转", "all" to "正负都转"),
                        selected = carryMode,
                        onSelect = { carryMode = it }
                    )
                    Text(
                        when (carryMode) {
                            "positive" -> "省下的钱留到下月用，超支不扣除下月预算"
                            "all" -> "省下或超支都会累计滚入下月"
                            else -> "每月独立计算预算，简单清晰"
                        },
                        fontSize = 11.sp,
                        color = c.textSecondary
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("每天定时提醒记账吗？", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            Text("纯本地通知，零联网不耗电", fontSize = 11.sp, color = c.textSecondary)
                        }
                        Switch(checked = remEnabled, onCheckedChange = { remEnabled = it })
                    }
                    var showQuickTimePicker by remember { mutableStateOf(false) }
                    if (showQuickTimePicker) {
                        RoundedTimePickerDialog(
                            initialHour = remHour,
                            initialMinute = remMinute,
                            onDismiss = { showQuickTimePicker = false },
                            onConfirm = { h, min ->
                                remHour = h
                                remMinute = min
                                showQuickTimePicker = false
                            }
                        )
                    }
                    if (remEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.subtleBg)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    showQuickTimePicker = true
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("提醒时间", fontSize = 13.sp, color = c.textSecondary)
                            Text(
                                String.format(Locale.US, "%02d:%02d ›", remHour, remMinute),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (c.isDark) Color.White else c.brand.p700
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val m = monthlyText.toDoubleOrNull()?.takeIf { it > 0 } ?: 2000.0
                    val a1 = stage1Text.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 1000.0
                    val a2 = stage2Text.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 1000.0
                    val stages = listOf(
                        BudgetStage("st1", "1-15号", 1, 15, a1),
                        BudgetStage("st2", "16-31号", 16, 31, a2)
                    )
                    onSave(bMode, if (bMode == "staged") a1 + a2 else m, stages, carryMode, remEnabled, remHour, remMinute)
                },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.brand.p700),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("开始记账", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
            }
        }
    }
}

@Composable
fun SegmentedPills(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val c = LocalLedgerColors.current
    val density = LocalDensity.current
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    var rowWidthPx by remember { mutableIntStateOf(0) }
    val count = maxOf(1, options.size)
    val itemWidthDp = with(density) { (rowWidthPx.toFloat() / count).toDp() }
    val thumbOffset by animateDpAsState(
        targetValue = itemWidthDp * selectedIndex,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "pillThumb"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.subtleBg)
            .padding(4.dp)
            .onSizeChanged { rowWidthPx = it.width }
    ) {
        if (rowWidthPx > 0) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(itemWidthDp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.cardBg)
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            options.forEach { (key, label) ->
                val active = key == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(key) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) c.textPrimary else c.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Real native 120Hz snapping iOS-style Wheel Picker */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun WheelOptionSheet(
    title: String,
    options: List<String>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val c = LocalLedgerColors.current
    val safeInit = initialIndex.coerceIn(0, maxOf(0, options.lastIndex))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeInit)
    val fling = rememberSnapFlingBehavior(lazyListState = listState)
    val itemHeight = 40.dp

    val selectedIndex by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex.coerceIn(0, maxOf(0, options.lastIndex))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.cardBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) { Text("取消", color = c.textSecondary) }
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.textPrimary)
                TextButton(onClick = { onConfirm(selectedIndex) }) {
                    Text("完成", color = c.brand.p600, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight * 5)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.subtleBg)
                )
                LazyColumn(
                    state = listState,
                    flingBehavior = fling,
                    contentPadding = PaddingValues(vertical = itemHeight * 2),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(options) { idx, label ->
                        val active = idx == selectedIndex
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(itemHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = if (active) 17.sp else 15.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) c.textPrimary else c.textSecondary.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorSheet(
    state: LedgerState,
    editing: TransactionItem?,
    ocrPrefill: OcrResult?,
    onDismiss: () -> Unit,
    onRequestOcr: () -> Unit,
    onOpenCustomCat: (String) -> Unit,
    onSave: (TransactionItem, learnKeyword: String?) -> Unit,
    onDelete: (String) -> Unit
) {
    val c = LocalLedgerColors.current
    var txType by remember(editing, ocrPrefill) { mutableStateOf(ocrPrefill?.type ?: editing?.type ?: "expense") }
    var amountText by remember(editing, ocrPrefill) {
        mutableStateOf(
            when {
                ocrPrefill?.amount != null -> String.format(Locale.US, "%.2f", ocrPrefill.amount)
                editing != null -> if (editing.amount % 1.0 == 0.0) editing.amount.toInt().toString() else editing.amount.toString()
                else -> ""
            }
        )
    }
    var date by remember(editing, ocrPrefill) { mutableStateOf(ocrPrefill?.date ?: editing?.date ?: todayDateStr()) }
    var method by remember(editing, ocrPrefill) { mutableStateOf(ocrPrefill?.method ?: editing?.method ?: "微信支付") }
    var note by remember(editing, ocrPrefill) { mutableStateOf(ocrPrefill?.merchant ?: editing?.note ?: "") }
    val cats = remember(state.customCategories, txType) { getAllCategories(state, txType) }
    var selectedCat by remember(editing, ocrPrefill, txType) {
        mutableStateOf(
            when {
                ocrPrefill != null -> classifyMerchant("${ocrPrefill.merchant} ${ocrPrefill.hintCategory}", txType, state.learnedRules)
                editing != null && cats.any { it.name == editing.category } -> editing.category
                else -> cats.first().name
            }
        )
    }

    var showMethodMenu by remember { mutableStateOf(false) }
    var showCalendarDialog by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.cardBg,
        dragHandle = null,
        shape = RoundedCornerShape(0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (editing == null) "记一笔" else "编辑账单", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = c.textSecondary, modifier = Modifier.size(20.dp))
                }
            }

            // Restored dashed-border OCR screenshot upload showcase
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.brand.p500.copy(alpha = if (c.isDark) 0.14f else 0.08f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onRequestOcr
                    )
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRoundRect(
                        color = if (ocrPrefill != null) c.brand.p600 else c.dashedLine,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                        style = Stroke(
                            width = 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.brand.p500.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.ImageSearch,
                            contentDescription = null,
                            tint = if (c.isDark) Color.White else c.brand.p700,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (ocrPrefill != null) "已识别并填充账单" else "截图识别自动记账",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textPrimary
                        )
                        Text(
                            if (ocrPrefill != null) "可点此重新选择微信/支付宝/外卖截图" else "上传支付截图，离线自动识别金额、商户与分类",
                            fontSize = 11.sp,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("选图", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (c.isDark) c.brand.p500 else c.brand.p700)
                }
            }

            // Sliding Expense / Income Toggle
            val isExp = txType == "expense"
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.subtleBg)
                    .padding(4.dp)
            ) {
                val half = maxWidth / 2
                val offset by animateDpAsState(
                    targetValue = if (isExp) 0.dp else half,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    label = "typeSlider"
                )
                Box(
                    modifier = Modifier
                        .offset(x = offset)
                        .width(half)
                        .height(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isExp) Color(0xFFE11D48) else Color(0xFF059669))
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { txType = "expense" },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("支出", color = if (isExp) Color.White else c.textSecondary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { txType = "income" },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("收入", color = if (!isExp) Color.White else c.textSecondary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }

            // Amount Input + Quick Amount Row
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                placeholder = { Text("0.00") },
                prefix = { Text("¥ ", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = c.textSecondary) },
                textStyle = LocalTextStyle.current.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("8", "12", "18", "25", "50", "100").forEach { q ->
                    Surface(
                        onClick = { amountText = q },
                        shape = RoundedCornerShape(10.dp),
                        color = c.subtleBg,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "¥$q",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.textPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }
            }

            // Category Grid (Option B tiles)
            Text("选择分类", fontSize = 12.sp, color = c.textSecondary)
            val rows = (cats + listOf(null)).chunked(4)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { cat ->
                            if (cat == null) {
                                Surface(
                                    onClick = { onOpenCustomCat(txType) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = c.subtleBg.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, c.divider),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(c.subtleBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                                        }
                                        Text("自定义", fontSize = 11.sp, color = c.textSecondary)
                                    }
                                }
                            } else {
                                val active = cat.name == selectedCat
                                Surface(
                                    onClick = { selectedCat = cat.name },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (active) categoryTileBg(cat.color, c.isDark) else c.subtleBg.copy(alpha = 0.45f),
                                    border = if (active) BorderStroke(1.4.dp, cat.color.copy(alpha = 0.65f)) else null,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        CategoryIconTile(iconKey = cat.iconKey, baseColor = cat.color, size = 36.dp, iconSize = 18.dp, customStrokes = cat.customIconStrokes)
                                        Text(
                                            cat.name,
                                            fontSize = 11.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            color = if (active) c.textPrimary else c.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        repeat(4 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }

            // Date (mini-calendar popover) & Payment Method (compact anchored DropdownMenu)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    onClick = { showCalendarDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    color = c.subtleBg,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(date.replace("-", "/"), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(15.dp))
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { showMethodMenu = true },
                        shape = RoundedCornerShape(14.dp),
                        color = c.subtleBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(method, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                            Icon(Icons.Outlined.UnfoldMore, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                    MaterialTheme(
                        colorScheme = MaterialTheme.colorScheme,
                        shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(16.dp))
                    ) {
                    DropdownMenu(
                        expanded = showMethodMenu,
                        onDismissRequest = { showMethodMenu = false },
                        modifier = Modifier.background(c.cardBg)
                    ) {
                        PAYMENT_METHODS.forEach { opt ->
                            val selected = opt == method
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        opt,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) (if (c.isDark) Color.White else c.brand.p700) else c.textPrimary
                                    )
                                },
                                trailingIcon = if (selected) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null, tint = if (c.isDark) c.brand.p500 else c.brand.p700, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    method = opt
                                    showMethodMenu = false
                                }
                            )
                        }
                    }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（可选）") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (editing != null) {
                    OutlinedButton(
                        onClick = { onDelete(editing.id) },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, c.expenseRed.copy(alpha = 0.5f)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("删除", color = c.expenseRed, fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: return@Button
                        if (amt <= 0.0) return@Button
                        val item = TransactionItem(
                            id = editing?.id ?: java.util.UUID.randomUUID().toString().take(12),
                            type = txType,
                            amount = amt,
                            category = selectedCat,
                            date = date,
                            method = method,
                            note = note.trim()
                        )
                        val kw = if (editing != null && editing.category != selectedCat && note.trim().isNotEmpty()) note.trim() else null
                        onSave(item, kw)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.brand.p700),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("保存账单", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                }
            }
        }
    }

    if (showCalendarDialog) {
        MiniCalendarDialog(
            selectedDate = date,
            onDismiss = { showCalendarDialog = false },
            onSelect = { chosen ->
                date = chosen
                showCalendarDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomCategorySheet(
    state: LedgerState,
    initialType: String,
    onDismiss: () -> Unit,
    onAdd: (CustomCategory) -> Unit,
    onDelete: (String) -> Unit
) {
    val c = LocalLedgerColors.current
    var type by remember { mutableStateOf(initialType) }
    var name by remember { mutableStateOf("") }
    var iconKey by remember { mutableStateOf(CURATED_CUSTOM_ICONS.first()) }
    var iconSource by remember { mutableStateOf("preset") } // "preset" | "draw"
    var colorHex by remember { mutableStateOf(MORANDI_COLOR_CHOICES.first()) }
    val drawnStrokes = remember { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.cardBg,
        dragHandle = null,
        shape = RoundedCornerShape(0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("自定义分类", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = c.textSecondary, modifier = Modifier.size(20.dp))
                }
            }
            SegmentedPills(
                options = listOf("expense" to "支出分类", "income" to "收入分类"),
                selected = type,
                onSelect = { type = it }
            )
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 8) name = it },
                label = { Text("分类名（如：健身、宠物、社团）") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            SegmentedPills(
                options = listOf("preset" to "精选图标", "draw" to "手绘图标"),
                selected = iconSource,
                onSelect = { iconSource = it }
            )
            val previewCol = parseHexColor(colorHex)
            if (iconSource == "preset") {
                val iconRows = CURATED_CUSTOM_ICONS.chunked(6)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    iconRows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { key ->
                                val active = key == iconKey
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) categoryTileBg(previewCol, c.isDark) else c.subtleBg)
                                        .border(
                                            width = if (active) 1.5.dp else 0.dp,
                                            color = if (active) previewCol else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { iconKey = key },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = resolveIcon(key),
                                        contentDescription = null,
                                        tint = if (active) categoryTileFg(previewCol, c.isDark) else c.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(c.subtleBg)
                            .border(1.2.dp, c.dashedLine, RoundedCornerShape(18.dp))
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { pos ->
                                        activeStroke = listOf(Offset((pos.x / size.width).coerceIn(0f, 1f), (pos.y / size.height).coerceIn(0f, 1f)))
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val pt = Offset((change.position.x / size.width).coerceIn(0f, 1f), (change.position.y / size.height).coerceIn(0f, 1f))
                                        activeStroke = activeStroke + pt
                                    },
                                    onDragEnd = {
                                        if (activeStroke.isNotEmpty()) {
                                            drawnStrokes.add(activeStroke)
                                            activeStroke = emptyList()
                                        }
                                    },
                                    onDragCancel = { activeStroke = emptyList() }
                                )
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                            val st = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            val drawColor = categoryTileFg(previewCol, c.isDark)
                            (drawnStrokes + listOfNotNull(activeStroke.takeIf { it.isNotEmpty() })).forEach { pts ->
                                if (pts.size == 1) {
                                    drawCircle(drawColor, radius = 2.4.dp.toPx(), center = Offset(pts[0].x * this.size.width, pts[0].y * this.size.height))
                                } else {
                                    val path = Path()
                                    path.moveTo(pts[0].x * this.size.width, pts[0].y * this.size.height)
                                    for (i in 1 until pts.size) {
                                        path.lineTo(pts[i].x * this.size.width, pts[i].y * this.size.height)
                                    }
                                    drawPath(path, drawColor, style = st)
                                }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.Start) {
                        Text("在左侧方格里随手画", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        val liveEncoded = encodeIconStrokes(drawnStrokes + listOfNotNull(activeStroke.takeIf { it.isNotEmpty() }))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("预览", fontSize = 11.sp, color = c.textSecondary)
                            CategoryIconTile(iconKey = iconKey, baseColor = previewCol, size = 38.dp, iconSize = 20.dp, customStrokes = liveEncoded)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { if (drawnStrokes.isNotEmpty()) drawnStrokes.removeAt(drawnStrokes.lastIndex) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) { Text("撤销", fontSize = 11.sp) }
                            OutlinedButton(
                                onClick = { drawnStrokes.clear(); activeStroke = emptyList() },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) { Text("清空", fontSize = 11.sp) }
                        }
                    }
                }
            }
            Text("选择颜色", fontSize = 12.sp, color = c.textSecondary)
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                MORANDI_COLOR_CHOICES.forEach { hex ->
                    val col = parseHexColor(hex)
                    val active = hex == colorHex
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(if (active) 2.5.dp else 0.dp, if (active) c.textPrimary else Color.Transparent, CircleShape)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { colorHex = hex }
                    )
                }
            }
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        val strokesStr = if (iconSource == "draw" && drawnStrokes.isNotEmpty()) encodeIconStrokes(drawnStrokes) else ""
                        onAdd(CustomCategory(type = type, name = trimmed, iconKey = iconKey, colorHex = colorHex, customIconStrokes = strokesStr))
                        name = ""
                        drawnStrokes.clear()
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.brand.p700),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text("添加分类", color = Color.White, fontWeight = FontWeight.Bold)
            }

            val existing = state.customCategories.filter { it.type == type }
            if (existing.isNotEmpty()) {
                Text("已添加", fontSize = 12.sp, color = c.textSecondary)
                existing.forEach { cat ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.subtleBg).padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CategoryIconTile(cat.iconKey, parseHexColor(cat.colorHex), size = 32.dp, iconSize = 16.dp, customStrokes = cat.customIconStrokes)
                            Text(cat.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.textPrimary)
                        }
                        TextButton(onClick = { onDelete(cat.id) }) {
                            Text("删除", color = c.expenseRed, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MiniCalendarDialog(
    selectedDate: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val c = LocalLedgerColors.current
    val parsed = remember(selectedDate) {
        val parts = selectedDate.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull()
        val m = parts.getOrNull(1)?.toIntOrNull()
        val now = Calendar.getInstance()
        Pair(y ?: now.get(Calendar.YEAR), ((m ?: (now.get(Calendar.MONTH) + 1)) - 1).coerceIn(0, 11))
    }
    var dispYear by remember { mutableIntStateOf(parsed.first) }
    var dispMonth by remember { mutableIntStateOf(parsed.second) }

    val firstCal = remember(dispYear, dispMonth) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, dispYear)
            set(Calendar.MONTH, dispMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val startWeekday = firstCal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sun
    val daysInMonth = firstCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val today = remember { todayDateStr() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = c.cardBg,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth().widthIn(min = 310.dp, max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (dispMonth == 0) { dispMonth = 11; dispYear-- } else dispMonth--
                    }) {
                        Icon(Icons.Outlined.ChevronLeft, contentDescription = "上月", tint = c.textPrimary)
                    }
                    Text(
                        "${dispYear}年${dispMonth + 1}月",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary
                    )
                    IconButton(onClick = {
                        if (dispMonth == 11) { dispMonth = 0; dispYear++ } else dispMonth++
                    }) {
                        Icon(Icons.Outlined.ChevronRight, contentDescription = "下月", tint = c.textPrimary)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("日", "一", "二", "三", "四", "五", "六").forEach { w ->
                        Text(
                            w,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val cells = List(startWeekday) { 0 } + (1..daysInMonth).toList()
                val weekRows = cells.chunked(7)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    weekRows.forEach { week ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 0 until 7) {
                                val day = week.getOrElse(i) { 0 }
                                if (day == 0) {
                                    Spacer(modifier = Modifier.weight(1f).height(42.dp))
                                } else {
                                    val dateStr = String.format(Locale.US, "%04d-%02d-%02d", dispYear, dispMonth + 1, day)
                                    val isSel = dateStr == selectedDate
                                    val isToday = dateStr == today
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    isSel -> c.brand.p700
                                                    isToday -> c.brand.p500.copy(alpha = 0.16f)
                                                    else -> c.subtleBg.copy(alpha = 0.5f)
                                                }
                                            )
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) { onSelect(dateStr) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            day.toString(),
                                            fontSize = 13.sp,
                                            fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSel) Color.White else c.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { onSelect(today) }) {
                        Text("今天", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.brand.p600)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("取消", fontSize = 12.sp, color = c.textSecondary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoundedTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val c = LocalLedgerColors.current
    val state = rememberTimePickerState(
        initialHour = initialHour.coerceIn(0, 23),
        initialMinute = initialMinute.coerceIn(0, 59),
        is24Hour = true
    )
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = c.cardBg,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "选择每日提醒时间",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary
                )
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = c.subtleBg,
                        selectorColor = c.brand.p700,
                        containerColor = c.cardBg,
                        periodSelectorSelectedContainerColor = c.brand.p500.copy(alpha = 0.2f),
                        timeSelectorSelectedContainerColor = c.brand.p500.copy(alpha = 0.18f),
                        timeSelectorUnselectedContainerColor = c.subtleBg,
                        timeSelectorSelectedContentColor = if (c.isDark) Color.White else c.brand.p700,
                        timeSelectorUnselectedContentColor = c.textPrimary,
                        clockDialSelectedContentColor = Color.White,
                        clockDialUnselectedContentColor = c.textPrimary
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("取消", color = c.textSecondary, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { onConfirm(state.hour, state.minute) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.brand.p700),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("确定", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}


private fun formatCompactNet(v: Double): String {
    val abs = kotlin.math.abs(v)
    val sign = if (v > 0) "+" else if (v < 0) "-" else ""
    return if (abs >= 1000.0) {
        val k = abs / 1000.0
        val txt = if (k >= 10.0) String.format(Locale.US, "%.0fk", k) else String.format(Locale.US, "%.1fk", k)
        sign + txt
    } else if (abs >= 100.0) {
        sign + String.format(Locale.US, "%.0f", abs)
    } else {
        val txt = if (abs % 1.0 == 0.0) String.format(Locale.US, "%.0f", abs) else String.format(Locale.US, "%.1f", abs)
        sign + txt
    }
}

@Composable
fun CalendarLedgerSheet(
    transactions: List<TransactionItem>,
    initialYear: Int,
    initialMonth: Int,
    onDismiss: () -> Unit,
    onSelectMonth: (Int, Int) -> Unit,
    onEditTx: (TransactionItem) -> Unit
) {
    val c = LocalLedgerColors.current
    var calYear by remember(initialYear) { mutableIntStateOf(initialYear) }
    var calMonth by remember(initialMonth) { mutableIntStateOf(initialMonth) }
    val todayCal = remember { Calendar.getInstance() }
    val todayStr = remember {
        String.format(
            Locale.US, "%04d-%02d-%02d",
            todayCal.get(Calendar.YEAR),
            todayCal.get(Calendar.MONTH) + 1,
            todayCal.get(Calendar.DAY_OF_MONTH)
        )
    }
    var selectedDate by remember(initialYear, initialMonth) {
        mutableStateOf(
            if (initialYear == todayCal.get(Calendar.YEAR) && initialMonth == todayCal.get(Calendar.MONTH)) {
                todayStr
            } else {
                String.format(Locale.US, "%04d-%02d-01", initialYear, initialMonth + 1)
            }
        )
    }

    val monthKey = String.format(Locale.US, "%04d-%02d", calYear, calMonth + 1)
    val monthTx = remember(transactions, monthKey) {
        transactions.filter { it.date.startsWith(monthKey) }
    }
    val monthIncome = remember(monthTx) { monthTx.filter { it.type == "income" }.sumOf { it.amount } }
    val monthExpense = remember(monthTx) { monthTx.filter { it.type == "expense" }.sumOf { it.amount } }
    val monthNet = monthIncome - monthExpense

    val dailyNetMap = remember(monthTx) {
        val m = HashMap<Int, Double>()
        monthTx.forEach { t ->
            val d = t.date.drop(8).take(2).toIntOrNull() ?: return@forEach
            val delta = if (t.type == "income") t.amount else -t.amount
            m[d] = (m[d] ?: 0.0) + delta
        }
        m
    }
    val dailyHasTx = remember(monthTx) {
        monthTx.mapNotNull { it.date.drop(8).take(2).toIntOrNull() }.toSet()
    }

    val firstDow = remember(calYear, calMonth) {
        Calendar.getInstance().apply { set(calYear, calMonth, 1) }.get(Calendar.DAY_OF_WEEK) - 1 // 0=Sun
    }
    val maxDay = remember(calYear, calMonth) {
        Calendar.getInstance().apply { set(calYear, calMonth, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val selectedDayTx = remember(monthTx, selectedDate) {
        monthTx.filter { it.date == selectedDate }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = c.cardBg,
            tonalElevation = 0.dp,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = {
                                if (calMonth == 0) { calYear--; calMonth = 11 } else calMonth--
                                onSelectMonth(calYear, calMonth)
                                selectedDate = String.format(Locale.US, "%04d-%02d-01", calYear, calMonth + 1)
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "上月", tint = c.textSecondary)
                        }
                        Text(
                            "${calYear}年${calMonth + 1}月",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.textPrimary
                        )
                        IconButton(
                            onClick = {
                                if (calMonth == 11) { calYear++; calMonth = 0 } else calMonth++
                                onSelectMonth(calYear, calMonth)
                                selectedDate = String.format(Locale.US, "%04d-%02d-01", calYear, calMonth + 1)
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "下月", tint = c.textSecondary)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = c.textSecondary)
                    }
                }

                // Month Summary Strip
                Surface(shape = RoundedCornerShape(16.dp), color = c.subtleBg, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("月收入", fontSize = 10.sp, color = c.textSecondary)
                            Text("+${formatMoney(monthIncome)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.incomeGreen, maxLines = 1)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("月支出", fontSize = 10.sp, color = c.textSecondary)
                            Text("-${formatMoney(monthExpense)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.expenseRed, maxLines = 1)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("月净收支", fontSize = 10.sp, color = c.textSecondary)
                            Text(
                                (if (monthNet > 0) "+" else if (monthNet < 0) "-" else "") + formatMoney(kotlin.math.abs(monthNet)),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (monthNet >= 0) c.incomeGreen else c.expenseRed,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Weekday Labels
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("日", "一", "二", "三", "四", "五", "六").forEach { w ->
                        Text(
                            w,
                            fontSize = 11.sp,
                            color = c.textSecondary,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Calendar Grid
                val totalCells = firstDow + maxDay
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            for (col in 0 until 7) {
                                val cellIndex = r * 7 + col
                                val day = cellIndex - firstDow + 1
                                if (day !in 1..maxDay) {
                                    Box(modifier = Modifier.weight(1f).height(46.dp))
                                } else {
                                    val dateStr = String.format(Locale.US, "%04d-%02d-%02d", calYear, calMonth + 1, day)
                                    val isSel = dateStr == selectedDate
                                    val isToday = dateStr == todayStr
                                    val hasTx = day in dailyHasTx
                                    val netVal = dailyNetMap[day] ?: 0.0
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    isSel -> c.brand.p600.copy(alpha = if (c.isDark) 0.28f else 0.14f)
                                                    isToday -> c.subtleBg
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .border(
                                                width = if (isSel) 1.5.dp else if (isToday) 1.dp else 0.dp,
                                                color = when {
                                                    isSel -> c.brand.p600
                                                    isToday -> c.brand.p500.copy(alpha = 0.5f)
                                                    else -> Color.Transparent
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) { selectedDate = dateStr },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                "$day",
                                                fontSize = 12.sp,
                                                fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSel) (if (c.isDark) Color.White else c.brand.p700) else c.textPrimary
                                            )
                                            if (hasTx) {
                                                Text(
                                                    formatCompactNet(netVal),
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = when {
                                                        netVal > 0 -> c.incomeGreen
                                                        netVal < 0 -> c.expenseRed
                                                        else -> c.textSecondary
                                                    },
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = c.divider)

                // Selected Day Transactions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${selectedDate.drop(5).replace("-", "月")}日明细",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary
                    )
                    if (selectedDayTx.isNotEmpty()) {
                        val dNet = selectedDayTx.sumOf { if (it.type == "income") it.amount else -it.amount }
                        Text(
                            "净 ${if (dNet > 0) "+" else if (dNet < 0) "-" else ""}${formatMoney(kotlin.math.abs(dNet))}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (dNet >= 0) c.incomeGreen else c.expenseRed
                        )
                    }
                }

                if (selectedDayTx.isEmpty()) {
                    Text(
                        "当天暂无账单记录",
                        fontSize = 12.sp,
                        color = c.textSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        selectedDayTx.forEach { tx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.subtleBg)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        onDismiss()
                                        onEditTx(tx)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        tx.note.ifBlank { tx.category },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${tx.category} · ${tx.method}",
                                        fontSize = 10.sp,
                                        color = c.textSecondary
                                    )
                                }
                                Text(
                                    (if (tx.type == "income") "+" else "-") + formatMoney(tx.amount),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tx.type == "income") c.incomeGreen else c.expenseRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class GuideFeatureItem(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val accent: Color,
    val title: String,
    val tag: String,
    val desc: String
)

@Composable
fun FeatureGuideOverlay(
    isFirstLaunch: Boolean,
    onFinish: () -> Unit
) {
    val c = LocalLedgerColors.current
    val items = remember {
        listOf(
            GuideFeatureItem(
                icon = Icons.Outlined.VerifiedUser,
                accent = Color(0xFF5A9A78),
                title = "纯本地离线",
                tag = "零联网",
                desc = "无账号、无广告、无联网权限，数据只存在手机本地"
            ),
            GuideFeatureItem(
                icon = Icons.Outlined.Image,
                accent = Color(0xFF5A80B8),
                title = "导图识别",
                tag = "付款/收款",
                desc = "点「+」快速记一笔，或点搜索框旁的「导图」上传微信/支付宝截图识别"
            ),
            GuideFeatureItem(
                icon = Icons.Outlined.CalendarMonth,
                accent = Color(0xFF8E7DB8),
                title = "月历净收支",
                tag = "左滑删单",
                desc = "点右上角月份看日历净收支，左滑删单、点饼图看明细"
            ),
            GuideFeatureItem(
                icon = Icons.Outlined.Download,
                accent = Color(0xFFC98A54),
                title = "一键导入",
                tag = "自动同步",
                desc = "支持微信 xlsx / 支付宝 csv，改一次自动同步同商家历史"
            )
        )
    }

    val glowTop = lerp(c.brand.p500, Color.White, if (c.isDark) 0.15f else 0.35f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.pageBg)
    ) {
        // Soft Morandi ambient radial glow backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.brand.p500.copy(alpha = if (c.isDark) 0.34f else 0.24f), Color.Transparent),
                    center = Offset(size.width * 0.86f, size.height * 0.10f),
                    radius = size.width * 0.78f
                ),
                center = Offset(size.width * 0.86f, size.height * 0.10f),
                radius = size.width * 0.78f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowTop.copy(alpha = if (c.isDark) 0.20f else 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.26f),
                    radius = size.width * 0.68f
                ),
                center = Offset(size.width * 0.12f, size.height * 0.26f),
                radius = size.width * 0.68f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.brand.p700.copy(alpha = if (c.isDark) 0.22f else 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.55f, size.height * 0.92f),
                    radius = size.width * 0.85f
                ),
                center = Offset(size.width * 0.55f, size.height * 0.92f),
                radius = size.width * 0.85f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                // Top bar with skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.brand.p700),
                            contentAlignment = Alignment.Center
                        ) {
                            BrandReceiptPieLogo(brandColor = c.brand.p700, modifier = Modifier.size(30.dp))
                        }
                        Text("简易账本", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                    }
                    Surface(
                        onClick = onFinish,
                        shape = RoundedCornerShape(999.dp),
                        color = if (c.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
                    ) {
                        Text(
                            if (isFirstLaunch) "跳过" else "关闭",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "欢迎使用简易账本",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.textPrimary
                    )
                    Text(
                        "轻量、私密、为日常记账而设计",
                        fontSize = 13.sp,
                        color = c.textSecondary
                    )
                }

                // 4 Translucent Feature Cards (B-style)
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    items.forEach { item ->
                        val cardFill = if (c.isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.68f)
                        val cardStroke = if (c.isDark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.90f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(cardFill)
                                .border(1.dp, cardStroke, RoundedCornerShape(20.dp))
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(item.accent.copy(alpha = if (c.isDark) 0.24f else 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    item.icon,
                                    contentDescription = null,
                                    tint = if (c.isDark) lerp(item.accent, Color.White, 0.35f) else item.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        item.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.textPrimary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = item.accent.copy(alpha = if (c.isDark) 0.22f else 0.12f)
                                    ) {
                                        Text(
                                            item.tag,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (c.isDark) lerp(item.accent, Color.White, 0.4f) else item.accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    item.desc,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = c.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onFinish,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.brand.p700),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    if (isFirstLaunch) "开始使用" else "我知道了",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}
