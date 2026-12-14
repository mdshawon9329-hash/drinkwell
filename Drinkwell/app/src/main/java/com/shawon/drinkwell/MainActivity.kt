package com.shawon.drinkwell

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

val Navy = Color(0xFF071C2C); val Aqua = Color(0xFF00BFD8); val Bg = Color(0xFFF4F8FA)
val Green = Color(0xFF16A36A); val Mute = Color(0xFF5D7385); val Amber = Color(0xFFF0AD4E)
val F: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM, hh:mm a")
fun money(d: Double) = "৳" + String.format("%,.2f", d)

class MainActivity : ComponentActivity(), NfcAdapter.ReaderCallback {
    private val nfc = NfcState()
    private var adapter: NfcAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        adapter = NfcAdapter.getDefaultAdapter(this)
        enableEdgeToEdge()
        setContent { App(nfc) { startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) } }
    }

    override fun onResume() {
        super.onResume()
        nfc.available = adapter != null
        nfc.enabled = adapter?.isEnabled == true
        adapter?.enableReaderMode(
            this, this,
            NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V, null
        )
    }

    override fun onPause() {
        super.onPause()
        adapter?.disableReaderMode(this)
    }

    override fun onTagDiscovered(tag: Tag) {
        if (nfc.status != "scan") return
        nfc.uid = CardReader.mask(tag.id)
        nfc.tech = tag.techList.joinToString { it.substringAfterLast('.') }
        nfc.status = "ok"
    }
}

fun online(c: Context): Boolean {
    val cm = c.getSystemService(ConnectivityManager::class.java)
    val nc = cm.getNetworkCapabilities(cm.activeNetwork)
    return nc?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

@Composable
fun App(n: NfcState, openNfc: () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Aqua, onPrimary = Navy, background = Bg, surface = Color.White)) {
        var splash by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) { delay(1800); splash = false }
        if (splash) Splash() else Main(n, openNfc)
    }
}

@Composable
fun Splash() = Column(
    Modifier.fillMaxSize().background(Navy), Arrangement.Center, Alignment.CenterHorizontally
) {
    Box(Modifier.size(96.dp).clip(RoundedCornerShape(30.dp)).background(Aqua), Alignment.Center) { Text("💧", fontSize = 48.sp) }
    Spacer(Modifier.height(18.dp))
    Text("Drinkwell", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
    Text("Built by Ashraful Islam Shawon", color = Color(0xFF8FB3C4), fontSize = 12.sp)
}

@Composable
fun Main(n: NfcState, openNfc: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var simOffline by remember { mutableStateOf(false) }
    var sync by remember { mutableStateOf<LocalDateTime?>(LocalDateTime.now()) }
    var syncing by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    val offline = simOffline || !online(ctx)
    Column(Modifier.fillMaxSize().background(Bg).systemBarsPadding()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> HomeScreen(offline, sync, syncing) {
                    if (offline) Toast.makeText(ctx, "No internet. Balance cannot be refreshed.", Toast.LENGTH_SHORT).show()
                    else scope.launch { syncing = true; delay(1200); sync = LocalDateTime.now(); syncing = false }
                }
                1 -> ScanScreen(n, openNfc)
                2 -> HistoryScreen()
                3 -> AnalyticsScreen()
                else -> if (settings) SettingsScreen(simOffline, { simOffline = it }) { settings = false }
                else ProfileScreen { settings = true }
            }
        }
        BottomBar(tab) { tab = it; settings = false }
    }
}

@Composable
fun BottomBar(sel: Int, onSel: (Int) -> Unit) {
    val items = listOf("⌂" to "Home", "◉" to "Scan", "☰" to "History", "▥" to "Analytics", "☺" to "Profile")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Color.White).padding(vertical = 8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        items.forEachIndexed { i, (ic, label) ->
            val on = sel == i
            Column(Modifier.weight(1f).clickable { onSel(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                if (i == 1) Box(Modifier.offset(y = (-18).dp).size(58.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Aqua, Color(0xFF0089A8)))), Alignment.Center) {
                    Text(ic, color = Color.White, fontSize = 26.sp)
                } else Text(ic, fontSize = 22.sp, color = if (on) Aqua else Mute)
                Text(label, fontSize = 11.sp, color = if (on) Aqua else Mute, modifier = if (i == 1) Modifier.offset(y = (-14).dp) else Modifier)
            }
        }
    }
}

@Composable
fun Box2(c: @Composable ColumnScope.() -> Unit) = Card(
    Modifier.fillMaxWidth().padding(bottom = 14.dp), RoundedCornerShape(22.dp),
    CardDefaults.cardColors(containerColor = Color.White), CardDefaults.cardElevation(4.dp)
) { Column(Modifier.padding(16.dp), content = c) }

@Composable
fun Banner(t: String) = Text(t, fontSize = 12.sp, color = Color(0xFFB9791F),
    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(12.dp)).background(Amber.copy(.18f)).padding(10.dp))

