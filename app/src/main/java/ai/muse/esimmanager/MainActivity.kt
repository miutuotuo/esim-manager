package ai.muse.esimmanager

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.net.HttpURLConnection
import java.net.URL
import android.app.NotificationChannel
import android.app.NotificationManager
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.TimeUnit
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiSwitchDefaults
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.mochiGlassMaterials
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

private val Orange = Color(0xFFE65100)
private val Cream = Color(0xFFFFF8EE)
private val Brown = Color(0xFF3E2723)

data class SimEntry(
    val id: String = UUID.randomUUID().toString(),
    var name: String = "",
    var number: String = "",
    var carrier: String = "",
    var expiry: String = "",
    var note: String = ""
)

class LedgerStore(context: Context) {
    private val prefs = context.getSharedPreferences("ledger", Context.MODE_PRIVATE)

    fun load(): MutableList<SimEntry> {
        val raw = prefs.getString("entries", null)
        if (raw == null) {
            return mutableListOf(
                SimEntry(
                    name = "ClubSIM 香港号",
                    number = "+852 待填写",
                    carrier = "ClubSIM (csl)",
                    expiry = "",
                    note = "每年买 15 港币亚洲通行证保号"
                )
            )
        }
        val list = mutableListOf<SimEntry>()
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                SimEntry(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    name = o.optString("name"),
                    number = o.optString("number"),
                    carrier = o.optString("carrier"),
                    expiry = o.optString("expiry"),
                    note = o.optString("note")
                )
            )
        }
        return list
    }

    fun save(entries: List<SimEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("name", e.name)
                    .put("number", e.number)
                    .put("carrier", e.carrier)
                    .put("expiry", e.expiry)
                    .put("note", e.note)
            )
        }
        prefs.edit().putString("entries", arr.toString()).apply()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = PeriodicWorkRequestBuilder<ExpiryWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "expiry-check", ExistingPeriodicWorkPolicy.KEEP, request
        )
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        if (getSharedPreferences("remote", MODE_PRIVATE).getBoolean("enabled", false)) {
            RemoteServer.start(this)
            RelayPoller.start(this)
        }
        setContent { App() }
    }
}

@Composable
fun App() {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) {
        darkColorScheme(primary = Color(0xFFE65100), onPrimary = Color.White, background = Color(0xFF17110D), surface = Color(0xFF2A1F18), onBackground = Color(0xFFF5EDE4), onSurface = Color(0xFFF5EDE4))
    } else {
        lightColorScheme(primary = Orange, background = Cream, surface = Color.White, onBackground = Brown, onSurface = Brown)
    }
    val mochiController = remember { ThemeController(ColorSchemeMode.System, keyColor = Color(0xFFD84315)).apply { contrastLevel = 0.7 } }
    MochiTheme(controller = mochiController, materials = mochiGlassMaterials()) {
        MaterialTheme(colorScheme = scheme) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                MainScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    var tab by remember { mutableStateOf(0) }
    val context = LocalContext.current
    var updateInfo by remember { mutableStateOf<Pair<String, String>?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        checkUpdate { tag, url ->
            if (tag != null && isNewer(tag, "3.1")) updateInfo = tag to url
        }
    }
    updateInfo?.let { (tag, url) ->
        AlertDialog(
            onDismissRequest = { updateInfo = null },
            title = { Text("有新版本 $tag") },
            text = { Text("点下载去 GitHub Release 拿新版 APK，覆盖安装即可。") },
            confirmButton = {
                MochiButton(style = MochiButtonStyle.Filled, colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled).copy(container = Color(0xFFD84315), content = Color.White), onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    updateInfo = null
                }) { Text("下载", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { updateInfo = null }) { Text("以后再说") } }
        )
    }
    val tabs = remember {
        persistentListOf(
            MochiTabItem("台账") { tint -> MochiLucideIcon("wallet", tint = tint) },
            MochiTabItem("写卡") { tint -> MochiLucideIcon("qr-code", tint = tint) },
            MochiTabItem("指南") { tint -> MochiLucideIcon("smartphone", tint = tint) },
            MochiTabItem("设置") { tint -> MochiLucideIcon("settings", tint = tint) },
        )
    }
    MochiTabScaffold(items = tabs) { index ->
        Box(modifier = Modifier.fillMaxSize().padding(top = 48.dp)) {
            when (index) {
                0 -> LedgerPage()
                1 -> WritePage()
                2 -> GuidePage()
                else -> SettingsPage()
            }
        }
    }
}

