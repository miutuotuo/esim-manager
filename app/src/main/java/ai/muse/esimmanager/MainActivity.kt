package ai.muse.esimmanager

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

// 设计语言：Claymorphism 软陶土（大圆角、柔和双层阴影、粉彩暖色）
// 配色取 UI/UX Pro Max 的 Pet Tech 暖橙奶油盘，贴合羊驼形象
private val Orange = Color(0xFFF97316)
private val OrangeDeep = Color(0xFFEA580C)
private val Peach = Color(0xFFFDBCB4)
private val Cream = Color(0xFFFFF7ED)
private val Brown = Color(0xFF431407)
private val MutedBrown = Color(0xFF9A6B4F)
private val Mint = Color(0xFF10B981)
private val Danger = Color(0xFFDC2626)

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
                    .put("id", e.id).put("name", e.name).put("number", e.number)
                    .put("carrier", e.carrier).put("expiry", e.expiry).put("note", e.note)
            )
        }
        prefs.edit().putString("entries", arr.toString()).apply()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@Composable
fun App() {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFFFFAB91), background = Color(0xFF1C120B),
            surface = Color(0xFF2C1D12), onBackground = Color(0xFFFFE8D6), onSurface = Color(0xFFFFE8D6)
        )
    } else {
        lightColorScheme(
            primary = OrangeDeep, background = Cream, surface = Color.White,
            onBackground = Brown, onSurface = Brown
        )
    }
    MaterialTheme(colorScheme = scheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            MainScreen()
        }
    }
}

@Composable
fun MainScreen() {
    var tab by remember { mutableStateOf(0) }
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    (fadeIn() + slideInHorizontally { it / 6 }) togetherWith fadeOut()
                },
                label = "tab"
            ) { current ->
                when (current) {
                    0 -> LedgerPage()
                    1 -> WritePage()
                    else -> GuidePage()
                }
            }
        }
        FloatingNav(
            tab = tab,
            onSelect = { tab = it },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)
        )
    }
}

@Composable
fun FloatingNav(tab: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val items = listOf(
        Triple(Icons.Filled.SimCard, "台账", 0),
        Triple(Icons.Filled.QrCodeScanner, "写卡", 1),
        Triple(Icons.AutoMirrored.Filled.MenuBook, "指南", 2)
    )
    Row(
        modifier = modifier
            .shadow(16.dp, RoundedCornerShape(32.dp), ambientColor = Orange.copy(alpha = 0.25f))
            .clip(RoundedCornerShape(32.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (icon, label, index) ->
            val selected = tab == index
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        if (selected) Brush.horizontalGradient(listOf(Orange, OrangeDeep))
                        else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    icon, contentDescription = label,
                    tint = if (selected) Color.White else MutedBrown,
                    modifier = Modifier.size(22.dp)
                )
                if (selected) {
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
fun HeroHeader(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(28.dp), ambientColor = Orange.copy(alpha = 0.35f))
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Orange, OrangeDeep, Color(0xFFC2410C))))
            .padding(22.dp)
    ) {
        // 装饰圆，营造软陶土层次
        Box(
            modifier = Modifier.align(Alignment.TopEnd).size(110.dp)
                .clip(CircleShape).background(Color.White.copy(alpha = 0.14f))
        )
        Box(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 64.dp).size(56.dp)
                .clip(CircleShape).background(Peach.copy(alpha = 0.35f))
        )
        Column {
            Text("🦙 eSIM管家", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = Color.White.copy(alpha = 0.88f), fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

fun daysLeft(expiry: String): Long? {
    if (expiry.isBlank()) return null
    return try {
        ChronoUnit.DAYS.between(
            LocalDate.now(),
            LocalDate.parse(expiry.trim(), DateTimeFormatter.ISO_LOCAL_DATE)
        )
    } catch (e: Exception) {
        null
    }
}

@Composable
fun LedgerPage() {
    val context = LocalContext.current
    val store = remember { LedgerStore(context) }
    val entries = remember { mutableStateListOf<SimEntry>().apply { addAll(store.load()) } }
    var editing by remember { mutableStateOf<SimEntry?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { HeroHeader("我的号码", "保号到期日填上，这里帮你数日子。") }
            if (entries.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("📭", fontSize = 36.sp)
                            Spacer(Modifier.height(8.dp))
                            Text("还没有号码，点右下角加一个", color = MutedBrown)
                        }
                    }
                }
            }
            items(entries, key = { it.id }) { entry ->
                EntryCard(
                    entry = entry,
                    onEdit = { editing = entry; showDialog = true },
                    onDelete = { entries.remove(entry); store.save(entries) }
                )
            }
        }
        FloatingActionButton(
            onClick = { editing = SimEntry(); showDialog = true },
            containerColor = OrangeDeep,
            contentColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 96.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "新增")
        }
    }

    if (showDialog) {
        EntryDialog(
            initial = editing ?: SimEntry(),
            onDismiss = { showDialog = false },
            onSave = { saved ->
                val idx = entries.indexOfFirst { it.id == saved.id }
                if (idx >= 0) entries[idx] = saved else entries.add(saved)
                store.save(entries)
                showDialog = false
            }
        )
    }
}