@Composable
fun H(t: String) = Text(t, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Navy, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))

@Composable
fun TxRow(t: Tx) = Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background((if (t.recharge) Green else Aqua).copy(.15f)), Alignment.Center) { Text(if (t.recharge) "⚡" else "💧") }
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
        Text(if (t.recharge) "Recharge" else "Water collection · ${t.liters} L", fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp)
        Text("${t.time.format(F)} · ${t.ref}", fontSize = 11.sp, color = Mute)
    }
    Column(horizontalAlignment = Alignment.End) {
        Text((if (t.recharge) "+" else "−") + money(abs(t.amount)), fontWeight = FontWeight.Bold, color = if (t.recharge) Green else Navy, fontSize = 14.sp)
        Text("${money(t.prev)} → ${money(t.cur)}", fontSize = 10.sp, color = Mute)
    }
}

@Composable
fun HomeScreen(offline: Boolean, sync: LocalDateTime?, syncing: Boolean, onRefresh: () -> Unit) {
    val all = DemoApi.txs
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column { Text("Welcome back", color = Mute, fontSize = 13.sp); Text("Drinkwell", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Navy) }
            Text(if (offline) "● Offline" else "● Online", color = if (offline) Amber else Green, fontWeight = FontWeight.SemiBold)
        }
        Banner("DEMO DATA: balance and history are sample values, not a live card.")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Navy, Color(0xFF0A3550), Aqua))).padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text("Available balance", color = Color(0xFFBBCCDD)); Text("● Card linked", color = Color.White, fontSize = 12.sp) }
            Text(money(DemoApi.txs.first().cur), color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
            Text("DW-••••-4821 · Last sync: ${sync?.format(F) ?: "never"}", color = Color(0xFFBBCCDD), fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))
            Button(onRefresh, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Navy)) {
                Text(if (syncing) "Syncing…" else "↻ Refresh Balance", fontWeight = FontWeight.SemiBold)
            }
        }
        if (offline) Banner("Offline mode: live balance unavailable. Reconnect to sync.")
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box2 { Text("Total consumption", color = Mute, fontSize = 12.sp); Text("${all.sumOf { it.liters }} L", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            Box2 { Text("Card status", color = Mute, fontSize = 12.sp); Text("Connected", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Green) }
        }
        H("Recharge history"); Box2 { all.filter { it.recharge }.take(3).forEach { TxRow(it) } }
        H("Recent transactions"); Box2 { all.take(5).forEach { TxRow(it) } }
    }
}