fun daysLeft(expiry: String): Long? {
    if (expiry.isBlank()) return null
    return try {
        val date = LocalDate.parse(expiry.trim(), DateTimeFormatter.ISO_LOCAL_DATE)
        ChronoUnit.DAYS.between(LocalDate.now(), date)
    } catch (e: Exception) {
        null
    }
}

@Composable
fun LedgerPage() {
    val context = LocalContext.current
    val store = remember { LedgerStore(context) }
    val entries = remember { mutableStateListOf<SimEntry>().apply { addAll(store.load()) } }
    fun refresh() { val fresh = store.load(); entries.clear(); entries.addAll(fresh) }
    val lifecycle = (context as? androidx.activity.ComponentActivity)?.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycle?.addObserver(obs)
        onDispose { lifecycle?.removeObserver(obs) }
    }
    var editing by remember { mutableStateOf<SimEntry?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(showDialog) {
        while (!showDialog) { kotlinx.coroutines.delay(3000); refresh() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("我的号码", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("保号到期日填上，这里帮你数日子。", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                Spacer(Modifier.height(4.dp))
            }
            items(entries, key = { it.id }) { entry ->
                val left = daysLeft(entry.expiry)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.name.ifBlank { "未命名" }, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    entry.number + "  ⧉",
                                    fontSize = 16.sp, color = Orange, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(android.content.ClipData.newPlainText("number", entry.number))
                                        Toast.makeText(context, "号码已复制", Toast.LENGTH_SHORT).show()
                                    }
                                )
                                if (entry.carrier.isNotBlank()) Text(entry.carrier, fontSize = 13.sp)
                            }
                            IconButton(onClick = { editing = entry; showDialog = true }) {
                                Icon(Icons.Filled.Edit, contentDescription = "编辑")
                            }
                            IconButton(onClick = {
                                val fresh = store.load(); fresh.removeAll { it.id == entry.id }
                                store.save(fresh); refresh()
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = "删除")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        when {
                            entry.expiry.isBlank() -> Text("保号到期日：未填写", fontSize = 13.sp)
                            left == null -> Text("到期日格式不对，用 2027-12-30 这种", fontSize = 13.sp, color = Color.Red)
                            left < 0 -> Text("已过期 ${-left} 天！号码可能已被回收", fontSize = 14.sp, color = Color.Red, fontWeight = FontWeight.Bold)
                            left <= 30 -> Text("还剩 $left 天到期，记得续保号（${entry.expiry}）", fontSize = 14.sp, color = Orange, fontWeight = FontWeight.Bold)
                            else -> Text("还剩 $left 天（到期 ${entry.expiry}）", fontSize = 14.sp)
                        }
                        if (entry.note.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(entry.note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(130.dp)) }
        }
        FloatingActionButton(
            onClick = { editing = SimEntry(); showDialog = true },
            containerColor = Orange,
            contentColor = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 110.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "新增")
        }
    }

    if (showDialog) {
        EntryDialog(
            initial = editing ?: SimEntry(),
            onDismiss = { showDialog = false },
            onSave = { saved ->
                val fresh = store.load()
                val idx = fresh.indexOfFirst { it.id == saved.id }
                if (idx >= 0) fresh[idx] = saved else fresh.add(saved)
                store.save(fresh); refresh()
                showDialog = false
            }
        )
    }
}

