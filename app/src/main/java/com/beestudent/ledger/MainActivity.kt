package com.beestudent.ledger

import android.Manifest
import android.app.TimePickerDialog
import android.content.ComponentName
import android.os.Build
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.hypot

class MainActivity : ComponentActivity() {
    private lateinit var store: LedgerStore
    private var pendingIconKey: String? = null
    private var appliedIconKey: String = "teal"

    private var onOcrPicked: ((Uri) -> Unit)? = null
    private var onBackupExportRequested: ((Uri) -> Unit)? = null
    private var onBackupImportRequested: ((Uri) -> Unit)? = null
    private var onCsvExportRequested: ((Uri) -> Unit)? = null
    private var onBillCsvImportRequested: ((Uri) -> Unit)? = null

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onOcrPicked?.invoke(uri)
    }
    private val createBackupLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onBackupExportRequested?.invoke(uri)
    }
    private val openBackupLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onBackupImportRequested?.invoke(uri)
    }
    private val createCsvLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) onCsvExportRequested?.invoke(uri)
    }
    private var onXlsxExportRequested: ((Uri) -> Unit)? = null
    private val createXlsxLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null) onXlsxExportRequested?.invoke(uri)
    }
    private val notifPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            Toast.makeText(this, "需要允许通知权限才能提醒", Toast.LENGTH_LONG).show()
        }
    }
    private val openBillCsvLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onBillCsvImportRequested?.invoke(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        store = LedgerStore(this)
        val initial = store.load()
        val isFresh = !store.hasExistingData() && !initial.welcomed
        val currentAlias = detectEnabledIconKey()
        appliedIconKey = currentAlias
        if (currentAlias != initial.themeColor) {
            pendingIconKey = initial.themeColor
        }

        setContent {
            var state by remember { mutableStateOf(initial) }
            var showWelcome by remember { mutableStateOf(true) }
            var splashProgress by remember { mutableFloatStateOf(0f) }
            var showFeatureGuide by remember { mutableStateOf(isFresh) }
            var guideInjectedSample by remember { mutableStateOf(false) }
            var showQuickSetup by remember { mutableStateOf(isFresh) }
            val setupLiftProgress = remember { Animatable(if (isFresh) 0f else 1f) }

            LaunchedEffect(Unit) {
                store.consumeLoadWarning()?.let { warn ->
                    Toast.makeText(this@MainActivity, warn, Toast.LENGTH_LONG).show()
                }
            }
            val guideTargets = remember { mutableStateMapOf<String, Rect>() }
            var requestedTab by remember { mutableStateOf<String?>(null) }
            var requestedTabNonce by remember { mutableIntStateOf(0) }
            var statsScrollTarget by remember { mutableIntStateOf(0) }
            var statsScrollNonce by remember { mutableIntStateOf(0) }
            val scope = rememberCoroutineScope()

            fun updateState(newState: LedgerState) {
                state = newState
                store.save(newState) { errMsg ->
                    runOnUiThread {
                        Toast.makeText(this@MainActivity, errMsg, Toast.LENGTH_LONG).show()
                    }
                }
                if (newState.themeColor != appliedIconKey) {
                    pendingIconKey = newState.themeColor
                }
            }

            fun liftSetupCard(launchGuide: Boolean) {
                if (launchGuide) {
                    if (state.transactions.isEmpty()) {
                        guideInjectedSample = true
                        updateState(state.copy(transactions = buildSampleTransactions(), isSample = true))
                    }
                    showFeatureGuide = true
                    requestedTab = "home"
                    requestedTabNonce++
                }
                scope.launch {
                    setupLiftProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 200f)
                    )
                    showQuickSetup = false
                }
            }

            SimpleLedgerTheme(themeMode = state.themeMode, themeColorKey = state.themeColor) {
                val rootColors = LocalLedgerColors.current
                Box(modifier = Modifier.fillMaxSize().background(rootColors.pageBg)) {
                    val p = setupLiftProgress.value.coerceIn(0f, 1.15f)
                    val pClamped = p.coerceIn(0f, 1f)
                    var appBoxCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val splashSettle = if (showWelcome) (1.045f - 0.045f * splashProgress.coerceIn(0f, 1f)) else 1f
                                val sc = (0.95f + 0.05f * p) * splashSettle
                                scaleX = sc
                                scaleY = sc
                                translationY = (1f - p) * 20.dp.toPx()
                                shape = RoundedCornerShape(((1f - pClamped) * 28f).dp)
                                clip = showQuickSetup && pClamped < 0.999f
                            }
                            .onGloballyPositioned { coords ->
                                appBoxCoords = coords
                            }
                    ) {
                        SimpleLedgerApp(
                        state = state,
                        onUpdateState = ::updateState,
                        onLaunchOcrPicker = { cb ->
                            onOcrPicked = cb
                            pickImageLauncher.launch("image/*")
                        },
                        onLaunchExportJson = {
                            onBackupExportRequested = { uri ->
                                try {
                                    contentResolver.openOutputStream(uri)?.use { os ->
                                        os.write(store.exportBackupJson(state).toByteArray(Charsets.UTF_8))
                                    }
                                    Toast.makeText(this@MainActivity, "备份已导出", Toast.LENGTH_SHORT).show()
                                } catch (_: Exception) {
                                    Toast.makeText(this@MainActivity, "导出失败", Toast.LENGTH_SHORT).show()
                                }
                            }
                            createBackupLauncher.launch("简易账本备份_${todayDateStr()}.json")
                        },
                        onLaunchImportJson = {
                            onBackupImportRequested = { uri ->
                                try {
                                    val raw = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.readText() ?: ""
                                    val imported = store.importBackupJson(raw, state)
                                    updateState(imported)
                                    Toast.makeText(this@MainActivity, "已导入 ${imported.transactions.size} 条账单", Toast.LENGTH_SHORT).show()
                                } catch (_: Exception) {
                                    Toast.makeText(this@MainActivity, "备份文件格式不正确", Toast.LENGTH_SHORT).show()
                                }
                            }
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onLaunchExportCsv = {
                            onCsvExportRequested = { uri ->
                                try {
                                    contentResolver.openOutputStream(uri)?.use { os ->
                                        os.write(store.exportCsv(state).toByteArray(Charsets.UTF_8))
                                    }
                                    Toast.makeText(this@MainActivity, "CSV 账单已导出", Toast.LENGTH_SHORT).show()
                                } catch (_: Exception) {
                                    Toast.makeText(this@MainActivity, "导出失败", Toast.LENGTH_SHORT).show()
                                }
                            }
                            createCsvLauncher.launch("简易账本账单_${todayDateStr()}.csv")
                        },
                        onLaunchExportXlsx = {
                            onXlsxExportRequested = { uri ->
                                try {
                                    contentResolver.openOutputStream(uri)?.use { os ->
                                        os.write(store.exportXlsx(state))
                                    }
                                    Toast.makeText(this@MainActivity, "Excel (.xlsx) 账单已导出", Toast.LENGTH_SHORT).show()
                                } catch (_: Exception) {
                                    Toast.makeText(this@MainActivity, "导出失败", Toast.LENGTH_SHORT).show()
                                }
                            }
                            createXlsxLauncher.launch("简易账本账单_${todayDateStr()}.xlsx")
                        },
                        onLaunchImportCsv = {
                            onBillCsvImportRequested = { uri ->
                                try {
                                    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                                    val (updated, count) = store.importBillFile(bytes, state)
                                    if (count > 0) {
                                        updateState(updated)
                                        Toast.makeText(this@MainActivity, "成功导入 $count 条账单", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(this@MainActivity, "未识别到新账单（支持微信 XLSX 与支付宝 CSV）", Toast.LENGTH_SHORT).show()
                                    }
                                } catch (_: Exception) {
                                    Toast.makeText(this@MainActivity, "导入失败，请选择微信 XLSX 或支付宝 CSV 文件", Toast.LENGTH_SHORT).show()
                                }
                            }
                            openBillCsvLauncher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                        },
                        onReclassifyAll = {
                            val (updated, count) = store.reclassifyAll(state)
                            updateState(updated)
                            count
                        },
                        onRequestNotifPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onReplayWelcome = {
                            scope.launch { setupLiftProgress.snapTo(0f) }
                            showQuickSetup = true
                            showFeatureGuide = true
                            showWelcome = true
                        },
                        onOpenGuide = {
                            requestedTab = "home"
                            requestedTabNonce++
                            showFeatureGuide = true
                        },
                        externalTabRequest = requestedTab,
                        externalTabNonce = requestedTabNonce,
                        statsScrollTarget = statsScrollTarget,
                        statsScrollNonce = statsScrollNonce,
                        onGuideTarget = { key, targetCoords ->
                            val rootCoords = appBoxCoords
                            if (rootCoords != null && rootCoords.isAttached && targetCoords.isAttached) {
                                guideTargets[key] = rootCoords.localBoundingBoxOf(targetCoords, clipBounds = false)
                            }
                        }
                    )
                        // Spotlight guide shares the exact same coordinate space & rise animation as SimpleLedgerApp
                        if (showFeatureGuide) {
                            SpotlightGuideOverlay(
                                targets = guideTargets,
                                onSwitchTab = { tab ->
                                    requestedTab = tab
                                    requestedTabNonce++
                                },
                                onScrollStats = { idx ->
                                    statsScrollTarget = idx
                                    statsScrollNonce++
                                },
                                onFinish = {
                                    showFeatureGuide = false
                                    if (guideInjectedSample) {
                                        guideInjectedSample = false
                                        updateState(state.copy(transactions = emptyList(), isSample = false))
                                    }
                                    statsScrollTarget = 0
                                    statsScrollNonce++
                                    requestedTab = "home"
                                    requestedTabNonce++
                                }
                            )
                        }
                    }

                    if (showQuickSetup) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    // Full-width solid Apple-card lift upward — zero side gap, zero fade-out
                                    translationY = -setupLiftProgress.value * size.height * 1.06f
                                    shape = RoundedCornerShape(
                                        bottomStart = (setupLiftProgress.value.coerceIn(0f, 1f) * 28f).dp,
                                        bottomEnd = (setupLiftProgress.value.coerceIn(0f, 1f) * 28f).dp
                                    )
                                    clip = setupLiftProgress.value > 0.001f
                                }
                        ) {
                            QuickSetupSheet(
                                state = state,
                                onThemeModeChange = { mode -> updateState(state.copy(themeMode = mode)) },
                                onThemeColorChange = { colorKey -> updateState(state.copy(themeColor = colorKey)) },
                                onDismiss = {
                                    updateState(state.copy(welcomed = true))
                                    if (guideInjectedSample) {
                                        guideInjectedSample = false
                                        updateState(state.copy(transactions = emptyList(), isSample = false, welcomed = true))
                                    }
                                    liftSetupCard(launchGuide = false)
                                    showFeatureGuide = false
                                },
                                onSave = { budget, remEnabled, remHour, remMinute ->
                                    if (remEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    scheduleDailyReminder(this@MainActivity, remEnabled, remHour, remMinute)
                                    updateState(
                                        state.copy(
                                            budget = budget,
                                            reminderEnabled = remEnabled,
                                            reminderHour = remHour,
                                            reminderMinute = remMinute,
                                            welcomed = true
                                        )
                                    )
                                    liftSetupCard(launchGuide = true)
                                }
                            )
                        }
                    }

                    if (showWelcome) {
                        WelcomeSplashOverlay(
                            onProgress = { splashProgress = it },
                            onFinish = {
                                splashProgress = 1f
                                showWelcome = false
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        val target = pendingIconKey ?: return
        pendingIconKey = null
        if (target != appliedIconKey) {
            switchLauncherIcon(target)
            appliedIconKey = target
        }
    }

    private val iconAliases = listOf(
        "teal" to "com.beestudent.ledger.IconTeal",
        "blue" to "com.beestudent.ledger.IconBlue",
        "rose" to "com.beestudent.ledger.IconRose",
        "amber" to "com.beestudent.ledger.IconAmber",
        "violet" to "com.beestudent.ledger.IconViolet",
        "black" to "com.beestudent.ledger.IconBlack",
        "mint" to "com.beestudent.ledger.IconMint"
    )

    private fun detectEnabledIconKey(): String {
        val pm = packageManager
        for ((k, fqcn) in iconAliases) {
            val st = try {
                pm.getComponentEnabledSetting(ComponentName(packageName, fqcn))
            } catch (_: Exception) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            }
            if (st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return k
        }
        return "teal"
    }

    private fun switchLauncherIcon(key: String) {
        val pm = packageManager
        // Enable target alias FIRST so there is never a moment with zero launcher icons
        val targetFqcn = iconAliases.firstOrNull { it.first == key }?.second ?: iconAliases.first().second
        try {
            pm.setComponentEnabledSetting(
                ComponentName(packageName, targetFqcn),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        } catch (e: Exception) {
            Log.e("SimpleLedger", "Failed to enable icon alias: $targetFqcn", e)
        }
        iconAliases.forEach { (k, fqcn) ->
            if (k != key) {
                try {
                    pm.setComponentEnabledSetting(
                        ComponentName(packageName, fqcn),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                } catch (e: Exception) {
                    Log.e("SimpleLedger", "Failed to disable icon alias: $fqcn", e)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SimpleLedgerApp(
    state: LedgerState,
    onUpdateState: (LedgerState) -> Unit,
    onLaunchOcrPicker: (((Uri) -> Unit) -> Unit),
    onLaunchExportJson: () -> Unit,
    onLaunchImportJson: () -> Unit,
    onLaunchExportCsv: () -> Unit,
    onLaunchExportXlsx: () -> Unit,
    onLaunchImportCsv: () -> Unit,
    onReclassifyAll: () -> Int,
    onRequestNotifPermission: () -> Unit,
    onReplayWelcome: () -> Unit,
    onOpenGuide: () -> Unit,
    externalTabRequest: String? = null,
    externalTabNonce: Int = 0,
    statsScrollTarget: Int = 0,
    statsScrollNonce: Int = 0,
    onGuideTarget: (String, LayoutCoordinates) -> Unit = { _, _ -> }
) {
    val c = LocalLedgerColors.current
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val now = remember { Calendar.getInstance() }
    var viewYear by remember { mutableIntStateOf(now.get(Calendar.YEAR)) }
    var viewMonth by remember { mutableIntStateOf(now.get(Calendar.MONTH)) } // 0-based
    var activeTab by remember { mutableStateOf("home") }
    var homeScrolled by remember { mutableStateOf(false) }
    var statsScrolled by remember { mutableStateOf(false) }
    var settingsScrolled by remember { mutableStateOf(false) }
    val homeTopAlpha by animateFloatAsState(
        targetValue = if (homeScrolled) 1f else 0f,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "homeTopAlpha"
    )
    val statsTopAlpha by animateFloatAsState(
        targetValue = if (statsScrolled) 1f else 0f,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "statsTopAlpha"
    )
    val settingsTopAlpha by animateFloatAsState(
        targetValue = if (settingsScrolled) 1f else 0f,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "settingsTopAlpha"
    )
    val topBarFadeAlpha = when (activeTab) {
        "home" -> homeTopAlpha
        "stats" -> statsTopAlpha
        else -> settingsTopAlpha
    }
    var statsDetailTitle by remember { mutableStateOf<String?>(null) }
    var statsDetailItems by remember { mutableStateOf<List<TransactionItem>>(emptyList()) } // home | stats | settings
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") } // all | expense | income

    var showTxSheet by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionItem?>(null) }
    var ocrPrefill by remember { mutableStateOf<OcrResult?>(null) }
    var actionTargetTx by remember { mutableStateOf<TransactionItem?>(null) }
    var showCustomCatSheet by remember { mutableStateOf(false) }
    var showCalendarSheet by remember { mutableStateOf(false) }
    var budgetScrollTrigger by remember { mutableIntStateOf(0) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showClearSampleConfirm by remember { mutableStateOf(false) }
    var customCatType by remember { mutableStateOf("expense") }
    var bannerToast by remember { mutableStateOf<String?>(null) }
    var pendingUndoTx by remember { mutableStateOf<TransactionItem?>(null) }
    LaunchedEffect(bannerToast, pendingUndoTx) {
        if (bannerToast != null && bannerToast != "已删除" && pendingUndoTx != null) {
            pendingUndoTx = null
        }
        if (bannerToast != null) {
            delay(if (bannerToast == "已删除" && pendingUndoTx != null) 4500L else 2200L)
            bannerToast = null
            pendingUndoTx = null
        }
    }
    fun deleteTxWithUndo(tx: TransactionItem) {
        pendingUndoTx = tx
        onUpdateState(state.copy(transactions = state.transactions.filterNot { it.id == tx.id }))
        bannerToast = "已删除"
    }

    val monthKey = String.format(Locale.US, "%04d-%02d", viewYear, viewMonth + 1)
    val offsetSumByTarget = remember(state.transactions) {
        state.transactions
            .filter { it.type == "income" && it.offsetTargetId.isNotBlank() }
            .groupBy { it.offsetTargetId }
            .mapValues { e -> e.value.sumOf { it.amount } }
    }
    fun netExpense(t: TransactionItem): Double = maxOf(0.0, t.amount - (offsetSumByTarget[t.id] ?: 0.0))

    val monthTx = remember(state.transactions, monthKey) {
        state.transactions.filter { it.date.startsWith(monthKey) }
    }
    val expenseSum = remember(monthTx, offsetSumByTarget) { monthTx.filter { it.type == "expense" }.sumOf { netExpense(it) } }
    val incomeSum = remember(monthTx) { monthTx.filter { it.type == "income" && it.offsetTargetId.isBlank() }.sumOf { it.amount } }
    val balance = incomeSum - expenseSum
    val prevCarry = remember(state.transactions, viewYear, viewMonth, state.carryoverMode) {
        computeCarryover(state.transactions, viewYear, viewMonth, state.carryoverMode)
    }

    val lastDay = remember(viewYear, viewMonth) {
        val tmp = Calendar.getInstance()
        tmp.set(viewYear, viewMonth, 1)
        tmp.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val refDay = if (viewYear == now.get(Calendar.YEAR) && viewMonth == now.get(Calendar.MONTH)) now.get(Calendar.DAY_OF_MONTH) else 1

    val activeBudget: Double
    val activeUsed: Double
    val daysLeft: Int
    val budgetTitle: String
    if (state.budgetMode == "staged" && state.budgetStages.isNotEmpty()) {
        val monthMaxDay = Calendar.getInstance().apply {
            set(Calendar.YEAR, viewYear)
            set(Calendar.MONTH, viewMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
        val sortedStages = state.budgetStages.sortedBy { it.startDay }
        val stage = sortedStages.withIndex().firstOrNull { (i, st) ->
            val effEnd = if (i == sortedStages.lastIndex) monthMaxDay else minOf(st.endDay, monthMaxDay)
            refDay in st.startDay..effEnd
        }?.value ?: sortedStages.last()
        activeBudget = stage.amount
        activeUsed = monthTx.filter {
            it.type == "expense" && (it.date.drop(8).take(2).toIntOrNull() ?: 1) in stage.startDay..stage.endDay
        }.sumOf { netExpense(it) }
        daysLeft = maxOf(1, minOf(lastDay, stage.endDay) - refDay + 1)
        budgetTitle = "${stage.label} (${stage.startDay}–${minOf(lastDay, stage.endDay)}日)"
    } else {
        activeBudget = state.budget
        activeUsed = expenseSum
        daysLeft = if (viewYear == now.get(Calendar.YEAR) && viewMonth == now.get(Calendar.MONTH)) maxOf(1, lastDay - refDay + 1) else lastDay
        budgetTitle = "本月生活费预算"
    }
    val remaining = activeBudget - activeUsed
    val dailyAllow = if (remaining > 0) remaining / daysLeft else 0.0
    val pct = if (activeBudget > 0) (activeUsed / activeBudget).coerceIn(0.0, 1.0).toFloat() else 0f

    val filteredTx = remember(monthTx, state.transactions, searchQuery, typeFilter) {
        val q = searchQuery.trim().lowercase()
        val sourceList = if (q.isNotEmpty()) state.transactions else monthTx
        sourceList.filter { t ->
            (typeFilter == "all" || t.type == typeFilter) &&
                (q.isEmpty() || "${t.category} ${t.note} ${t.method} ${t.date}".lowercase().contains(q))
        }.sortedByDescending { it.date }
    }

    BackHandler(
        enabled = showTxSheet || showCustomCatSheet || actionTargetTx != null || statsDetailTitle != null || showCalendarSheet || activeTab != "home"
    ) {
        when {
            showCustomCatSheet -> showCustomCatSheet = false
            actionTargetTx != null -> actionTargetTx = null
            showTxSheet -> {
                showTxSheet = false
                editingTx = null
                ocrPrefill = null
            }
            statsDetailTitle != null -> {
                statsDetailTitle = null
                statsDetailItems = emptyList()
            }
            showCalendarSheet -> showCalendarSheet = false
            activeTab != "home" -> activeTab = "home"
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(c.pageBg)) {
        // Subtle theme-colored ambient radial glow backdrop (bg-ambient)
        val ambientGlow = lerp(c.brand.p500, Color.White, if (c.isDark) 0.18f else 0.32f)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.brand.p500.copy(alpha = if (c.isDark) 0.24f else 0.20f), Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.07f),
                    radius = size.width * 0.88f
                ),
                center = Offset(size.width * 0.82f, size.height * 0.07f),
                radius = size.width * 0.88f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ambientGlow.copy(alpha = if (c.isDark) 0.22f else 0.24f), Color.Transparent),
                    center = Offset(size.width * 0.10f, size.height * 0.25f),
                    radius = size.width * 0.70f
                ),
                center = Offset(size.width * 0.10f, size.height * 0.25f),
                radius = size.width * 0.70f
            )
        }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to c.pageBg.copy(alpha = 1.0f * topBarFadeAlpha),
                                0.68f to c.pageBg.copy(alpha = 0.96f * topBarFadeAlpha),
                                1.0f to Color.Transparent
                            )
                        )
                    )
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.brand.p700),
                        contentAlignment = Alignment.Center
                    ) {
                        BrandReceiptPieLogo(brandColor = c.brand.p700, modifier = Modifier.size(28.dp))
                    }
                    Text("简易账本", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = c.textPrimary)
                }
                if (activeTab != "settings") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = {
                            if (viewMonth == 0) { viewYear--; viewMonth = 11 } else viewMonth--
                        }) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "上月", tint = c.textSecondary, modifier = Modifier.size(19.dp))
                        }
                        Surface(
                            onClick = { showCalendarSheet = true },
                            shape = RoundedCornerShape(9.dp),
                            color = c.cardBg,
                            modifier = Modifier.onGloballyPositioned { coords ->
                                if (activeTab == "home") onGuideTarget("month", coords)
                            }
                        ) {
                            Text(
                                "${viewYear}年${viewMonth + 1}月",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(onClick = {
                            if (viewMonth == 11) { viewYear++; viewMonth = 0 } else viewMonth++
                        }) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "下月", tint = c.textSecondary, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
            }
        },
    ) { padding ->
        var visitedStats by remember { mutableStateOf(false) }
        var visitedSettings by remember { mutableStateOf(false) }
        LaunchedEffect(activeTab) {
            if (activeTab == "stats") visitedStats = true
            if (activeTab == "settings") visitedSettings = true
        }
        LaunchedEffect(externalTabNonce) {
            if (externalTabRequest != null) {
                activeTab = externalTabRequest
            }
        }
        val topContentPad = padding.calculateTopPadding()
        Box(modifier = Modifier.fillMaxSize()) {
            // Keep-alive tab stack: mounted once lazily, toggled on GPU layer with 0ms switch
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(if (activeTab == "home") 1f else 0f)
                    .graphicsLayer {
                        alpha = if (activeTab == "home") 1f else 0f
                        translationX = if (activeTab == "home") 0f else 100000f
                    }
            ) {
                val grouped = remember(filteredTx) { filteredTx.groupBy { it.date }.toSortedMap(compareByDescending { it }) }
                val homeListState = rememberLazyListState()
                val isHomeScrolled by remember {
                    derivedStateOf {
                        homeListState.firstVisibleItemIndex > 0 || homeListState.firstVisibleItemScrollOffset > 12
                    }
                }
                LaunchedEffect(isHomeScrolled) { homeScrolled = isHomeScrolled }
                LazyColumn(
                    state = homeListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topContentPad + 4.dp, bottom = 118.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                        // Budget Card (Digital Receipt: sculpted notches, directional gradient, paper sheen, dual-layer ambient shadow)
                        item {
                            val rp = remember(c.brand, c.isDark) { receiptPalette(c.brand, c.isDark) }
                            val rawRatio = if (activeBudget > 0) (activeUsed / activeBudget).toFloat() else 0f
                            val isOverBudget = activeBudget > 0 && rawRatio >= 1f
                            val overRatio = ((rawRatio - 1f) / 0.5f).coerceIn(0f, 1f) // 150% total spend = full overspend bar
                            val overBarColor = when (state.themeColor) {
                                "rose", "amber" -> Color(0xFFBE123C)
                                else -> if (c.isDark) Color(0xFFFB7185) else Color(0xFFDC2626)
                            }
                            val topLift by animateFloatAsState(
                                targetValue = if (isOverBudget) -5f else 0f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
                                label = "ticketTopLift"
                            )
                            val topRot by animateFloatAsState(
                                targetValue = if (isOverBudget) -1.2f else 0f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
                                label = "ticketTopRot"
                            )
                            val stubDrop by animateFloatAsState(
                                targetValue = if (isOverBudget) 2f else 0f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
                                label = "ticketStubDrop"
                            )
                            val stubRot by animateFloatAsState(
                                targetValue = if (isOverBudget) 0.5f else 0f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
                                label = "ticketStubRot"
                            )

                            val topShape = if (isOverBudget) {
                                RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 7.dp, bottomEnd = 7.dp)
                            } else {
                                TicketCutoutShape(
                                    topCorner = 18.dp,
                                    bottomCorner = 0.dp,
                                    notchRadius = 6.5.dp,
                                    notchYOffsetsPx = emptyList()
                                )
                            }
                            val stubShape = if (isOverBudget) {
                                RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                            } else {
                                RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                            }

                            var ticketNotchY by remember { mutableFloatStateOf(-1f) }
                            val intactShape = remember(ticketNotchY) {
                                TicketCutoutShape(
                                    topCorner = 18.dp,
                                    bottomCorner = 18.dp,
                                    notchRadius = 6.5.dp,
                                    notchYOffsetsPx = if (ticketNotchY > 0f) listOf(ticketNotchY) else emptyList()
                                )
                            }

                            val topBrush = remember(rp) {
                                Brush.linearGradient(
                                    colorStops = arrayOf(
                                        0.0f to rp.surfaceTopLeft,
                                        0.52f to rp.surfaceMid,
                                        1.0f to rp.surfaceBottomRight
                                    ),
                                    start = Offset.Zero,
                                    end = Offset.Infinite
                                )
                            }
                            val stubBrush = remember(rp) {
                                Brush.linearGradient(
                                    colorStops = arrayOf(
                                        0.0f to rp.stubTop,
                                        1.0f to rp.stubBottom
                                    ),
                                    start = Offset.Zero,
                                    end = Offset.Infinite
                                )
                            }

                            if (!isOverBudget) {
                                // Intact Digital Receipt: dual-layer soft ambient shadow + paper sheen + edge thickness + refined perforation seam
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            activeTab = "settings"
                                            budgetScrollTrigger++
                                        }
                                        .shadow(
                                            elevation = 12.dp,
                                            shape = intactShape,
                                            clip = false,
                                            ambientColor = rp.shadowAmbient,
                                            spotColor = rp.shadowAmbient
                                        )
                                        .shadow(
                                            elevation = 4.dp,
                                            shape = intactShape,
                                            clip = false,
                                            ambientColor = rp.shadowNear,
                                            spotColor = rp.shadowNear
                                        )
                                        .clip(intactShape)
                                        .background(topBrush)
                                        .drawWithContent {
                                            // Subtle matte top-left sheen (zero noise, zero harsh blotches)
                                            drawRect(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(
                                                        rp.sheenColor.copy(alpha = if (c.isDark) 0.10f else 0.15f),
                                                        Color.Transparent
                                                    ),
                                                    center = Offset(size.width * 0.16f, size.height * 0.10f),
                                                    radius = size.width * 0.82f
                                                )
                                            )
                                            drawContent()
                                            // Keep clean silhouette with dual-layer ambient shadow instead of abrupt edge bars
                                            // Fine hairline contour tracing the entire notched receipt silhouette
                                            val outline = intactShape.createOutline(size, layoutDirection, this)
                                            drawOutline(
                                                outline = outline,
                                                color = rp.edgeStroke,
                                                style = Stroke(width = 0.9.dp.toPx())
                                            )
                                        }
                                ) {
                                    ReceiptUpperContent(rp, viewYear, viewMonth, isOverBudget, remaining, daysLeft, dailyAllow, showDailyAllow = true, rawRatio = rawRatio)

                                    // Edge-to-edge perforation progress seam connecting left & right semicircle notches
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .onGloballyPositioned { coords ->
                                                val b = coords.boundsInParent()
                                                ticketNotchY = b.top + b.height / 2f
                                            }
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val cy = size.height / 2f
                                            val nr = 6.5.dp.toPx()
                                            // Subtle tonal shift below the tear line for folded stub depth
                                            drawRect(
                                                brush = stubBrush,
                                                topLeft = Offset(0f, cy),
                                                size = androidx.compose.ui.geometry.Size(size.width, size.height - cy)
                                            )
                                            // Refined dashed perforation track (edge-to-edge between notches)
                                            drawLine(
                                                color = rp.dashColor,
                                                start = Offset(nr * 0.85f, cy),
                                                end = Offset(size.width - nr * 0.85f, cy),
                                                strokeWidth = 1.2.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 7f), 0f)
                                            )
                                            // Crisp subtle progress fill along the perforation seam
                                            val usableW = (size.width - nr * 1.7f).coerceAtLeast(1f)
                                            val solidEnd = nr * 0.85f + usableW * pct.coerceIn(0f, 1f)
                                            if (pct > 0.005f) {
                                                drawLine(
                                                    color = rp.progressColor,
                                                    start = Offset(nr * 0.85f, cy),
                                                    end = Offset(solidEnd, cy),
                                                    strokeWidth = 2.2.dp.toPx(),
                                                    cap = StrokeCap.Round
                                                )
                                            }
                                            // Micro cut-edge inner rim highlight/shadow hugging left & right notches
                                            drawArc(
                                                color = rp.notchRimShadow,
                                                startAngle = -85f,
                                                sweepAngle = 85f,
                                                useCenter = false,
                                                topLeft = Offset(-nr - 0.5.dp.toPx(), cy - nr - 0.5.dp.toPx()),
                                                size = androidx.compose.ui.geometry.Size((nr + 0.5.dp.toPx()) * 2f, (nr + 0.5.dp.toPx()) * 2f),
                                                style = Stroke(width = 1.dp.toPx())
                                            )
                                            drawArc(
                                                color = rp.notchRimHighlight,
                                                startAngle = 0f,
                                                sweepAngle = 85f,
                                                useCenter = false,
                                                topLeft = Offset(-nr - 0.5.dp.toPx(), cy - nr - 0.5.dp.toPx()),
                                                size = androidx.compose.ui.geometry.Size((nr + 0.5.dp.toPx()) * 2f, (nr + 0.5.dp.toPx()) * 2f),
                                                style = Stroke(width = 1.dp.toPx())
                                            )
                                            drawArc(
                                                color = rp.notchRimShadow,
                                                startAngle = 180f,
                                                sweepAngle = 85f,
                                                useCenter = false,
                                                topLeft = Offset(size.width - nr - 0.5.dp.toPx(), cy - nr - 0.5.dp.toPx()),
                                                size = androidx.compose.ui.geometry.Size((nr + 0.5.dp.toPx()) * 2f, (nr + 0.5.dp.toPx()) * 2f),
                                                style = Stroke(width = 1.dp.toPx())
                                            )
                                            drawArc(
                                                color = rp.notchRimHighlight,
                                                startAngle = 95f,
                                                sweepAngle = 85f,
                                                useCenter = false,
                                                topLeft = Offset(size.width - nr - 0.5.dp.toPx(), cy - nr - 0.5.dp.toPx()),
                                                size = androidx.compose.ui.geometry.Size((nr + 0.5.dp.toPx()) * 2f, (nr + 0.5.dp.toPx()) * 2f),
                                                style = Stroke(width = 1.dp.toPx())
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(stubBrush)
                                    ) {
                                        ReceiptLowerContent(rp, expenseSum, incomeSum, balance, state.carryoverMode, prevCarry, topPad = 7.dp)
                                    }
                                }
                            } else {
                                // Torn apart Digital Receipt (>=100%): upper & lower halves separate slightly with dual-layer soft shadows
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp, bottom = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                translationY = topLift.dp.toPx()
                                                rotationZ = topRot
                                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.05f, 1f)
                                            }
                                            .shadow(
                                                elevation = 10.dp,
                                                shape = topShape,
                                                clip = false,
                                                ambientColor = rp.shadowAmbient,
                                                spotColor = rp.shadowAmbient
                                            )
                                            .shadow(
                                                elevation = 3.dp,
                                                shape = topShape,
                                                clip = false,
                                                ambientColor = rp.shadowNear,
                                                spotColor = rp.shadowNear
                                            )
                                            .clip(topShape)
                                            .background(topBrush)
                                            .drawWithContent {
                                                drawRect(
                                                    brush = Brush.radialGradient(
                                                        colors = listOf(
                                                            rp.sheenColor.copy(alpha = if (c.isDark) 0.10f else 0.15f),
                                                            Color.Transparent
                                                        ),
                                                        center = Offset(size.width * 0.16f, size.height * 0.15f),
                                                        radius = size.width * 0.80f
                                                    )
                                                )
                                                drawContent()

                                                val outline = topShape.createOutline(size, layoutDirection, this)
                                                drawOutline(outline = outline, color = rp.edgeStroke, style = Stroke(width = 0.9.dp.toPx()))
                                            }
                                    ) {
                                        ReceiptUpperContent(rp, viewYear, viewMonth, isOverBudget, remaining, daysLeft, dailyAllow, showDailyAllow = false, rawRatio = rawRatio)
                                    }

                                    // Overspend bar inside the torn gap (distinct crimson/coral color, 150% total = full)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .padding(horizontal = 4.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(c.textSecondary.copy(alpha = 0.16f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(overRatio.coerceAtLeast(0.05f))
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(overBarColor)
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                translationY = stubDrop.dp.toPx()
                                                rotationZ = stubRot
                                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.95f, 0f)
                                            }
                                            .shadow(
                                                elevation = 9.dp,
                                                shape = stubShape,
                                                clip = false,
                                                ambientColor = rp.shadowAmbient,
                                                spotColor = rp.shadowAmbient
                                            )
                                            .shadow(
                                                elevation = 3.dp,
                                                shape = stubShape,
                                                clip = false,
                                                ambientColor = rp.shadowNear,
                                                spotColor = rp.shadowNear
                                            )
                                            .clip(stubShape)
                                            .background(stubBrush)
                                            .drawWithContent {
                                                drawContent()

                                                val outline = stubShape.createOutline(size, layoutDirection, this)
                                                drawOutline(outline = outline, color = rp.edgeStroke, style = Stroke(width = 0.9.dp.toPx()))
                                            }
                                    ) {
                                        ReceiptLowerContent(rp, expenseSum, incomeSum, balance, state.carryoverMode, prevCarry, topPad = 9.dp)
                                    }
                                }
                            }
                        }

                        // Sample banner
                        if (state.isSample && state.transactions.isNotEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = c.brand.p600.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("当前为示例账单，方便体验", fontSize = 12.sp, color = c.textPrimary)
                                        Text(
                                            "清空重记",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = c.brand.p600,
                                            modifier = Modifier.clickable {
                                                showClearSampleConfirm = true
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Search + OCR row
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = c.cardBg,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Icon(Icons.Outlined.Search, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(17.dp))
                                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                            if (searchQuery.isEmpty()) {
                                                Text("搜索备注、分类、方式或日期", fontSize = 12.5.sp, color = c.textSecondary)
                                            }
                                            androidx.compose.foundation.text.BasicTextField(
                                                value = searchQuery,
                                                onValueChange = { searchQuery = it },
                                                singleLine = true,
                                                textStyle = androidx.compose.ui.text.TextStyle(
                                                    color = c.textPrimary,
                                                    fontSize = 12.5.sp
                                                ),
                                                cursorBrush = androidx.compose.ui.graphics.SolidColor(c.brand.p500),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(26.dp)) {
                                                Icon(Icons.Outlined.Close, contentDescription = "清除", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }

                            }
                        }

                        // Filter pills
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("all" to "全部", "expense" to "支出", "income" to "收入").forEach { (k, label) ->
                                    val active = typeFilter == k
                                    Surface(
                                        onClick = { typeFilter = k },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (active) c.brand.p500.copy(alpha = if (c.isDark) 0.24f else 0.14f) else c.cardBg
                                    ) {
                                        Text(
                                            label,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (active) (if (c.isDark) lerp(c.brand.p500, Color.White, 0.55f) else c.brand.p700) else c.textSecondary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Continuous Ticket Paper Sheet with Perforation Dividers
                        if (grouped.isEmpty()) {
                            item {
                                Surface(shape = RoundedCornerShape(24.dp), color = c.cardBg, modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 44.dp, horizontal = 20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val hasFilter = searchQuery.isNotBlank() || typeFilter != "all"
                                        Text(
                                            if (hasFilter) "没有匹配的账单" else "还没有账单记录",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = c.textPrimary
                                        )
                                        Text(
                                            if (hasFilter) "换个关键词或筛选条件试试" else "点击下方「+」记下第一笔",
                                            fontSize = 12.sp,
                                            color = c.textSecondary
                                        )
                                    }
                                }
                            }
                        } else {
                            item {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    var collapsingFirstDay by remember { mutableStateOf(false) }
                                    val lastIdx = grouped.entries.size - 1
                                    Column {
                                        grouped.entries.forEachIndexed { idx, (date, dayItems) ->
                                            key(date) {
                                            val isFirst = idx == 0
                                            val isLast = idx == lastIdx
                                            val dayShape = remember(isFirst, isLast) {
                                                TicketCutoutShape(
                                                    topCorner = if (isFirst) 26.dp else 0.dp,
                                                    bottomCorner = if (isLast) 26.dp else 0.dp,
                                                    notchRadius = 8.dp,
                                                    notchAtTopEdge = !isFirst,
                                                    notchAtBottomEdge = !isLast
                                                )
                                            }
                                            var isDaySlidingOut by remember(date, dayItems.size) { mutableStateOf(false) }
                                            var isDayHeightCollapsing by remember(date, dayItems.size) { mutableStateOf(false) }
                                            val daySlideProgress by animateFloatAsState(
                                                targetValue = if (isDaySlidingOut) 1f else 0f,
                                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                                                label = "daySlide"
                                            )
                                            AnimatedVisibility(
                                                visible = !isDayHeightCollapsing,
                                                exit = shrinkVertically(tween(durationMillis = 400, easing = FastOutSlowInEasing))
                                            ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .graphicsLayer {
                                                        translationX = -daySlideProgress * size.width * 1.05f
                                                        alpha = (1f - (daySlideProgress * 0.85f)).coerceIn(0f, 1f)
                                                    }
                                                    .clip(dayShape)
                                                    .background(c.cardBg)
                                            ) {
                                            if (idx > 0) {
                                                AnimatedVisibility(
                                                    visible = !(idx == 1 && collapsingFirstDay),
                                                    exit = fadeOut(tween(220)) + shrinkVertically(tween(260, easing = FastOutSlowInEasing))
                                                ) {
                                                    Canvas(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(2.dp)
                                                    ) {
                                                        drawLine(
                                                            color = c.dashedLine,
                                                            start = Offset(14.dp.toPx(), 1.dp.toPx()),
                                                            end = Offset(size.width - 14.dp.toPx(), 1.dp.toPx()),
                                                            strokeWidth = 1.4.dp.toPx(),
                                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                                        )
                                                    }
                                                }
                                            }
                                            val dayExp = dayItems.filter { it.type == "expense" }.sumOf { netExpense(it) }
                                            val dayInc = dayItems.filter { it.type == "income" && it.offsetTargetId.isBlank() }.sumOf { it.amount }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(formatFriendlyDate(date), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
                                                Text(
                                                    buildString {
                                                        if (dayInc > 0) append("收 ${formatMoney(dayInc)}  ")
                                                        if (dayExp > 0) append("支 ${formatMoney(dayExp)}")
                                                    }.trim(),
                                                    fontSize = 11.sp,
                                                    color = c.textSecondary.copy(alpha = 0.8f)
                                                )
                                            }
                                            dayItems.forEachIndexed { rIdx, tx ->
                                                key(tx.id) {
                                                    var isTearing by remember(tx.id) { mutableStateOf(false) }
                                                    val tearProgress by animateFloatAsState(
                                                        targetValue = if (isTearing) 1f else 0f,
                                                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                                                        label = "invoiceTear"
                                                    )
                                                    val rowScope = rememberCoroutineScope()
                                                    val currentTxId by rememberUpdatedState(tx.id)
                                                    val currentState by rememberUpdatedState(state)
                                                    val currentDaySize by rememberUpdatedState(dayItems.size)
                                                    val currentIdx by rememberUpdatedState(idx)
                                                    val dismissState = rememberSwipeToDismissBoxState(
                                                        confirmValueChange = { valNext ->
                                                            if (valNext == SwipeToDismissBoxValue.EndToStart && !isTearing && !isDaySlidingOut) {
                                                                if (currentDaySize == 1) {
                                                                    val isFirstDay = currentIdx == 0
                                                                    isDaySlidingOut = true
                                                                    if (isFirstDay) collapsingFirstDay = true
                                                                    rowScope.launch {
                                                                        delay(260)
                                                                        isDayHeightCollapsing = true
                                                                        delay(420)
                                                                        if (isFirstDay) collapsingFirstDay = false
                                                                        val removed = currentState.transactions.firstOrNull { it.id == currentTxId }
                                                                        onUpdateState(
                                                                            currentState.copy(
                                                                                transactions = currentState.transactions.filterNot { it.id == currentTxId }
                                                                            )
                                                                        )
                                                                        if (removed != null) {
                                                                            pendingUndoTx = removed
                                                                            bannerToast = "已删除"
                                                                        }
                                                                    }
                                                                    true
                                                                } else {
                                                                    isTearing = true
                                                                    rowScope.launch {
                                                                        delay(320)
                                                                        val removed = currentState.transactions.firstOrNull { it.id == currentTxId }
                                                                        onUpdateState(
                                                                            currentState.copy(
                                                                                transactions = currentState.transactions.filterNot { it.id == currentTxId }
                                                                            )
                                                                        )
                                                                        if (removed != null) {
                                                                            pendingUndoTx = removed
                                                                            bannerToast = "已删除"
                                                                        }
                                                                    }
                                                                    true
                                                                }
                                                            } else {
                                                                false
                                                            }
                                                        }
                                                    )
                                                    AnimatedVisibility(
                                                        visible = !isTearing,
                                                        exit = fadeOut(tween(260)) + shrinkVertically(tween(300, easing = FastOutSlowInEasing))
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.graphicsLayer {
                                                                translationX = -tearProgress * size.width * 0.65f
                                                                rotationZ = -tearProgress * 4.5f
                                                                alpha = 1f - tearProgress
                                                            }
                                                        ) {
                                                            SwipeToDismissBox(
                                                                state = dismissState,
                                                                enableDismissFromStartToEnd = false,
                                                                backgroundContent = {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .fillMaxSize()
                                                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                                                            .clip(RoundedCornerShape(16.dp))
                                                                            .background(c.expenseRed),
                                                                        contentAlignment = Alignment.CenterEnd
                                                                    ) {
                                                                        Icon(Icons.Outlined.Delete, contentDescription = "删除", tint = Color.White, modifier = Modifier.padding(end = 20.dp))
                                                                    }
                                                                },
                                                                content = {
                                                                    val meta = getCatMeta(state, tx.category, tx.type)
                                                                    Row(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .background(c.cardBg)
                                                                            .combinedClickable(
                                                                                onClick = {
                                                                                    editingTx = tx
                                                                                    ocrPrefill = null
                                                                                    showTxSheet = true
                                                                                },
                                                                                onLongClick = {
                                                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                                    actionTargetTx = tx
                                                                                }
                                                                            )
                                                                            .padding(horizontal = 16.dp, vertical = 11.dp),
                                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                                        verticalAlignment = Alignment.CenterVertically
                                                                    ) {
                                                                        Row(
                                                                            modifier = Modifier.weight(1f),
                                                                            verticalAlignment = Alignment.CenterVertically,
                                                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                                        ) {
                                                                            CategoryIconTile(meta.iconKey, meta.color, size = 34.dp, iconSize = 17.dp, cornerRadius = 11.dp, customStrokes = meta.customIconStrokes)
                                                                            Column {
                                                                                Text(tx.category, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                                                                Text(
                                                                                    run {
                                                                                        val baseSub = if (tx.note.isBlank()) tx.method else "${tx.note} · ${tx.method}"
                                                                                        val offsetAmt = if (tx.type == "expense") (offsetSumByTarget[tx.id] ?: 0.0) else 0.0
                                                                                        if (offsetAmt > 0.0) {
                                                                                            "$baseSub · 原 ${formatMoney(tx.amount)} 实付 ${formatMoney(maxOf(0.0, tx.amount - offsetAmt))}"
                                                                                        } else baseSub
                                                                                    },
                                                                                    fontSize = 11.sp,
                                                                                    color = c.textSecondary,
                                                                                    maxLines = 1,
                                                                                    overflow = TextOverflow.Ellipsis
                                                                                )
                                                                            }
                                                                        }
                                                                        Text(
                                                                            (if (tx.type == "income") "+" else "-") + formatMoney(tx.amount),
                                                                            fontSize = 14.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = if (tx.type == "income") c.incomeGreen else c.textPrimary
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            if (rIdx < dayItems.lastIndex) {
                                                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = c.divider)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            }
                                            }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
            }

            if (visitedStats) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (activeTab == "stats") 1f else 0f)
                        .graphicsLayer {
                            alpha = if (activeTab == "stats") 1f else 0f
                            translationX = if (activeTab == "stats") 0f else 100000f
                        }
                ) {
                    val monthExp = remember(monthTx) { monthTx.filter { it.type == "expense" } }
                    val catSums = remember(monthExp) {
                        monthExp
                            .groupBy { it.category }
                            .mapValues { e -> e.value.sumOf { netExpense(it) } }
                            .entries.sortedByDescending { it.value }
                    }
                    val totalExp = remember(catSums) { catSums.sumOf { it.value } }

                    val merchantSums = remember(monthExp) {
                        monthExp
                            .groupBy { normalizeMerchantName(it.note) }
                            .mapValues { e -> e.value.sumOf { netExpense(it) } to e.value.size }
                            .entries.sortedByDescending { it.value.first }
                    }

                    val statsListState = rememberLazyListState()
                    val isStatsScrolled by remember {
                        derivedStateOf {
                            statsListState.firstVisibleItemIndex > 0 || statsListState.firstVisibleItemScrollOffset > 12
                        }
                    }
                    LaunchedEffect(isStatsScrolled) { statsScrolled = isStatsScrolled }
                    LaunchedEffect(statsScrollNonce) {
                        if (statsScrollNonce > 0) {
                            statsListState.animateScrollToItem(statsScrollTarget.coerceAtLeast(0))
                        }
                    }
                    LazyColumn(
                        state = statsListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topContentPad + 10.dp, bottom = 118.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = c.cardBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { coords ->
                                        onGuideTarget("donut", coords)
                                    }
                            ) {
                                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${viewYear}年${viewMonth + 1}月 支出分布", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(180.dp)
                                            .pointerInput(catSums, totalExp) {
                                                detectTapGestures { offset ->
                                                    if (totalExp <= 0.0 || catSums.isEmpty()) return@detectTapGestures
                                                    val cx = size.width / 2f
                                                    val cy = size.height / 2f
                                                    val dx = offset.x - cx
                                                    val dy = offset.y - cy
                                                    val dist = hypot(dx, dy)
                                                    val inner = size.width * 0.25f
                                                    val outer = size.width * 0.52f
                                                    if (dist in inner..outer) {
                                                        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                                        angle = (angle + 90f + 360f) % 360f
                                                        var acc = 0f
                                                        for ((catName, value) in catSums) {
                                                            val sweep = ((value / totalExp) * 360.0).toFloat()
                                                            if (angle >= acc && angle <= acc + sweep) {
                                                                statsDetailTitle = "$catName · ${viewMonth + 1}月明细"
                                                                statsDetailItems = monthExp.filter { it.category == catName }.sortedByDescending { it.date }
                                                                break
                                                            }
                                                            acc += sweep
                                                        }
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                                            val stroke = 24.dp.toPx()
                                            if (totalExp <= 0.0) {
                                                drawArc(
                                                    color = c.divider,
                                                    startAngle = 0f,
                                                    sweepAngle = 360f,
                                                    useCenter = false,
                                                    style = Stroke(stroke)
                                                )
                                            } else {
                                                var start = -90f
                                                catSums.forEach { (catName, value) ->
                                                    val sweep = ((value / totalExp) * 360.0).toFloat()
                                                    val col = getCatMeta(state, catName, "expense").color
                                                    drawArc(
                                                        color = col,
                                                        startAngle = start,
                                                        sweepAngle = sweep,
                                                        useCenter = false,
                                                        style = Stroke(stroke, cap = StrokeCap.Butt)
                                                    )
                                                    start += sweep
                                                }
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("总支出", fontSize = 11.sp, color = c.textSecondary)
                                            Text(formatMoney(totalExp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                                        }
                                    }
                                    if (catSums.isNotEmpty() && totalExp > 0.0) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            catSums.take(6).forEach { (catName, amt) ->
                                                val col = getCatMeta(state, catName, "expense").color
                                                val pctVal = ((amt / totalExp) * 100.0).toInt()
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(c.subtleBg)
                                                        .clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = null
                                                        ) {
                                                            statsDetailTitle = "$catName · ${viewMonth + 1}月明细"
                                                            statsDetailItems = monthExp.filter { it.category == catName }.sortedByDescending { it.date }
                                                        }
                                                        .padding(horizontal = 7.dp, vertical = 2.5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(col))
                                                    Text("$catName $pctVal%", fontSize = 10.sp, color = c.textPrimary, fontWeight = FontWeight.Medium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (catSums.isNotEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = c.cardBg,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onGloballyPositioned { coords ->
                                            onGuideTarget("ranks", coords)
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text("分类排行", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                                        catSums.forEach { (name, amt) ->
                                            val meta = getCatMeta(state, name, "expense")
                                            val ratio = if (totalExp > 0) (amt / totalExp).toFloat() else 0f
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        statsDetailTitle = "$name · ${viewMonth + 1}月明细"
                                                        statsDetailItems = monthExp.filter { it.category == name }.sortedByDescending { it.date }
                                                    }
                                                    .padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                CategoryIconTile(meta.iconKey, meta.color, size = 34.dp, iconSize = 17.dp, customStrokes = meta.customIconStrokes)
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                                        Text("${formatMoney(amt)} (${(ratio * 100).toInt()}%) ›", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                                                    }
                                                    Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)).background(c.subtleBg)) {
                                                        Box(modifier = Modifier.fillMaxWidth(ratio).fillMaxHeight().clip(RoundedCornerShape(999.dp)).background(meta.color))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (merchantSums.isNotEmpty()) {
                            item {
                                Surface(shape = RoundedCornerShape(24.dp), color = c.cardBg, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("商家付款排行", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                                        merchantSums.take(10).forEachIndexed { idx, (merchant, pair) ->
                                            val (amt, count) = pair
                                            val ratio = if (totalExp > 0) (amt / totalExp).toFloat() else 0f
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        statsDetailTitle = "$merchant · 付款明细"
                                                        statsDetailItems = monthExp.filter { normalizeMerchantName(it.note) == merchant }.sortedByDescending { it.date }
                                                    }
                                                    .padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(if (idx < 3) c.brand.p500.copy(alpha = 0.2f) else c.subtleBg),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        "${idx + 1}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (idx < 3) (if (c.isDark) Color.White else c.brand.p700) else c.textSecondary
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text(merchant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                        Text("${formatMoney(amt)} · ${count}笔 ›", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                                                    }
                                                    Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)).background(c.subtleBg)) {
                                                        Box(modifier = Modifier.fillMaxWidth(ratio).fillMaxHeight().clip(RoundedCornerShape(999.dp)).background(c.brand.p600))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (visitedSettings) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (activeTab == "settings") 1f else 0f)
                        .graphicsLayer {
                            alpha = if (activeTab == "settings") 1f else 0f
                            translationX = if (activeTab == "settings") 0f else 100000f
                        }
                ) {
                    SettingsScreen(
                        onShowToast = { msg -> bannerToast = msg },
                        state = state,
                        onUpdateState = onUpdateState,
                        onOpenCustomCat = {
                            customCatType = "expense"
                            showCustomCatSheet = true
                        },
                        onExportJson = onLaunchExportJson,
                        onImportJson = onLaunchImportJson,
                        onExportCsv = { showExportDialog = true },
                        onImportCsv = onLaunchImportCsv,
                        onReclassifyAll = onReclassifyAll,
                        onRequestNotifPermission = onRequestNotifPermission,
                        onReplayWelcome = onReplayWelcome,
                        onOpenGuide = onOpenGuide,
                        topContentPadding = topContentPad,
                        onScrolledChange = { settingsScrolled = it },
                        budgetScrollTrigger = budgetScrollTrigger
                    )
                }
            }

            // In-app themed floating pill toast (no hardcoded green system Toast icon!)
            AnimatedVisibility(
                visible = bannerToast != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 90.dp, start = 20.dp, end = 20.dp)
                    .zIndex(20f)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (c.isDark) Color(0xFF1F2937) else Color(0xFF1E293B),
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(c.brand.p700),
                            contentAlignment = Alignment.Center
                        ) {
                            BrandReceiptPieLogo(brandColor = c.brand.p700, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = bannerToast.orEmpty(),
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        val undoTx = if (bannerToast == "已删除") pendingUndoTx else null
                        if (undoTx != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "撤销",
                                color = lerp(c.brand.p500, Color.White, 0.50f),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (state.transactions.none { it.id == undoTx.id }) {
                                            onUpdateState(state.copy(transactions = state.transactions + undoTx))
                                        }
                                        pendingUndoTx = null
                                        bannerToast = "已恢复"
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Floating bottom bar overlay (no Scaffold bottomBar slot -> ZERO horizontal cut-off band!)
            val isSearching = false
            AnimatedVisibility(
                visible = !isSearching,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .zIndex(10f)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Soft upward gradient fade into cardBg (zero hard horizontal divider line)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.24f to c.cardBg.copy(alpha = 0.90f),
                                        0.42f to c.cardBg,
                                        1.0f to c.cardBg
                                    )
                                )
                            )
                            .padding(top = 24.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    NavTabItem("明细", Icons.Outlined.Article, Icons.Filled.Article, activeTab == "home") { activeTab = "home" }
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    NavTabItem("统计", Icons.Outlined.PieChart, Icons.Filled.PieChart, activeTab == "stats") { activeTab = "stats" }
                                }
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    NavTabItem("设置", Icons.Outlined.Settings, Icons.Filled.Settings, activeTab == "settings") { activeTab = "settings" }
                                }
                            }
                        }
                    }
                    // Floating + button aligned dead-center over column 2 of the 4 equal columns
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(start = 6.dp, end = 6.dp, top = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                            // Soft theme-colored ambient glow + subtle breathing pulse when ledger is empty
                            val showFirstBillPulse = state.transactions.isEmpty()
                            val pulseScale = if (showFirstBillPulse) {
                                val inf = rememberInfiniteTransition(label = "fabPulse")
                                inf.animateFloat(
                                    initialValue = 0.92f,
                                    targetValue = 1.38f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(1600, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Restart
                                    ),
                                    label = "fabPulseScale"
                                ).value
                            } else 1f
                            val pulseAlpha = if (showFirstBillPulse) {
                                (1f - ((pulseScale - 0.92f) / 0.46f)).coerceIn(0f, 1f) * 0.65f
                            } else 0f
                            Canvas(
                                modifier = Modifier
                                    .size(68.dp)
                                    .offset(y = (-9).dp)
                            ) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            c.brand.p500.copy(alpha = if (c.isDark) 0.42f else 0.30f),
                                            Color.Transparent
                                        ),
                                        radius = size.minDimension / 2f
                                    )
                                )
                                if (showFirstBillPulse && pulseAlpha > 0.01f) {
                                    drawRoundRect(
                                        color = c.brand.p500.copy(alpha = pulseAlpha),
                                        topLeft = Offset(
                                            (size.width - 48.dp.toPx() * pulseScale) / 2f,
                                            (size.height - 48.dp.toPx() * pulseScale) / 2f
                                        ),
                                        size = androidx.compose.ui.geometry.Size(
                                            48.dp.toPx() * pulseScale,
                                            48.dp.toPx() * pulseScale
                                        ),
                                        cornerRadius = CornerRadius(16.dp.toPx() * pulseScale, 16.dp.toPx() * pulseScale),
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    editingTx = null
                                    ocrPrefill = null
                                    showTxSheet = true
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = c.brand.p600,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .onGloballyPositioned { coords ->
                                        onGuideTarget("plus", coords)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Add, contentDescription = "记一笔", tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    } // end bg-ambient Box


    if (showClearSampleConfirm) {
        AlertDialog(
            onDismissRequest = { showClearSampleConfirm = false },
            containerColor = c.cardBg,
            title = { Text("清空示例账单？", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.textPrimary) },
            text = { Text("将清空当前示例记录并开始记下你的真实账单。", fontSize = 13.sp, color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showClearSampleConfirm = false
                    onUpdateState(state.copy(transactions = emptyList(), isSample = false))
                    pendingUndoTx = null
                    bannerToast = "已清空示例账单"
                }) { Text("清空重记", color = c.expenseRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showClearSampleConfirm = false }) { Text("取消", color = c.textSecondary) }
            }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = c.cardBg,
            title = { Text("选择导出格式", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = {
                            showExportDialog = false
                            onLaunchExportXlsx()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = c.subtleBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Text("Excel 工作簿 (.xlsx)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                            Text("原生表格格式，含表头配色、列宽与数字金额", fontSize = 11.sp, color = c.textSecondary)
                        }
                    }
                    Surface(
                        onClick = {
                            showExportDialog = false
                            onLaunchExportCsv()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = c.subtleBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Text("CSV 文本 (.csv)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
                            Text("带 UTF-8 BOM，通用表格软件都能直接打开", fontSize = 11.sp, color = c.textSecondary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("取消", fontWeight = FontWeight.Bold, color = c.brand.p600)
                }
            }
        )
    }

    if (showCalendarSheet) {
        CalendarLedgerSheet(
            transactions = state.transactions,
            initialYear = viewYear,
            initialMonth = viewMonth,
            onDismiss = { showCalendarSheet = false },
            onSelectMonth = { y, m ->
                viewYear = y
                viewMonth = m
            },
            onEditTx = { tx ->
                editingTx = tx
                ocrPrefill = null
                showTxSheet = true
            },
            undoMessage = if (bannerToast == "已删除" && pendingUndoTx != null) "已删除" else null,
            onUndoDelete = {
                val u = pendingUndoTx
                if (u != null && state.transactions.none { it.id == u.id }) {
                    onUpdateState(state.copy(transactions = state.transactions + u))
                }
                pendingUndoTx = null
                bannerToast = "已恢复"
            }
        )
    }

    if (statsDetailTitle != null) {
        AlertDialog(
            onDismissRequest = { statsDetailTitle = null; statsDetailItems = emptyList() },
            containerColor = c.cardBg,
            title = { Text(statsDetailTitle ?: "明细", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.textPrimary) },
            text = {
                Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (statsDetailItems.isEmpty()) {
                        Text("暂无明细", fontSize = 12.sp, color = c.textSecondary)
                    } else {
                        statsDetailItems.forEach { tx ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(c.subtleBg).padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.note.ifBlank { tx.category }, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${tx.date} · ${tx.method}", fontSize = 10.sp, color = c.textSecondary)
                                }
                                Text("-${formatMoney(tx.amount)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.expenseRed)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { statsDetailTitle = null; statsDetailItems = emptyList() }) {
                    Text("关闭", fontWeight = FontWeight.Bold, color = c.brand.p600)
                }
            }
        )
    }

    if (showTxSheet) {
        TransactionEditorSheet(
            state = state,
            editing = editingTx,
            ocrPrefill = ocrPrefill,
            onDismiss = {
                showTxSheet = false
                editingTx = null
                ocrPrefill = null
            },
            onRequestOcr = {
                onLaunchOcrPicker { uri ->
                    runOfflineOcr(
                        ctx, uri,
                        onResult = { res ->
                            val rawM = res.merchant.trim()
                            val aliasedM = state.ocrMerchantAliases[rawM] ?: rawM
                            val learnedCat = state.learnedRules.entries.firstOrNull { (k, _) ->
                                k.isNotBlank() && aliasedM.contains(k, ignoreCase = true)
                            }?.value
                            ocrPrefill = res.copy(merchant = aliasedM, hintCategory = learnedCat ?: res.hintCategory)
                            Toast.makeText(ctx, "识别完成，请核对", Toast.LENGTH_SHORT).show()
                        },
                        onError = { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() }
                    )
                }
            },
            onOpenCustomCat = { t ->
                customCatType = t
                showCustomCatSheet = true
            },
            onSave = { item, learnKw ->
                val list = state.transactions.toMutableList()
                val idx = list.indexOfFirst { it.id == item.id }
                val prevCat = if (idx >= 0) list[idx].category else null
                val ocrSrc = ocrPrefill
                if (idx >= 0) list[idx] = item else list.add(item)
                var syncedCount = 0
                val trimmedNote = item.note.trim()
                val ocrCatChanged = ocrSrc != null && ocrSrc.hintCategory.isNotBlank() && ocrSrc.hintCategory != item.category
                val shouldSync = (prevCat != null && prevCat != item.category) || ocrCatChanged
                if (shouldSync && trimmedNote.isNotBlank()) {
                    for (i in list.indices) {
                        val other = list[i]
                        if (other.id != item.id && other.type == item.type && other.note.trim() == trimmedNote && other.category != item.category) {
                            list[i] = other.copy(category = item.category)
                            syncedCount++
                        }
                    }
                }
                val ruleKey = learnKw ?: if ((shouldSync || ocrSrc != null) && trimmedNote.isNotBlank()) trimmedNote else null
                val newRules = if (ruleKey != null) state.learnedRules + (ruleKey to item.category) else state.learnedRules
                val newAliases = if (ocrSrc != null) {
                    val rawM = ocrSrc.merchant.trim()
                    if (rawM.isNotBlank() && trimmedNote.isNotBlank() && rawM != trimmedNote) {
                        state.ocrMerchantAliases + (rawM to trimmedNote)
                    } else state.ocrMerchantAliases
                } else state.ocrMerchantAliases
                val learnedMerchant = ocrSrc != null && ocrSrc.merchant.trim().let { it.isNotBlank() && trimmedNote.isNotBlank() && it != trimmedNote }
                onUpdateState(state.copy(transactions = list, learnedRules = newRules, ocrMerchantAliases = newAliases, isSample = false))
                showTxSheet = false
                editingTx = null
                ocrPrefill = null
                bannerToast = when {
                    syncedCount > 0 -> "已保存并同步更新 $syncedCount 笔同商家账单"
                    learnedMerchant -> "已保存并记住商家名修正"
                    ocrCatChanged -> "已保存并记住该商家分类"
                    else -> "已保存"
                }
            },
            onDelete = { id ->
                val removed = state.transactions.firstOrNull { it.id == id }
                if (removed != null) deleteTxWithUndo(removed)
                else onUpdateState(state.copy(transactions = state.transactions.filterNot { it.id == id }))
                showTxSheet = false
                editingTx = null
            }
        )
    }

    if (actionTargetTx != null) {
        val target = actionTargetTx!!
        AlertDialog(
            onDismissRequest = { actionTargetTx = null },
            containerColor = c.cardBg,
            title = { Text("${target.category} · ${if (target.type == "income") "+" else "-"}${formatMoney(target.amount)}", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = { Text(target.note.ifBlank { "选择你要执行的操作" }, color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    editingTx = target
                    ocrPrefill = null
                    actionTargetTx = null
                    showTxSheet = true
                }) { Text("编辑", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    deleteTxWithUndo(target)
                    actionTargetTx = null
                }) { Text("删除", color = c.expenseRed, fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showCustomCatSheet) {
        CustomCategorySheet(
            state = state,
            initialType = customCatType,
            onDismiss = { showCustomCatSheet = false },
            onAdd = { cat ->
                onUpdateState(state.copy(customCategories = state.customCategories + cat))
                Toast.makeText(ctx, "已添加「${cat.name}」", Toast.LENGTH_SHORT).show()
            },
            onDelete = { id ->
                onUpdateState(state.copy(customCategories = state.customCategories.filterNot { it.id == id }))
            }
        )
    }
}

@Composable
private fun NavTabItem(
    label: String,
    outlineIcon: androidx.compose.ui.graphics.vector.ImageVector,
    filledIcon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    val c = LocalLedgerColors.current
    val activeTint = if (c.isDark) Color.White else c.brand.p700
    val capsuleBg = if (active) {
        if (c.isDark) c.brand.p500.copy(alpha = 0.28f) else c.brand.p500.copy(alpha = 0.16f)
    } else Color.Transparent
    val scale by animateFloatAsState(
        targetValue = if (active) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "navScale"
    )
    Column(
        modifier = Modifier
            .width(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(capsuleBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (active) filledIcon else outlineIcon,
                contentDescription = label,
                tint = if (active) activeTint else c.textSecondary,
                modifier = Modifier.size(21.dp)
            )
        }
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) activeTint else c.textSecondary
        )
    }
}

private fun formatFriendlyDate(dateStr: String): String {
    return try {
        val parts = dateStr.split("-")
        if (parts.size != 3) return dateStr
        val y = parts[0].toInt()
        val m = parts[1].toInt()
        val d = parts[2].toInt()
        val now = java.util.Calendar.getInstance()
        val todayY = now.get(java.util.Calendar.YEAR)
        val todayM = now.get(java.util.Calendar.MONTH) + 1
        val todayD = now.get(java.util.Calendar.DAY_OF_MONTH)
        if (y == todayY && m == todayM && d == todayD) return "今天"
        val yest = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
        if (y == yest.get(java.util.Calendar.YEAR) && m == yest.get(java.util.Calendar.MONTH) + 1 && d == yest.get(java.util.Calendar.DAY_OF_MONTH)) {
            return "昨天"
        }
        val cal = java.util.Calendar.getInstance().apply { set(y, m - 1, d) }
        val weekNames = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
        val week = weekNames[(cal.get(java.util.Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
        if (y == todayY) "${m}月${d}日 $week" else "${y}年${m}月${d}日 $week"
    } catch (_: Exception) {
        dateStr
    }
}

@Composable
private fun ReceiptUpperContent(
    rp: ReceiptPalette,
    viewYear: Int,
    viewMonth: Int,
    isOverBudget: Boolean,
    remaining: Double,
    daysLeft: Int,
    dailyAllow: Double,
    showDailyAllow: Boolean,
    rawRatio: Float = 0f
) {
    val nowCal = remember { java.util.Calendar.getInstance() }
    val curYM = nowCal.get(java.util.Calendar.YEAR) * 12 + nowCal.get(java.util.Calendar.MONTH)
    val viewYM = viewYear * 12 + viewMonth
    val overPct = kotlin.math.round(((rawRatio - 1f).coerceAtLeast(0f)) * 100f).toInt()
    val statusText = when {
        viewYM < curYM -> if (isOverBudget) "已结束 · 超支 $overPct%" else "已结束"
        viewYM > curYM -> "未开始"
        isOverBudget -> "超支 $overPct% · 剩 $daysLeft 天"
        showDailyAllow -> "剩 $daysLeft 天 · ${formatMoney(dailyAllow)}/天"
        else -> "剩 $daysLeft 天"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            (if (isOverBudget || remaining < 0) "-" else "") + formatMoney(kotlin.math.abs(remaining)),
            fontSize = 27.sp,
            fontWeight = FontWeight.ExtraBold,
            color = rp.textPrimary
        )
        Text(
            statusText,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = rp.textSecondary,
            modifier = Modifier.padding(bottom = 3.dp)
        )
    }
}

@Composable
private fun ReceiptLowerContent(
    rp: ReceiptPalette,
    expenseSum: Double,
    incomeSum: Double,
    balance: Double,
    carryoverMode: String,
    prevCarry: Double,
    topPad: androidx.compose.ui.unit.Dp
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = topPad, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column {
                    Text("本月支出", fontSize = 10.sp, color = rp.textSecondary)
                    Text(formatMoney(expenseSum), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = rp.textPrimary)
                }
                Column {
                    Text("本月收入", fontSize = 10.sp, color = rp.textSecondary)
                    Text(formatMoney(incomeSum), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = rp.textPrimary)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("本月结余", fontSize = 10.sp, color = rp.textSecondary)
                Text(
                    (if (balance < 0) "-" else "+") + formatMoney(kotlin.math.abs(balance)),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = rp.textPrimary
                )
            }
        }
        if (carryoverMode != "none") {
            val totalCarry = if (carryoverMode == "positive") maxOf(0.0, prevCarry + balance) else prevCarry + balance
            HorizontalDivider(color = rp.edgeStroke.copy(alpha = 0.85f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("上月结转 ${(if (prevCarry >= 0) "+" else "-")}${formatMoney(kotlin.math.abs(prevCarry))}", fontSize = 10.5.sp, color = rp.textSecondary)
                Text("累计结余 ${(if (totalCarry >= 0) "+" else "-")}${formatMoney(kotlin.math.abs(totalCarry))}", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = rp.textPrimary)
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 10.sp, color = Color.White.copy(alpha = 0.78f))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
    }
}

@Composable
fun SettingsScreen(
    onShowToast: (String) -> Unit = {},
    state: LedgerState,
    onUpdateState: (LedgerState) -> Unit,
    onOpenCustomCat: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onReclassifyAll: () -> Int,
    onRequestNotifPermission: () -> Unit,
    onReplayWelcome: () -> Unit,
    onOpenGuide: () -> Unit,
    topContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
    onScrolledChange: (Boolean) -> Unit = {},
    budgetScrollTrigger: Int = 0
) {
    val c = LocalLedgerColors.current
    val ctx = LocalContext.current

    var budgetText by remember(state.budget) { mutableStateOf(state.budget.toInt().toString()) }
    var stageDrafts by remember(state.budgetStages) {
        mutableStateOf(
            if (state.budgetStages.isNotEmpty()) state.budgetStages
            else defaultStages()
        )
    }
    var devUnlocked by remember { mutableStateOf(false) }
    var versionTaps by remember { mutableIntStateOf(0) }
    var showChangelog by remember { mutableStateOf(false) }

    val settingsScroll = rememberScrollState()
    val isSettingsScrolled by remember { derivedStateOf { settingsScroll.value > 12 } }
    LaunchedEffect(isSettingsScrolled) { onScrolledChange(isSettingsScrolled) }
    var expandLearnedRules by remember { mutableStateOf(false) }
    var budgetSectionY by remember { mutableIntStateOf(0) }
    LaunchedEffect(budgetScrollTrigger) {
        if (budgetScrollTrigger > 0) {
            delay(80)
            settingsScroll.animateScrollTo((budgetSectionY - 24).coerceAtLeast(0))
        }
    }
    val focusManager = LocalFocusManager.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                focusManager.clearFocus()
            }
            .verticalScroll(settingsScroll)
            .padding(start = 16.dp, end = 16.dp, top = topContentPadding + 10.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1: Appearance & Theme Card (moved to top)
        run {
            Surface(shape = RoundedCornerShape(24.dp), color = c.cardBg, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsSectionHeader(
                        icon = Icons.Outlined.Palette,
                        color = Color(0xFF8E7DB8),
                        title = "外观与主题图标",
                        subtitle = ""
                    )
                    SegmentedPills(
                        options = listOf("system" to "跟随系统", "light" to "浅色", "dark" to "深色"),
                        selected = state.themeMode,
                        onSelect = { onUpdateState(state.copy(themeMode = it)) }
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        THEME_PALETTES.forEach { pal ->
                            val active = pal.key == state.themeColor
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(pal.p600)
                                    .border(if (active) 2.5.dp else 0.dp, if (active) c.textPrimary else Color.Transparent, CircleShape)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        onUpdateState(state.copy(themeColor = pal.key))
                                        onShowToast("已切换为「${pal.label}」，退到桌面更新图标")
                                    }
                            )
                        }
                    }
                }
            }
        }

        // 2: Categories & Auto-Learn Rules Card
        run {
            Surface(shape = RoundedCornerShape(24.dp), color = c.cardBg, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsSectionHeader(
                        icon = Icons.Outlined.Category,
                        color = Color(0xFFC98A54),
                        title = "分类与学习规则",
                        subtitle = ""
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.subtleBg)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpenCustomCat() }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("自定义分类", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        Text("${state.customCategories.size} 个 ›", fontSize = 12.sp, color = c.textSecondary)
                    }
                    HorizontalDivider(color = c.divider)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("自动学习规则", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        Text("${state.learnedRules.size} 条", fontSize = 12.sp, color = c.textSecondary)
                    }
                    if (state.learnedRules.isEmpty()) {
                        Text("修改分类或识图后，自动记忆并同步同商家历史账单。", fontSize = 11.sp, color = c.textSecondary)
                    } else {
                        val ruleEntries = state.learnedRules.entries.toList()
                        val visibleRules = if (expandLearnedRules || ruleEntries.size <= 3) ruleEntries else ruleEntries.take(3)
                        visibleRules.forEach { (kw, cat) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.subtleBg).padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("「$kw」 → $cat", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = {
                                        val next = state.learnedRules.toMutableMap().apply { remove(kw) }
                                        onUpdateState(state.copy(learnedRules = next))
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "删除规则", tint = c.expenseRed, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        if (ruleEntries.size > 3) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        expandLearnedRules = !expandLearnedRules
                                    }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (expandLearnedRules) "收起" else "展开全部 ${ruleEntries.size} 条",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.brand.p600
                                )
                            }
                        }
                    }

                }
            }
        }

        // 3: Budget & Carryover Card (compact single-row stages, no 阶段名)
        run {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = c.cardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        budgetSectionY = coords.positionInParent().y.toInt()
                    }
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsSectionHeader(
                        icon = Icons.Outlined.AccountBalanceWallet,
                        color = Color(0xFF5A8569),
                        title = "预算与结余结转",
                        subtitle = ""
                    )
                    SegmentedPills(
                        options = listOf("monthly" to "固定月预算", "staged" to "分段发放"),
                        selected = state.budgetMode,
                        onSelect = { onUpdateState(state.copy(budgetMode = it)) }
                    )
                    if (state.budgetMode == "monthly") {
                        OutlinedTextField(
                            value = budgetText,
                            onValueChange = { budgetText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("每月生活费预算 (¥)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            stageDrafts.forEachIndexed { idx, stage ->
                                var openStart by remember { mutableStateOf(false) }
                                var openEnd by remember { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(c.subtleBg.copy(alpha = 0.72f))
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box {
                                        Row(
                                            modifier = Modifier
                                                .height(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(c.cardBg)
                                                .border(1.dp, c.divider, RoundedCornerShape(10.dp))
                                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { openStart = true }
                                                .padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text("${stage.startDay}日", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(15.dp))
                                        }
                                        if (openStart) {
                                            val startListState = rememberLazyListState(initialFirstVisibleItemIndex = (stage.startDay - 3).coerceAtLeast(0))
                                            AlertDialog(
                                                onDismissRequest = { openStart = false },
                                                containerColor = c.cardBg,
                                                title = { Text("选择开始日期", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.textPrimary) },
                                                text = {
                                                    LazyColumn(state = startListState, modifier = Modifier.heightIn(max = 280.dp)) {
                                                        items(31) { i ->
                                                            val d = i + 1
                                                            val sel = d == stage.startDay
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(RoundedCornerShape(10.dp))
                                                                    .background(if (sel) c.brand.p500.copy(alpha = if (c.isDark) 0.24f else 0.14f) else Color.Transparent)
                                                                    .clickable {
                                                                        stageDrafts = stageDrafts.toMutableList().apply { this[idx] = stage.copy(startDay = d, label = "${d}-${stage.endDay}号") }
                                                                        openStart = false
                                                                    }
                                                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text("${d}日", fontSize = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = if (sel) c.brand.p500 else c.textPrimary)
                                                                if (sel) Icon(Icons.Outlined.Check, contentDescription = null, tint = c.brand.p500, modifier = Modifier.size(16.dp))
                                                            }
                                                        }
                                                    }
                                                },
                                                confirmButton = {}
                                            )
                                        }
                                    }
                                    Text("—", color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Box {
                                        Row(
                                            modifier = Modifier
                                                .height(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(c.cardBg)
                                                .border(1.dp, c.divider, RoundedCornerShape(10.dp))
                                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { openEnd = true }
                                                .padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text("${stage.endDay}日", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(15.dp))
                                        }
                                        if (openEnd) {
                                            val endListState = rememberLazyListState(initialFirstVisibleItemIndex = (stage.endDay - 3).coerceAtLeast(0))
                                            AlertDialog(
                                                onDismissRequest = { openEnd = false },
                                                containerColor = c.cardBg,
                                                title = { Text("选择结束日期", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.textPrimary) },
                                                text = {
                                                    LazyColumn(state = endListState, modifier = Modifier.heightIn(max = 280.dp)) {
                                                        items(31) { i ->
                                                            val d = i + 1
                                                            val sel = d == stage.endDay
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(RoundedCornerShape(10.dp))
                                                                    .background(if (sel) c.brand.p500.copy(alpha = if (c.isDark) 0.24f else 0.14f) else Color.Transparent)
                                                                    .clickable {
                                                                        stageDrafts = stageDrafts.toMutableList().apply { this[idx] = stage.copy(endDay = d, label = "${stage.startDay}-${d}号") }
                                                                        openEnd = false
                                                                    }
                                                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text("${d}日", fontSize = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = if (sel) c.brand.p500 else c.textPrimary)
                                                                if (sel) Icon(Icons.Outlined.Check, contentDescription = null, tint = c.brand.p500, modifier = Modifier.size(16.dp))
                                                            }
                                                        }
                                                    }
                                                },
                                                confirmButton = {}
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .widthIn(min = 76.dp)
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(c.cardBg)
                                            .border(1.dp, c.divider, RoundedCornerShape(10.dp))
                                            .padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text("¥", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                                        BasicTextField(
                                            value = if (stage.amount > 0) stage.amount.toInt().toString() else "",
                                            onValueChange = { v ->
                                                val num = v.filter { ch -> ch.isDigit() || ch == '.' }.toDoubleOrNull() ?: 0.0
                                                stageDrafts = stageDrafts.toMutableList().apply { this[idx] = stage.copy(amount = num) }
                                            },
                                            singleLine = true,
                                            textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.textPrimary),
                                            cursorBrush = SolidColor(c.brand.p700),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    if (stageDrafts.size > 1) {
                                        IconButton(
                                            onClick = {
                                                stageDrafts = stageDrafts.toMutableList().apply { removeAt(idx) }
                                            },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(Icons.Outlined.Close, contentDescription = "删除阶段", tint = c.expenseRed, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "合计月预算：${formatMoney(stageDrafts.sumOf { it.amount })}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = c.textPrimary
                                )
                                Surface(
                                    onClick = {
                                        val lastEnd = stageDrafts.lastOrNull()?.endDay ?: 0
                                        val nextStart = (lastEnd + 1).coerceIn(1, 31)
                                        stageDrafts = stageDrafts + BudgetStage(
                                            id = "st_${System.currentTimeMillis()}_${stageDrafts.size}",
                                            label = "${nextStart}-31号",
                                            startDay = nextStart,
                                            endDay = 31,
                                            amount = 500.0
                                        )
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = c.brand.p500.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (c.isDark) Color.White else c.brand.p700)
                                        Text("添加阶段", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (c.isDark) Color.White else c.brand.p700)
                                    }
                                }
                            }
                            Text(
                                "填 31 日自动适配二月与小月月底；最后一段自动兜底至月底",
                                fontSize = 11.sp,
                                color = c.textSecondary
                            )
                        }
                    }
                    Text("月度结余滚存结转", fontSize = 12.sp, color = c.textSecondary)
                    SegmentedPills(
                        options = listOf("none" to "不结转", "positive" to "仅正结转", "all" to "正负都转"),
                        selected = state.carryoverMode,
                        onSelect = { onUpdateState(state.copy(carryoverMode = it)) }
                    )
                    Button(
                        onClick = {
                            val m = budgetText.toDoubleOrNull()
                            if (state.budgetMode != "staged" && (m == null || m <= 0.0)) {
                                Toast.makeText(ctx, "请输入大于 0 的预算金额", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val normalized = stageDrafts.map { it.copy(label = "${it.startDay}-${it.endDay}号") }
                            val totalStaged = normalized.sumOf { it.amount }
                            if (state.budgetMode == "staged" && totalStaged <= 0.0) {
                                Toast.makeText(ctx, "分段预算总额需大于 0", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            onUpdateState(
                                state.copy(
                                    budget = if (state.budgetMode == "staged") totalStaged else m!!,
                                    budgetStages = normalized
                                )
                            )
                            Toast.makeText(ctx, "预算已保存", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.brand.p700),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("保存预算", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
        }

        // 4: Daily Reminder Card
        run {
            Surface(shape = RoundedCornerShape(24.dp), color = c.cardBg, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            SettingsSectionHeader(
                                icon = Icons.Outlined.NotificationsNone,
                                color = Color(0xFF5C9B95),
                                title = "每日记账提醒",
                                subtitle = ""
                            )
                        }
                        Switch(
                            checked = state.reminderEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) onRequestNotifPermission()
                                scheduleDailyReminder(ctx, enabled, state.reminderHour, state.reminderMinute)
                                onUpdateState(state.copy(reminderEnabled = enabled))
                                Toast.makeText(ctx, if (enabled) String.format(Locale.US, "已开启 %02d:%02d 提醒", state.reminderHour, state.reminderMinute) else "已关闭每日提醒", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                    var showSettingsTimePicker by remember { mutableStateOf(false) }
                    if (showSettingsTimePicker) {
                        RoundedTimePickerDialog(
                            initialHour = state.reminderHour,
                            initialMinute = state.reminderMinute,
                            onDismiss = { showSettingsTimePicker = false },
                            onConfirm = { h, min ->
                                showSettingsTimePicker = false
                                scheduleDailyReminder(ctx, true, h, min)
                                onUpdateState(state.copy(reminderHour = h, reminderMinute = min))
                                onShowToast(String.format(Locale.US, "已改为每天 %02d:%02d 提醒", h, min))
                            }
                        )
                    }
                    if (state.reminderEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.subtleBg)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    showSettingsTimePicker = true
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("提醒时间", fontSize = 13.sp, color = c.textSecondary)
                            Text(
                                String.format(Locale.US, "%02d:%02d ›", state.reminderHour, state.reminderMinute),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (c.isDark) Color.White else c.brand.p700
                            )
                        }
                    }
                }
            }
        }

        // 5: Bill Import & Backup Card
        run {
            Surface(shape = RoundedCornerShape(24.dp), color = c.cardBg, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader(
                        icon = Icons.Outlined.ImportExport,
                        color = Color(0xFF5A80B8),
                        title = "账单导入与备份",
                        subtitle = ""
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onImportCsv() }.padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("导入微信 / 支付宝账单 (XLSX / CSV)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        }
                        Icon(Icons.Outlined.FileOpen, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                    }
                    HorizontalDivider(color = c.divider)
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onExportCsv() }.padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("导出 Excel / CSV 账单", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                        Icon(Icons.Outlined.TableView, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                    }
                    HorizontalDivider(color = c.divider)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.subtleBg)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onExportJson() }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Upload, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("导出备份", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.textSecondary)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.subtleBg)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onImportJson() }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("恢复备份", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.textSecondary)
                        }
                    }
                }
            }
        }

        // Footer + Developer Mode
        run {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "简易账本 正式版 v${remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.5.0" } catch (_: Exception) { "1.5.0" } }}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.textSecondary,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        versionTaps++
                        if (versionTaps >= 5 && !devUnlocked) {
                            devUnlocked = true
                            Toast.makeText(ctx, "已解锁开发者模式", Toast.LENGTH_SHORT).show()
                        } else if (versionTaps in 2..4 && !devUnlocked) {
                            Toast.makeText(ctx, "再点 ${5 - versionTaps} 次进入开发者模式", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                Text("参考 GitHub 开源项目 BeeCount 与 Money-Swield 思路优化", fontSize = 11.sp, color = c.textSecondary.copy(alpha = 0.7f), textAlign = TextAlign.Center)
                Text("数据仅保存在本机 · 无需登录 · 零广告", fontSize = 11.sp, color = c.textSecondary.copy(alpha = 0.7f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showChangelog = true }) {
                        Text("查看更新日志", fontSize = 11.sp, color = c.brand.p600)
                    }
                    Text("·", fontSize = 11.sp, color = c.textSecondary.copy(alpha = 0.5f))
                    TextButton(onClick = onOpenGuide) {
                        Text("使用指南 / 关于", fontSize = 11.sp, color = c.brand.p600)
                    }
                }
                if (devUnlocked) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onReplayWelcome, shape = RoundedCornerShape(12.dp)) {
                                Text("重放欢迎动画", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    onUpdateState(state.copy(transactions = buildSampleTransactions(), isSample = true))
                                    Toast.makeText(ctx, "已加载示例账单", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("加载示例账单", fontSize = 12.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                onUpdateState(state.copy(transactions = buildOverBudgetSampleTransactions(), isSample = true))
                                Toast.makeText(ctx, "已加载超额示例（约 123% 预算）", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("加载超额示例", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    if (showChangelog) {
        val entries: List<Pair<String, List<String>>> = listOf(
            "正式版 v1.5.4 · 2026-12-30" to listOf(
                "去掉记账页快捷金额按钮，新建账单时自动聚焦金额框弹出数字键盘（编辑旧账单不弹）",
                "首页日期分组显示「今天」「昨天」或「12月27日 周日」（跨年带年份）",
                "超支票卡直接显示超支百分比；含 AA 冲抵的账单副标题同步标注原付/实付金额"
            ),
            "正式版 v1.5.3 · 2026-12-30" to listOf(
                "「撤销」严格只跟随「已删除」，显示其他提示时自动清空待撤销记录",
                "月历弹窗内删除账单后，弹窗顶部同步显示可点的「撤销」提示条",
                "迁移前自动备份写入失败时保留原账本文件，不再继续覆盖",
                "示例账单「清空重记」增加二次确认弹窗"
            ),
            "正式版 v1.5.2 · 2026-12-30" to listOf(
                "修复分类迁移前备份时机：改为解析改名之前检测并备份原始 ledger_state.json",
                "修复「美团单车」「美团打车」被误归「正餐」的问题（交通优先于美团外卖）",
                "左滑、长按、编辑页三处删除统一支持 4.5 秒胶囊「撤销」，恢复完整字段与冲抵关联"
            ),
            "正式版 v1.5.1 · 2026-12-30" to listOf(
                "重构支出分类为 12 个清晰单层分类（正餐、零食饮品、社交人情、服饰美妆、交通、学习、娱乐、日用、通讯订阅、住宿水电、医疗、其他支出）",
                "启动与导入旧备份/CSV 时自动备份原文件并无损迁移历史账单、已学习规则与重名自定义分类；修复 classifyMerchant 旧分类名不一致问题",
                "去掉电子票据顶底生硬横线，保留更自然的双层柔和阴影与纸面渐变悬浮感"
            ),
            "正式版 v1.5.0 · 2026-12-30" to listOf(
                "电子票据卡片移除重复月份与「剩余预算」标签；历史月份显示「已结束」，未来月份显示「未开始」；点击票据直达预算设置",
                "记一笔「识图」入口缩至标题栏右上角图标；新增金额两位小数校验与空金额错误提示",
                "新手引导在空账本下临时加载示例数据，结束或跳过自动清空",
                "修复弹窗叠加按返回键丢失编辑内容、空备注重复显示支付方式、搜索隐藏底栏与版本号显示问题；支持跨月搜索与真实通知权限提示"
            ),
            "正式版 v1.4.9 · 2026-12-30" to listOf(
                "电子票据卡片升级：7 套主题独立渐变、纸面高光、双层柔和阴影与精细撕票线",
                "首页紧凑度优化：42dp 搜索框、柔和筛选胶囊、34dp 分类图标与 48dp 悬浮加号"
            ),
            "正式版 v1.4.8 · 2026-12-30" to listOf(
                "修复日历弹窗编辑单条后边缘返回直接回主界面的问题（移除提前关闭）",
                "修复切换 Tab 回「设置」时顶栏遮罩闪烁透出下方卡片的问题",
                "修复聚光灯教程第 3→4 步切页先闪聚光条的问题，并精简为干脆的 4 步",
                "首页搜索框独占整行，移除旁边易误会的「导图」按钮；删掉记一笔顶部与统计页底部解释文字",
                "分类与图标全面优化：拆分「外卖 / 饮品」，「零食」换冰淇淋图标，「服饰」去美妆，「住宿水电」换小房子，18 个自定义图标彻底去重，修复手绘预览线宽偏粗 4 倍的问题",
                "锁定竖屏防止误旋转；统计页图例紧凑瘦身，一进页即可看到分类排行；修正超额示例分类配色"
            ),
            "正式版 v1.4.7 · 2026-12-29" to listOf(
                "修复多条账单删除最后一条时无整日滑出折叠动画的闭包旧值 Bug",
                "新用户默认干净空账本，空状态改为极简两行文字搭配底部「+」柔和呼吸光环",
                "深色模式底色回归纯中性深炭灰（0% 染色），消除粉/橙主题的“纱布感”",
                "底栏「明细」图标换为 Article；搜索框改为无描边柔和样式，导图按钮精简为纯图标；筛选简化为「全部 / 支出 / 收入」",
                "分段预算日期选择器自动滚动并高亮当前选中日；预算输入框点击空白处自动失焦",
                "修复日历弹窗内编辑单条后边缘返回直接退回主界面的问题；聚光灯第 3→4 步增加 0.6s 页面展示间隔",
                "提亮开始菜单右上角「跳过」按钮并清理设置页 5 处多余副标题"
            ),
            "正式版 v1.4.6 · 2026-12-29" to listOf(
                "启动过渡改为去光晕版柔和呼吸溶散，自动适配 7 套主题与深浅色",
                "顶栏背景遮罩改为随滚动平滑淡入，彻底消除顶部主题光晕断层",
                "开始菜单左上角图标增加微透明底与细描边，避免融进深色渐变背景",
                "自动学习规则默认折叠仅显示前 3 条；设置页深色图标底色提亮",
                "底栏「明细」图标换为小票造型（ReceiptLong），选中实心对比更清晰",
                "精简导出账单副标题，两行 JSON 备份收为底部并排小按钮"
            ),
            "正式版 v1.4.5 · 2026-12-29" to listOf(
                "启动转场补全「从中心向外扩散」：图标微缩后放大至 1.34x 再淡出，搭配纯矢量 EvenOdd 圆形中心揭开与主界面 1.035 → 1.0 落位",
                "防丢账加固：保存失败时记录日志并弹窗提醒；读取异常时先自动备份损坏文件 ledger_state.corrupt.<时间戳>.json 再提示",
                "彻底关闭系统云备份（allowBackup=false），与「纯本地、不上传」隐私承诺严格一致",
                "清理静默空 catch 并补全错误日志；新增核心逻辑 JUnit 单元测试并接入 GitHub Actions 自动跑测"
            ),
            "正式版 v1.4.4 · 2026-12-29" to listOf(
                "预算票卡全新「撕孔进度」设计：去掉「改预算」按钮与冗余文字，主金额超支直接显示干净的「-¥金额」",
                "撕孔进度线从左半圆凹陷无缝连至右半圆凹陷；满 100% 时整张票上下撕开微错位，缝隙内嵌超支细条（按 150% 总支出算满，使用区分度更高的暖绯红/深珊瑚红）",
                "恢复副券区大号「本月结余」字号层级，渐变提亮为清爽的 p600 → p700",
                "启动转场改为原生安卓 A 方案（淡出缩放）：居中图标微缩轻放淡出，无二次展开感",
                "修复迎新设置页浅色底部发蓝与深色透出主界面/聚光灯的问题"
            ),
            "正式版 v1.4.3 · 2026-12-29" to listOf(
                "预算票卡焕新：去掉右上角旧式径向白光，改为 135° 丝滑渐变（保留副券深色分层与纯矢量撕孔缺口）",
                "隐藏 Android 12+ 系统冷启动图标：使用透明占位图标与 0ms 动画时长，背景对齐浅/深底色（#F7F6F6 / #18171A）",
                "重排更新日志：改为分卡片 + 分条圆点列表，大幅提升可读性"
            ),
            "正式版 v1.4.2 · 2026-12-29" to listOf(
                "修复聚光灯第 5 步（分类与商家排行）被底部导航栏遮挡的问题",
                "进入第 5 步时自动平滑滚至排行卡片，高亮框与提示弹窗安全避开底栏"
            ),
            "正式版 v1.4.1 · 2026-12-29" to listOf(
                "修复迎新设置卡片上翻时第 1 步聚光灯高亮框（月历净收支）受缩放动画影响导致偏移的问题",
                "改为与主界面共享同一图形层并使用 localBoundingBoxOf 局部坐标，第 0 帧即精准对齐"
            ),
            "正式版 v1.4.0 · 2026-12-29" to listOf(
                "全新开屏动画（清新实色版）：小票弹落 → 实色横线绘制 → 饼图圆章落位 → 原地柔和切入主界面",
                "重构迎新流程：先必要设置（斜向打灯背景 + 4 项精简设置），点「开始引导」后满宽实心卡片无淡出弹升掀开",
                "跨页 5 步纯矢量 EvenOdd 聚光灯引导：依次覆盖月历净收支、图片导入、记一笔、支出分布与分类商家排行",
                "AA 冲抵支出选择弹窗新增全量搜索框，支持按商家/备注、分类、日期与金额筛选"
            ),
            "正式版 v1.3.5" to listOf(
                "新增 AA / 垫付回款冲抵功能，统计、预算、饼图与排行自动按净额计算，随时可撤回",
                "支持原生 Excel (.xlsx) 与 CSV 双格式导出",
                "底栏改为柔和向上渐变溶出；加深顶栏渐隐遮罩解决滚动叠字",
                "点击「改预算」自动平滑滚至预算设置卡片",
                "移除冗余的「一键重分类所有历史账单」按钮"
            ),
            "正式版 v1.3.4" to listOf(
                "底栏左下角「明细」图标更换为更清爽的清单列表（FormatListBulleted）",
                "修复预算卡副券区暗灰蒙层与虚线之间的 8dp 缝隙"
            ),
            "正式版 v1.3.3" to listOf(
                "全局底色与卡片微融当前莫兰迪主题色并适度提亮",
                "预算卡副券区改为左支出/收入 + 右放大结余排版",
                "顶栏高度锁定三页一致；底栏「+」去掉描边并加入主题色柔光晕",
                "饼图下方新增可点击色点图例；商家付款排行自动清洗合并同名商家",
                "导图识图后修改分类或商家名均自动记忆并同步历史账单"
            ),
            "正式版 v1.3.2" to listOf(
                "彻底修复部分手机 GPU 下 BlendMode.Clear 把票据凹陷画成纯黑半圆的问题",
                "改用纯几何矢量 PathOperation.Difference 裁剪 TicketCutoutShape（零 Offscreen）"
            ),
            "正式版 v1.3.1" to listOf(
                "修复票据撕孔缺口在顶部柔光背景上显示深色色块的问题"
            ),
            "正式版 v1.3.0" to listOf(
                "新增月历净收支弹窗（点击右上角月份打开，支持按日查看与切换月份）",
                "App 整体背景加入轻量主题色顶部柔光晕；新增首次功能引导与设置页重看入口",
                "修改单笔账单分类时自动同步更新同商家历史账单"
            ),
            "正式版 v1.2.2" to listOf(
                "新增应用内主题色胶囊提示，告别系统 Toast 固定绿图标",
                "默认开屏底色改为中性浅白/深灰；欢迎页替换为扁平小票 + 饼图 Logo",
                "支持微信收款截图识别（已收钱/收款时间自动归收入）与双源比对"
            ),
            "正式版 v1.2.1" to listOf(
                "修复切换主题时桌面图标与同色开屏不生效的问题",
                "优化别名切换顺序；JSON 本地保存改为异步写入不阻塞主线程"
            ),
            "正式版 v1.2.0" to listOf(
                "修复删除每日最后一笔账单时的左划回弹",
                "开启 R8 代码压缩与资源收缩；一级菜单懒加载保活实现秒切并保留滚动位置"
            ),
            "原生版 v1.1.6" to listOf(
                "全新扁平化倾斜小票 + 细线饼图 App 图标（7 色同步）",
                "冷启动开屏改用与图标同色莫兰迪底色；每日最后一笔账单两段式收起动画"
            ),
            "原生版 v1.1.5" to listOf(
                "修复支付宝 CSV 导入（自动识别 GB18030 编码）",
                "分段发放起止日改为紧凑下拉框；每日提醒支持任意时分"
            ),
            "原生版 v1.1.0 – v1.1.4" to listOf(
                "重写截图 OCR 与原生微信 XLSX 账单导入",
                "完善分段发放预算、发票撕出删除动画、商家排行与自动学习规则"
            ),
            "原生版 v1.0.0 – v1.0.2" to listOf(
                "Kotlin + Jetpack Compose 纯原生重写，7 套莫兰迪主题、离线 OCR、本地 JSON 备份与更新日志"
            ),
            "早期 v2.0 – v3.7" to listOf(
                "离线中文 OCR、自动学习规则、分段预算、自定义分类、结余滚存结转与深色模式"
            )
        )
        AlertDialog(
            onDismissRequest = { showChangelog = false },
            containerColor = c.cardBg,
            title = { Text("更新日志", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = c.textPrimary) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    entries.forEachIndexed { idx, (ver, items) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (idx == 0) c.brand.p500.copy(alpha = if (c.isDark) 0.16f else 0.09f) else c.subtleBg)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    ver,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (idx == 0) c.brand.p600 else c.textPrimary
                                )
                                if (idx == 0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(c.brand.p600)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text("最新", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                    }
                                }
                            }
                            items.forEach { line ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        "•",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.brand.p500,
                                        modifier = Modifier.padding(top = 0.5.dp)
                                    )
                                    Text(
                                        line,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = c.textSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChangelog = false }) {
                    Text("知道了", fontWeight = FontWeight.Bold, color = c.brand.p600)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    title: String,
    subtitle: String
) {
    val c = LocalLedgerColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (c.isDark) lerp(c.cardBg, color, 0.42f) else color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (c.isDark) lerp(color, Color.White, 0.72f) else color, modifier = Modifier.size(18.dp))
        }
        Column {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.textPrimary)
            if (subtitle.isNotBlank()) {
                Text(subtitle, fontSize = 11.sp, color = c.textSecondary)
            }
        }
    }
}

@Composable
fun BrandReceiptPieLogo(brandColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 100f
        // 1. Tilted flat white receipt (-11 deg around 45, 50)
        rotate(degrees = -11f, pivot = Offset(45f * u, 50f * u)) {
            val path = Path().apply {
                for (i in 0..8) {
                    val x = (25f + i * 5f) * u
                    val y = (if (i % 2 == 0) 20f else 16.5f) * u
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                for (i in 0..8) {
                    val x = (65f - i * 5f) * u
                    val y = (if (i % 2 == 0) 78f else 81.5f) * u
                    lineTo(x, y)
                }
                close()
            }
            drawPath(path = path, color = Color.White)
            val l1 = brandColor.copy(alpha = 0.34f)
            val l2 = brandColor.copy(alpha = 0.24f)
            drawLine(l1, Offset(33f * u, 33f * u), Offset(56f * u, 33f * u), strokeWidth = 2.8f * u, cap = StrokeCap.Round)
            drawLine(l1, Offset(33f * u, 42f * u), Offset(52f * u, 42f * u), strokeWidth = 2.8f * u, cap = StrokeCap.Round)
            drawLine(l1, Offset(33f * u, 51f * u), Offset(48f * u, 51f * u), strokeWidth = 2.8f * u, cap = StrokeCap.Round)
            drawLine(l2, Offset(33f * u, 60f * u), Offset(45f * u, 60f * u), strokeWidth = 2.8f * u, cap = StrokeCap.Round)
        }
        // 2. Refined flat pie badge at (65, 52.5)
        val center = Offset(65f * u, 52.5f * u)
        drawCircle(color = brandColor, radius = 19f * u, center = center)
        drawCircle(color = Color.White, radius = 15.8f * u, center = center)
        drawCircle(color = brandColor.copy(alpha = 0.20f), radius = 13.4f * u, center = center)
        val sw = 2.2f * u
        drawCircle(color = brandColor, radius = 13.4f * u, center = center, style = Stroke(width = sw))
        val pPath = Path().apply {
            moveTo(65f * u, 39.1f * u)
            lineTo(65f * u, 52.5f * u)
            lineTo(78.4f * u, 52.5f * u)
        }
        drawPath(path = pPath, color = brandColor, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(brandColor, center, Offset(74.5f * u, 62f * u), strokeWidth = sw, cap = StrokeCap.Round)
    }
}


private fun normalizeMerchantName(raw: String): String {
    var s = raw.trim()
    if (s.isBlank()) return "未备注"
    // Strip trailing transfer remarks & generic goods suffix
    s = s.replace(Regex("""\s*[·•]\s*转账备注.*$"""), "")
    s = s.replace(Regex("""\s*[·•]\s*商品$"""), "")
    // Strip common platform prefixes ("美团 · ", "饿了么 · ", etc.)
    s = s.replace(Regex("""^(美团|饿了么|淘宝|京东|拼多多|抖音|滴滴出行|滴滴)\s*[·•\-]\s*"""), "")
    // Strip trailing app/order suffixes ("-美团App-261218...", "261218111...")
    s = s.replace(Regex("""\-(美团App|大众点评|外卖|订单|门店)[\w\-]*$""", RegexOption.IGNORE_CASE), "")
    s = s.replace(Regex("""[\s\-]*\d{6,}$"""), "")
    return s.trim().ifBlank { raw.trim() }
}