@Composable
fun ScanScreen(n: NfcState, openNfc: () -> Unit) {
    val p by rememberInfiniteTransition(label = "r").animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "p")
    LaunchedEffect(n.status) { if (n.status == "scan") { delay(15000); if (n.status == "scan") n.status = "fail" } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Scan NFC", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
        if (!n.available || !n.enabled) {
            Spacer(Modifier.height(50.dp))
            Text("⦸", fontSize = 60.sp, color = Mute)
            Text(if (!n.available) "This device has no NFC" else "NFC is turned off", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Enable NFC to scan your Drinkwell Card.", color = Mute)
            if (n.available) { Spacer(Modifier.height(16.dp)); Button(openNfc, shape = RoundedCornerShape(16.dp)) { Text("Open NFC settings") } }
            return@Column
        }
        Box(Modifier.padding(top = 14.dp).size(200.dp, 90.dp)) {
            Box(Modifier.offset(x = 10.dp).size(60.dp, 90.dp).clip(RoundedCornerShape(14.dp)).background(Navy))
            Box(Modifier.offset(x = (84 - 26 * abs(2 * p - 1)).dp, y = 22.dp).size(100.dp, 62.dp).clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Aqua, Green))), Alignment.Center) { Text("DRINKWELL", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }
        Box(Modifier.size(230.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                if (n.status == "scan") for (i in 0..2) {
                    val q = (p + i / 3f) % 1f
                    drawCircle(Aqua.copy(alpha = 1f - q), radius = size.minDimension / 2 * q, style = Stroke(4f))
                }
            }
            Box(Modifier.size(96.dp).clip(CircleShape).background(Navy), Alignment.Center) { Text(if (n.status == "ok") "✓" else "◉", color = Aqua, fontSize = 40.sp) }
        }
        val (label, col) = when (n.status) { "scan" -> "Scanning…" to Amber; "ok" -> "Card Detected" to Green; "fail" -> "Scan Failed" to Color(0xFFD9534F); else -> "NFC Ready" to Aqua }
        Text(label, color = col, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(col.copy(.15f)).padding(horizontal = 14.dp, vertical = 6.dp))
        Text("Hold your Drinkwell Card near your phone.", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp), textAlign = TextAlign.Center)
        Text("Place it against the back of your Motorola Edge 70.", color = Mute, fontSize = 13.sp, modifier = Modifier.padding(bottom = 14.dp))
        if (n.status == "ok") Box2 {
            Text("Detected tag", color = Mute, fontSize = 12.sp)
            Text("UID: ${n.uid}", fontWeight = FontWeight.SemiBold); Text("Tech: ${n.tech}")
            Banner("A UID alone does not reveal a balance. Balance comes from the authorized Drinkwell backend once the official protocol/API is integrated.")
        }
        if (n.status == "fail") Banner("Could not read the card. Hold it steady against the back of the phone.")
        Button({ n.status = "scan"; n.uid = ""; n.tech = "" }, Modifier.fillMaxWidth(), enabled = n.status != "scan", shape = RoundedCornerShape(16.dp)) {
            Text(if (n.status == "ready") "Start scan" else if (n.status == "scan") "Scanning…" else "Retry", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun HistoryScreen() {
    var f by remember { mutableStateOf("30") }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    val now = LocalDateTime.now()
    val list = DemoApi.txs.filter {
        when (f) {
            "1" -> it.time.toLocalDate() == LocalDate.now()
            "7" -> it.time.isAfter(now.minusDays(7))
            "30" -> it.time.isAfter(now.minusDays(30))
            else -> {
                val a = runCatching { LocalDate.parse(from) }.getOrNull(); val b = runCatching { LocalDate.parse(to) }.getOrNull()
                (a == null || !it.time.toLocalDate().isBefore(a)) && (b == null || !it.time.toLocalDate().isAfter(b))
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("History", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
        Text("Demo transactions", color = Mute, fontSize = 13.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("1" to "Today", "7" to "Last 7 days", "30" to "Last 30 days", "c" to "Custom").forEach { (k, l) ->
                FilterChip(f == k, { f = k }, { Text(l) })
            }
        }
        if (f == "c") Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
            OutlinedTextField(from, { from = it }, Modifier.weight(1f), label = { Text("From YYYY-MM-DD") }, singleLine = true)
            OutlinedTextField(to, { to = it }, Modifier.weight(1f), label = { Text("To YYYY-MM-DD") }, singleLine = true)
        }
        Box2 { if (list.isEmpty()) Text("No transactions in this range.", color = Mute) else list.forEach { TxRow(it) } }
    }
}

@Composable
fun AnalyticsScreen() {
    val today = LocalDate.now()
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val v = days.map { d -> DemoApi.txs.filter { it.time.toLocalDate() == d }.sumOf { it.liters } }
    val m = (v.maxOrNull() ?: 1).coerceAtLeast(1)
    val l30 = DemoApi.txs.filter { it.time.isAfter(LocalDateTime.now().minusDays(30)) && !it.recharge }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("Analytics", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
        Text("Demo data, last 7 days (liters)", color = Mute, fontSize = 13.sp, modifier = Modifier.padding(bottom = 14.dp))
        Box2 {
            Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                v.forEach { x -> Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$x", fontSize = 10.sp, color = Mute)
                    Box(Modifier.fillMaxWidth().height((110f * x / m).coerceAtLeast(4f).dp).clip(RoundedCornerShape(8.dp)).background(Aqua))
                } }
            }
            Row(Modifier.fillMaxWidth()) { days.forEach { Text(it.dayOfWeek.name.take(3), Modifier.weight(1f), fontSize = 10.sp, color = Mute, textAlign = TextAlign.Center) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box2 { Text("30-day usage", color = Mute, fontSize = 12.sp); Text("${l30.sumOf { it.liters }} L", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            Box2 { Text("30-day spend", color = Mute, fontSize = 12.sp); Text(money(-l30.sumOf { it.amount }), fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun ProfileScreen(openSettings: () -> Unit) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(76.dp).clip(CircleShape).background(Aqua), Alignment.Center) { Text("☺", fontSize = 36.sp) }
        Text("Demo User", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
    }
    Box2 {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.SpaceBetween) { Text("Linked card"); Text("DW-••••-4821", fontWeight = FontWeight.Bold) }
        Row(Modifier.fillMaxWidth().clickable { openSettings() }, Arrangement.SpaceBetween) { Text("Settings"); Text("›", fontWeight = FontWeight.Bold) }
    }
    H("About")
    Box2 {
        listOf("App Name" to "Drinkwell NFC Smart Card", "Developer" to "Ashraful Islam Shawon",
            "Developer Credit" to "Built by Ashraful Islam Shawon", "Version" to "1.0.0").forEach { (a, b) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), Arrangement.SpaceBetween) { Text(a, color = Mute); Text(b, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
fun SettingsScreen(sim: Boolean, onSim: (Boolean) -> Unit, back: () -> Unit) = Column(Modifier.fillMaxSize().padding(18.dp)) {
    Text("‹ Back", color = Aqua, modifier = Modifier.clickable { back() }.padding(bottom = 10.dp))
    Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Navy)
    Spacer(Modifier.height(12.dp))
    Box2 { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Simulate offline mode"); Switch(sim, onSim) } }
    Spacer(Modifier.weight(1f))
    Text("Proudly Built by Ashraful Islam Shawon", color = Mute, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(8.dp))
}