@Composable
fun EntryDialog(initial: SimEntry, onDismiss: () -> Unit, onSave: (SimEntry) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var number by remember { mutableStateOf(initial.number) }
    var carrier by remember { mutableStateOf(initial.carrier) }
    var expiry by remember { mutableStateOf(initial.expiry) }
    var note by remember { mutableStateOf(initial.note) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("号码条目") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MochiTextField(value = name, onValueChange = { name = it }, placeholder = "名称")
                MochiTextField(value = number, onValueChange = { number = it }, placeholder = "号码")
                MochiTextField(value = carrier, onValueChange = { carrier = it }, placeholder = "运营商")
                MochiTextField(value = expiry, onValueChange = { expiry = it }, placeholder = "保号到期日 2027-12-30")
                MochiTextField(value = note, onValueChange = { note = it }, placeholder = "备注")
            }
        },
        confirmButton = {
            MochiButton(style = MochiButtonStyle.Filled, colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled).copy(container = Color(0xFFD84315), content = Color.White), 
                onClick = {
                    onSave(initial.copy(name = name, number = number, carrier = carrier, expiry = expiry, note = note))
                }
            ) { Text("保存", color = Color.White) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun WritePage() {
    val context = LocalContext.current
    var code by remember { mutableStateOf("") }
    val trimmed = code.trim()
    val parts = trimmed.removePrefix("LPA:").split("$")
    val valid = trimmed.startsWith("LPA:1$") && parts.size >= 3 && parts[1].isNotBlank()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("写卡", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            "扫运营商给的 eSIM 二维码，或粘贴 LPA 激活码。写卡那一下交给官方 EasyEUICC——小白卡的 ARA-M 白名单只认它的签名。",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        MochiTextField(
            value = code,
            onValueChange = { code = it },
            placeholder = "LPA 激活码 LPA:1\$rsp.example.com\$matching-id",
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MochiButton(style = MochiButtonStyle.Glass, onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                if (text.isNullOrBlank()) {
                    Toast.makeText(context, "剪贴板是空的", Toast.LENGTH_SHORT).show()
                } else {
                    code = text
                }
            }) {
                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("粘贴")
            }
            val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
                val raw = result.contents
                if (raw.isNullOrBlank()) {
                    Toast.makeText(context, "没扫到内容", Toast.LENGTH_SHORT).show()
                } else {
                    code = raw
                }
            }
            MochiButton(style = MochiButtonStyle.Glass, onClick = {
                val options = ScanOptions()
                    .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    .setPrompt("对准 eSIM 二维码")
                    .setBeepEnabled(false)
                    .setOrientationLocked(true)
                scanLauncher.launch(options)
            }) {
                Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("扫码")
            }
        }
        val imageLauncher = rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.GetContent()
        ) { uri ->
            if (uri != null) {
                try {
                    val input = context.contentResolver.openInputStream(uri)
                    val bitmap = BitmapFactory.decodeStream(input)
                    input?.close()
                    val pixels = IntArray(bitmap.width * bitmap.height)
                    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                    val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
                    val result = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)))
                    code = result.text
                } catch (e: Exception) {
                    Toast.makeText(context, "这张图里没识别到二维码", Toast.LENGTH_SHORT).show()
                }
            }
        }
        MochiButton(style = MochiButtonStyle.Glass, 
            onClick = { imageLauncher.launch("image/*") },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("从相册选二维码图片") }
        val easyInstalled = remember {
            val byPackage = listOf("im.angry.easyeuicc", "ee.nekoko.nlpa").any { pkg ->
                try { context.packageManager.getPackageInfo(pkg, 0); true }
                catch (e: Exception) { false }
            }
            val byIntent = context.packageManager.queryIntentActivities(
                Intent(Intent.ACTION_VIEW, Uri.parse("lpa:1\$example.com\$id")), 0
            ).isNotEmpty()
            byPackage || byIntent
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (easyInstalled) "EasyEUICC：已安装 ✓" else "EasyEUICC：未安装",
                fontSize = 14.sp,
                color = if (easyInstalled) Color(0xFF10B981) else Color.Red,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                if (easyInstalled) {
                    val launch = context.packageManager.getLaunchIntentForPackage("im.angry.easyeuicc")
                    if (launch != null) context.startActivity(launch)
                    else Toast.makeText(context, "从桌面打开 EasyEUICC", Toast.LENGTH_SHORT).show()
                } else {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://easyeuicc.org")))
                }
            }) { Text(if (easyInstalled) "打开" else "去下载") }
        }
        if (trimmed.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (valid) {
                        Text("SM-DP+ 地址：${parts[1]}", fontSize = 14.sp)
                        Text("Matching ID：${parts[2]}", fontSize = 14.sp)
                        if (parts.size > 3 && parts[3].isNotBlank()) {
                            Text("确认码：需要运营商提供", fontSize = 14.sp)
                        }
                    } else {
                        Text("这不像 LPA 激活码，格式应为 LPA:1\$地址\$ID", color = Color.Red, fontSize = 14.sp)
                    }
                }
            }
        }
        MochiButton(style = MochiButtonStyle.Filled, colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled).copy(container = Color(0xFFD84315), content = Color.White), 
            onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
                val handlers = context.packageManager.queryIntentActivities(intent, 0)
                if (handlers.isEmpty()) {
                    Toast.makeText(context, "还没装 EasyEUICC，先去下载", Toast.LENGTH_LONG).show()
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://easyeuicc.org")))
                } else {
                    context.startActivity(intent)
                }
            },
            enabled = valid,
                        modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text("交给 EasyEUICC 写卡", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Text(
            "写卡前确认：小白卡已插好、手机联网、激活码没被用过。下载完成后在 EasyEUICC 里启用新号码，重启或开关飞行模式搜网。",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
    }
}