@Composable
fun EntryCard(entry: SimEntry, onEdit: () -> Unit, onDelete: () -> Unit) {
    val left = daysLeft(entry.expiry)
    val (badgeText, badgeColor) = when {
        entry.expiry.isBlank() -> "未填到期日" to MutedBrown
        left == null -> "日期格式不对" to Danger
        left < 0 -> "已过期 ${-left} 天" to Danger
        left <= 30 -> "还剩 $left 天" to OrangeDeep
        else -> "还剩 $left 天" to Mint
    }
    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(Peach, Orange))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.SimCard, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.name.ifBlank { "未命名" }, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (entry.carrier.isNotBlank()) {
                        Text(entry.carrier, fontSize = 13.sp, color = MutedBrown)
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "编辑", tint = MutedBrown)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "删除", tint = MutedBrown)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                entry.number,
                fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace, color = OrangeDeep
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(badgeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (badgeColor == Danger) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                            contentDescription = null, tint = badgeColor, modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(badgeText, color = badgeColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (entry.expiry.isNotBlank() && left != null) {
                    Spacer(Modifier.width(10.dp))
                    Text("到期 ${entry.expiry}", fontSize = 13.sp, color = MutedBrown)
                }
            }
            if (left != null && left in 0..365) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { (left / 365f).coerceIn(0f, 1f) },
                    color = badgeColor,
                    trackColor = badgeColor.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                )
            }
            if (entry.note.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(entry.note, fontSize = 13.sp, color = MutedBrown, lineHeight = 19.sp)
            }
        }
    }
}

@Composable
fun EntryDialog(initial: SimEntry, onDismiss: () -> Unit, onSave: (SimEntry) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var number by remember { mutableStateOf(initial.number) }
    var carrier by remember { mutableStateOf(initial.carrier) }
    var expiry by remember { mutableStateOf(initial.expiry) }
    var note by remember { mutableStateOf(initial.note) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Orange, focusedLabelColor = OrangeDeep
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("号码条目", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("名称") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp), colors = fieldColors)
                OutlinedTextField(number, { number = it }, label = { Text("号码") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp), colors = fieldColors)
                OutlinedTextField(carrier, { carrier = it }, label = { Text("运营商") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp), colors = fieldColors)
                OutlinedTextField(expiry, { expiry = it }, label = { Text("保号到期日 2027-12-30") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp), colors = fieldColors)
                OutlinedTextField(note, { note = it }, label = { Text("备注") },
                    shape = RoundedCornerShape(16.dp), colors = fieldColors)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(initial.copy(name = name, number = number, carrier = carrier, expiry = expiry, note = note))
                },
                colors = ButtonDefaults.buttonColors(containerColor = OrangeDeep),
                shape = RoundedCornerShape(14.dp)
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = MutedBrown) } }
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
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        HeroHeader("写卡", "扫运营商的 eSIM 二维码，写卡那一下交给官方 EasyEUICC。")

        // 扫码大卡
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth().clickable {
                val options = GmsBarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                    .enableAutoZoom()
                    .build()
                GmsBarcodeScanning.getClient(context, options)
                    .startScan()
                    .addOnSuccessListener { barcode ->
                        val raw = barcode.rawValue
                        if (raw.isNullOrBlank()) {
                            Toast.makeText(context, "没扫到内容", Toast.LENGTH_SHORT).show()
                        } else {
                            code = raw
                        }
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "扫码失败：${it.message}", Toast.LENGTH_LONG).show()
                    }
            }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(76.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Peach, Orange))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = "扫码", tint = Color.White, modifier = Modifier.size(40.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text("点这里扫码", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("对准运营商邮件里的 eSIM 二维码", fontSize = 13.sp, color = MutedBrown)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f).height(1.dp).background(MutedBrown.copy(alpha = 0.3f)))
            Text("  或粘贴激活码  ", fontSize = 13.sp, color = MutedBrown)
            Box(modifier = Modifier.weight(1f).height(1.dp).background(MutedBrown.copy(alpha = 0.3f)))
        }

        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            label = { Text("LPA 激活码") },
            placeholder = { Text("LPA:1\$rsp.example.com\$matching-id") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Orange, focusedLabelColor = OrangeDeep,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )
        OutlinedButton(
            onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                if (text.isNullOrBlank()) {
                    Toast.makeText(context, "剪贴板是空的", Toast.LENGTH_SHORT).show()
                } else {
                    code = text
                }
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp), tint = OrangeDeep)
            Spacer(Modifier.width(6.dp))
            Text("从剪贴板粘贴", color = OrangeDeep, fontWeight = FontWeight.SemiBold)
        }

        if (trimmed.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (valid) Mint.copy(alpha = 0.1f) else Danger.copy(alpha = 0.08f)
                ),
                modifier = Modifier.fillMaxWidth()
                    .border(1.dp, (if (valid) Mint else Danger).copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (valid) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Mint, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("激活码有效", fontWeight = FontWeight.Bold, color = Mint)
                        }
                        Text("SM-DP+ 地址：${parts[1]}", fontSize = 14.sp)
                        Text("Matching ID：${parts[2]}", fontSize = 14.sp)
                        if (parts.size > 3 && parts[3].isNotBlank()) {
                            Text("需要确认码，向运营商索取", fontSize = 14.sp, color = OrangeDeep)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = Danger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("这不像 LPA 激活码", fontWeight = FontWeight.Bold, color = Danger)
                        }
                        Text("格式应为 LPA:1\$地址\$ID", fontSize = 14.sp)
                    }
                }
            }
        }

        Button(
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
            colors = ButtonDefaults.buttonColors(containerColor = OrangeDeep, disabledContainerColor = MutedBrown.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().height(58.dp),
            shape = RoundedCornerShape(20.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
        ) {
            Text("交给 EasyEUICC 写卡", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "写卡前确认：小白卡已插好、手机联网、激活码没被用过。下载完成后在 EasyEUICC 里启用新号码，开关飞行模式搜网。小白卡的 ARA-M 白名单只认官方签名，所以这一步借它的手。",
            fontSize = 13.sp, color = MutedBrown, lineHeight = 20.sp
        )
    }
}

@Composable
fun GuidePage() {
    val steps = listOf(
        "ClubSIM 香港号开卡" to "官网 clubsim.com.hk 选 eSIM，走常规购物袋凑单：38 港币内地及澳门漫游数据 + 15 港币亚洲数据漫游通行证（中国内地）= 53 港币，凑满首单 50 港币门槛。别点快速开卡入口，容易报错。付款后二维码发邮箱，留好那封邮件。",
        "实名登记" to "护照选「护照」，港澳通行证选「其他旅游证件」，网上拍证件信息页提交。大陆身份证不行。留意发件人 #SIMREG 的抽查短信，超期不核实会停卡。",
        "每年 15 港币保号" to "服务组合到期后 365 天内再买任意组合就顺延一年。最便宜是 15 港币亚洲通行证。超期号码被回收分配给别人，别断供。到期日记到台账页，这里帮你数日子。",
        "小白卡写卡" to "小白卡要带 ARA-M 白名单（问客服确认），安卓手机要支持 OMAPI。插卡后到写卡页扫码，把激活码交给 EasyEUICC 下载启用。一张卡能存多个号，同时启用一个，在 EasyEUICC 里切换。内地漫游收短信免费。",
        "炸卡了怎么办" to "能不能重写看运营商不看卡。ClubSIM 支持：App 里「我的 Club Sim」点号码 → 管理 eSIM → 短信验证 → 重新连接到新装置，生成新二维码，旧配置自动失效。新码写进新小白卡即可。",
        "为什么写卡要跳 EasyEUICC" to "小白卡的 ARA-M 白名单里写的是官方 EasyEUICC 的签名哈希。别的 App 签名对不上，卡插在手机里就拒绝访问。所以本 App 管台账、扫码和提醒，写卡借官方的手。USB 读卡器模式不受此限制。"
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { HeroHeader("指南", "从买小白卡到保号，一步步来。") }
        items(steps.withIndex().toList()) { (index, step) ->
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(20.dp)) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Orange, OrangeDeep))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${index + 1}", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(step.first, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(step.second, fontSize = 14.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f))
                    }
                }
            }
        }
    }
}