@Composable
fun GuidePage() {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("指南", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        GuideCard(
            "ClubSIM 香港号开卡",
            "官网 clubsim.com.hk 选 eSIM，走常规购物袋凑单：38 港币内地及澳门漫游数据 + 15 港币亚洲数据漫游通行证（中国内地）= 53 港币，凑满首单 50 港币门槛。别点快速开卡入口，容易报错。付款后二维码发邮箱，留好那封邮件。"
        )
        GuideCard(
            "实名登记",
            "护照选「护照」，港澳通行证选「其他旅游证件」，网上拍证件信息页提交。大陆身份证不行。留意发件人 #SIMREG 的抽查短信，超期不核实会停卡。"
        )
        GuideCard(
            "每年 15 港币保号",
            "服务组合到期后 365 天内再买任意组合就顺延一年。最便宜是 15 港币亚洲通行证。超期号码被回收分配给别人，别断供。到期日记到台账页，这里帮你数日子。"
        )
        GuideCard(
            "小白卡写卡",
            "小白卡要带 ARA-M 白名单（问客服确认），安卓手机要支持 OMAPI。插卡后用本页扫码，把激活码交给 EasyEUICC 下载启用。一张卡能存多个号，同时启用一个，在 EasyEUICC 里切换。内地漫游收短信免费，不能打电话发短信（另买组合除外）。"
        )
        GuideCard(
            "炸卡了怎么办",
            "能不能重写看运营商不看卡。ClubSIM 支持：App 里「我的 Club Sim」点号码 → 管理 eSIM → 短信验证 → 重新连接到新装置，生成新二维码，旧配置自动失效。新码写进新小白卡即可。"
        )
        GuideCard(
            "为什么写卡要跳 EasyEUICC",
            "小白卡的 ARA-M 白名单里写的是官方 EasyEUICC 的签名哈希。别的 App 签名对不上，卡插在手机里就拒绝访问。所以本 App 管台账、扫码和提醒，写卡借官方的手。USB 读卡器模式不受此限制。"
        )
    }
}

@Composable
fun SettingsPage() {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("设置", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        val context = LocalContext.current
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MochiButton(style = MochiButtonStyle.Filled, colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled).copy(container = Color(0xFFD84315), content = Color.White), 
                onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.clubsim.com.hk"))) },
                                modifier = Modifier.weight(1f).height(50.dp)
            ) { Text("ClubSIM 官网", color = Color.White) }
            MochiButton(style = MochiButtonStyle.Glass, 
                onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://easyeuicc.org"))) },
                modifier = Modifier.weight(1f).height(50.dp)
            ) { Text("EasyEUICC 下载") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MochiButton(style = MochiButtonStyle.Glass, 
                onClick = {
                    val entries = LedgerStore(context).load()
                    val arr = JSONArray()
                    entries.forEach { e ->
                        arr.put(JSONObject().put("id", e.id).put("name", e.name).put("number", e.number)
                            .put("carrier", e.carrier).put("expiry", e.expiry).put("note", e.note))
                    }
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("backup", arr.toString()))
                    Toast.makeText(context, "台账备份已复制，粘贴保存好", Toast.LENGTH_LONG).show()
                },
                modifier = Modifier.weight(1f).height(50.dp)
            ) { Text("导出台账备份") }
            MochiButton(style = MochiButtonStyle.Glass, 
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                    try {
                        val arr = JSONArray(text)
                        val list = mutableListOf<SimEntry>()
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            list.add(SimEntry(o.optString("id", java.util.UUID.randomUUID().toString()),
                                o.optString("name"), o.optString("number"), o.optString("carrier"),
                                o.optString("expiry"), o.optString("note")))
                        }
                        LedgerStore(context).save(list)
                        Toast.makeText(context, "导入成功，重启 App 生效", Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "剪贴板里不是台账备份", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.weight(1f).height(50.dp)
            ) { Text("从剪贴板导入") }
        }
        GuideCard(
            "远程接口（缪驼驼直连）",
            "打开后缪驼驼能经中继远程操作：查台账、加号码、推激活码写卡、发通知。令牌别发给别人。"
        )
        var remoteOn by remember {
            mutableStateOf(context.getSharedPreferences("remote", Context.MODE_PRIVATE).getBoolean("enabled", false))
        }
        var remoteToken by remember { mutableStateOf(RemoteServer.token(context)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("远程接口", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            MochiSwitch(colors = MochiSwitchDefaults.colors(checkedTrack = Color(0xFFD84315)), checked = remoteOn, onCheckedChange = { on ->
                remoteOn = on
                context.getSharedPreferences("remote", Context.MODE_PRIVATE).edit().putBoolean("enabled", on).apply()
                if (on) { RemoteServer.start(context); RelayPoller.start(context) } else { RemoteServer.stop(); RelayPoller.stop() }
            })
        }
        if (remoteOn) {
            val addrs = remember { RemoteServer.addresses() }
            Text(
                "地址：" + addrs.joinToString("  ") { "$it:${RemoteServer.PORT}" }.ifBlank { "没拿到 IP，检查 Tailscale" },
                fontSize = 13.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("令牌：$remoteToken", fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("token", remoteToken))
                    Toast.makeText(context, "令牌已复制", Toast.LENGTH_SHORT).show()
                }) { Text("复制") }
                TextButton(onClick = { remoteToken = RemoteServer.regenerateToken(context) }) { Text("换一个") }
            }
        }
        var checking by remember { mutableStateOf(false) }
        MochiButton(style = MochiButtonStyle.Glass, 
            onClick = {
                checking = true
                checkUpdate { tag, url ->
                    checking = false
                    if (tag == null) {
                        Toast.makeText(context, "检查失败，网络不通？", Toast.LENGTH_SHORT).show()
                    } else if (isNewer(tag, "3.1")) {
                        Toast.makeText(context, "有新版本 $tag，正在打开下载页", Toast.LENGTH_SHORT).show()
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } else {
                        Toast.makeText(context, "已是最新版 v3.1", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text(if (checking) "检查中…" else "检查更新（当前 v3.1）") }
    }
}

fun isNewer(tag: String?, current: String): Boolean {
    if (tag == null) return false
    fun parts(v: String) = v.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
    val a = parts(tag); val b = parts(current)
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

fun checkUpdate(callback: (String?, String) -> Unit) {
    Thread {
        var tag: String? = null
        var url = "https://github.com/miutuotuo/esim-manager/releases/latest"
        try {
            val conn = URL("https://api.github.com/repos/miutuotuo/esim-manager/releases/latest")
                .openConnection() as HttpURLConnection
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.connectTimeout = 8000; conn.readTimeout = 8000
            val body = conn.inputStream.bufferedReader().readText()
            val json = JSONObject(body)
            tag = json.optString("tag_name").ifBlank { null }
            val assets = json.optJSONArray("assets")
            if (assets != null && assets.length() > 0) {
                url = assets.getJSONObject(0).optString("browser_download_url", url)
            }
        } catch (e: Exception) {
            tag = null
        }
        android.os.Handler(android.os.Looper.getMainLooper()).post { callback(tag, url) }
    }.start()
}

@Composable
fun GuideCard(title: String, body: String) {
    MochiListSection(header = title) {
        Text(body, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(16.dp))
    }
}


class ExpiryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val entries = LedgerStore(applicationContext).load()
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("expiry", "保号到期提醒", NotificationManager.IMPORTANCE_HIGH)
        )
        entries.forEachIndexed { index, entry ->
            val left = daysLeft(entry.expiry)
            if (left != null && (left == 30L || left == 7L || left == 1L || left < 0)) {
                val text = if (left < 0) "${entry.name} 已过期 ${-left} 天，号码可能被回收！"
                else "${entry.name} 还剩 $left 天到期，记得续保号"
                val notification = NotificationCompat.Builder(applicationContext, "expiry")
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("eSIM管家保号提醒")
                    .setContentText(text)
                    .setAutoCancel(true)
                    .build()
                try { nm.notify(1000 + index, notification) } catch (e: SecurityException) { }
            }
        }
        return Result.success()
    }
}

// ---------- 远程接口：本地 HTTP 服务，缪驼驼经 Tailscale 直连操作 ----------
object RemoteServer {
    @Volatile var running = false
    private var socket: java.net.ServerSocket? = null
    const val PORT = 18765

    fun token(context: Context): String {
        val prefs = context.getSharedPreferences("remote", Context.MODE_PRIVATE)
        var t = prefs.getString("token", null)
        if (t == null) {
            t = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
            prefs.edit().putString("token", t).apply()
        }
        return t
    }

    fun regenerateToken(context: Context): String {
        val t = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
        context.getSharedPreferences("remote", Context.MODE_PRIVATE).edit().putString("token", t).apply()
        return t
    }

    fun addresses(): List<String> {
        val list = mutableListOf<String>()
        try {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val ni = interfaces.nextElement()
                if (!ni.isUp || ni.isLoopback) continue
                val addrs = ni.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is java.net.Inet4Address) list.add(addr.hostAddress ?: "")
                }
            }
        } catch (e: Exception) { }
        return list.filter { it.isNotBlank() }
    }

    fun start(context: Context) {
        if (running) return
        running = true
        val appContext = context.applicationContext
        Thread {
            try {
                socket = java.net.ServerSocket(PORT)
                while (running) {
                    val client = socket?.accept() ?: break
                    Thread { handle(appContext, client) }.start()
                }
            } catch (e: Exception) {
                running = false
            }
        }.start()
    }

    fun stop() {
        running = false
        try { socket?.close() } catch (e: Exception) { }
        socket = null
    }

    private fun handle(context: Context, client: java.net.Socket) {
        try {
            val reader = client.getInputStream().bufferedReader()
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            val method = parts.getOrElse(0) { "" }
            val path = parts.getOrElse(1) { "/" }
            var contentLength = 0
            var auth = ""
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                val lower = line.lowercase()
                if (lower.startsWith("content-length:")) {
                    contentLength = lower.substringAfter(":").trim().toIntOrNull() ?: 0
                }
                if (lower.startsWith("authorization:")) {
                    auth = line.substringAfter(":").trim().removePrefix("Bearer ").trim()
                }
            }
            var body = ""
            if (contentLength > 0) {
                val buf = CharArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val n = reader.read(buf, read, contentLength - read)
                    if (n < 0) break
                    read += n
                }
                body = String(buf, 0, read)
            }
            val (code, json) = route(context, method, path, body, auth)
            val bytes = json.toByteArray(Charsets.UTF_8)
            val out = client.getOutputStream()
            out.write("HTTP/1.1 $code OK\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
            out.write(bytes)
            out.flush()
        } catch (e: Exception) {
        } finally {
            try { client.close() } catch (e: Exception) { }
        }
    }

    private fun route(context: Context, method: String, path: String, body: String, auth: String): Pair<Int, String> {
        if (path == "/ping") return 200 to JSONObject().put("ok", true).put("app", "esim-manager").toString()
        if (auth != token(context)) return 401 to JSONObject().put("ok", false).put("error", "bad token").toString()
        val store = LedgerStore(context)
        return try {
            when {
                method == "GET" && path == "/status" -> {
                    val entries = store.load()
                    200 to JSONObject().put("ok", true)
                        .put("version", "3.1")
                        .put("entries", entries.size)
                        .put("easyeuicc", listOf("im.angry.easyeuicc", "ee.nekoko.nlpa").any { pkg ->
                            try { context.packageManager.getPackageInfo(pkg, 0); true } catch (e: Exception) { false }
                        }).toString()
                }
                method == "GET" && path == "/ledger" -> {
                    val arr = JSONArray()
                    store.load().forEach { e ->
                        arr.put(JSONObject().put("id", e.id).put("name", e.name).put("number", e.number)
                            .put("carrier", e.carrier).put("expiry", e.expiry).put("note", e.note)
                            .put("daysLeft", daysLeft(e.expiry) ?: JSONObject.NULL))
                    }
                    200 to JSONObject().put("ok", true).put("entries", arr).toString()
                }
                method == "POST" && path == "/ledger" -> {
                    val o = JSONObject(body)
                    val entries = store.load()
                    val entry = SimEntry(
                        name = o.optString("name"), number = o.optString("number"),
                        carrier = o.optString("carrier"), expiry = o.optString("expiry"),
                        note = o.optString("note")
                    )
                    entries.add(entry)
                    store.save(entries)
                    notify(context, "缪驼驼远程加了号码", "${entry.name} ${entry.number}")
                    200 to JSONObject().put("ok", true).put("id", entry.id).toString()
                }
                method == "POST" && path == "/write" -> {
                    val lpa = JSONObject(body).optString("lpa").trim()
                    if (!lpa.startsWith("LPA:1$")) {
                        400 to JSONObject().put("ok", false).put("error", "bad lpa").toString()
                    } else {
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(lpa))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                        notify(context, "缪驼驼远程推了激活码", "已跳 EasyEUICC 写卡")
                        200 to JSONObject().put("ok", true).toString()
                    }
                }
                method == "POST" && path == "/notify" -> {
                    val o = JSONObject(body)
                    notify(context, o.optString("title", "eSIM管家"), o.optString("text"))
                    200 to JSONObject().put("ok", true).toString()
                }
                else -> 404 to JSONObject().put("ok", false).put("error", "not found").toString()
            }
        } catch (e: Exception) {
            500 to JSONObject().put("ok", false).put("error", e.message ?: "error").toString()
        }
    }

    private fun notify(context: Context, title: String, text: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("remote", "远程操作", NotificationManager.IMPORTANCE_HIGH)
        )
        val notification = NotificationCompat.Builder(context, "remote")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title).setContentText(text).setAutoCancel(true).build()
        try { nm.notify((System.currentTimeMillis() % 100000).toInt(), notification) }
        catch (e: SecurityException) { }
    }
}

// ---------- 中继轮询：App 主动连服务器取指令 ----------
object RelayPoller {
    @Volatile var polling = false
    private const val BASE = "https://esim.yrf.cc.cd"

    fun start(context: Context) {
        if (polling) return
        polling = true
        val appContext = context.applicationContext
        Thread {
            while (polling) {
                try {
                    val token = RemoteServer.token(appContext)
                    val conn = URL("$BASE/poll").openConnection() as HttpURLConnection
                    conn.setRequestProperty("Authorization", "Bearer $token")
                    conn.connectTimeout = 8000; conn.readTimeout = 8000
                    val body = conn.inputStream.bufferedReader().readText()
                    val commands = JSONObject(body).optJSONArray("commands")
                    if (commands != null) {
                        for (i in 0 until commands.length()) {
                            val cmd = commands.getJSONObject(i)
                            val result = execute(appContext, cmd.optString("action"), cmd.optJSONObject("payload") ?: JSONObject())
                            postResult(token, cmd.optString("id"), result)
                        }
                    }
                } catch (e: Exception) { }
                Thread.sleep(5000)
            }
        }.start()
    }

    fun stop() { polling = false }

    private fun postResult(token: String, id: String, result: JSONObject) {
        try {
            val conn = URL("$BASE/result").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.outputStream.write(JSONObject().put("id", id).put("result", result).toString().toByteArray())
            conn.inputStream.readBytes()
        } catch (e: Exception) { }
    }

    private fun execute(context: Context, action: String, payload: JSONObject): JSONObject {
        val store = LedgerStore(context)
        return try {
            when (action) {
                "status" -> JSONObject().put("ok", true).put("version", "3.1")
                    .put("entries", store.load().size)
                "ledger" -> {
                    val arr = JSONArray()
                    store.load().forEach { e ->
                        arr.put(JSONObject().put("name", e.name).put("number", e.number)
                            .put("carrier", e.carrier).put("expiry", e.expiry)
                            .put("daysLeft", daysLeft(e.expiry) ?: JSONObject.NULL))
                    }
                    JSONObject().put("ok", true).put("entries", arr)
                }
                "add" -> {
                    val entries = store.load()
                    val entry = SimEntry(
                        name = payload.optString("name"), number = payload.optString("number"),
                        carrier = payload.optString("carrier"), expiry = payload.optString("expiry"),
                        note = payload.optString("note")
                    )
                    entries.add(entry); store.save(entries)
                    JSONObject().put("ok", true).put("id", entry.id)
                }
                "write" -> {
                    val lpa = payload.optString("lpa").trim()
                    if (!lpa.startsWith("LPA:1$")) JSONObject().put("ok", false).put("error", "bad lpa")
                    else {
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(lpa))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                        JSONObject().put("ok", true)
                    }
                }
                "notify" -> {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.createNotificationChannel(
                        NotificationChannel("remote", "远程操作", NotificationManager.IMPORTANCE_HIGH)
                    )
                    val n = NotificationCompat.Builder(context, "remote")
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle(payload.optString("title", "缪驼驼"))
                        .setContentText(payload.optString("text")).setAutoCancel(true).build()
                    try { nm.notify((System.currentTimeMillis() % 100000).toInt(), n) }
                    catch (e: SecurityException) { }
                    JSONObject().put("ok", true)
                }
                else -> JSONObject().put("ok", false).put("error", "unknown action")
            }
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message ?: "error")
        }
    }
}
