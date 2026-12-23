package com.capji.mikroprint.presentation.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.capji.mikroprint.domain.model.Router
import com.capji.mikroprint.domain.model.RouterMode
import com.capji.mikroprint.domain.model.RouterStatus
import com.capji.mikroprint.presentation.theme.Cyan
import com.capji.mikroprint.presentation.theme.Emerald
import com.capji.mikroprint.presentation.theme.Rose
import com.capji.mikroprint.presentation.theme.SlateCard
import com.capji.mikroprint.presentation.theme.SlateLine
import com.capji.mikroprint.presentation.theme.TextMuted
import java.util.Locale

/** للأرقام والعناوين والأكواد داخل واجهة عربية. */
val LtrText = TextStyle(textDirection = TextDirection.Ltr)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: DashboardViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Router?>(null) }
    var deleting by remember { mutableStateOf<Router?>(null) }

    fun openEditor(router: Router?) {
        viewModel.clearTest()
        editing = router
        editorOpen = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("CAPJI MikroPrint", fontWeight = FontWeight.Bold, style = LtrText)
                        Text("لوحة التحكم", fontSize = 12.sp, color = TextMuted)
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh, enabled = state.selected != null) {
                        Icon(Icons.Default.Refresh, contentDescription = "تحديث")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { openEditor(null) },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("إضافة راوتر") },
                containerColor = Cyan,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val router = state.selected
            if (router == null) {
                item { EmptyState() }
            } else {
                item {
                    RouterSelector(
                        routers = state.routers,
                        selected = router,
                        onSelect = viewModel::select,
                        onEdit = { openEditor(router) },
                        onDelete = { deleting = router },
                    )
                }
                item { ModeSwitch(router.mode, viewModel::setMode) }
                item { ConnectionCard(state.connection, viewModel::refresh) }
                (state.connection as? Connection.Connected)?.let { connected ->
                    item { StatsGrid(connected.status) }
                }
            }
            item { Modules() }
        }
    }

    if (editorOpen) {
        RouterEditorDialog(
            router = editing,
            testResult = state.testResult,
            onTest = viewModel::test,
            onInputChanged = viewModel::clearTest,
            onSave = { r, p ->
                viewModel.save(r, p)
                editorOpen = false
            },
            onDismiss = { editorOpen = false },
        )
    }

    deleting?.let { router ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("حذف الراوتر؟") },
            text = { Text("سيُحذف «${router.networkName}» من التطبيق فقط. لن يتغير شيء في الراوتر.") },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(router); deleting = null }) {
                    Text("حذف", color = Rose)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun Panel(
    modifier: Modifier = Modifier,
    border: Color = SlateLine,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SlateCard),
        border = BorderStroke(1.dp, border),
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun EmptyState() {
    Panel {
        Icon(Icons.Default.Router, null, tint = Cyan, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(8.dp))
        Text("لا يوجد راوتر بعد", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("اتصل بشبكة الراوتر، ثم اضغط «إضافة راوتر».", color = TextMuted)
    }
}

@Composable
private fun RouterSelector(
    routers: List<Router>,
    selected: Router,
    onSelect: (Router) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Router, null, tint = Cyan)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                TextButton(onClick = { expanded = true }, contentPadding = PaddingValues(0.dp)) {
                    Column {
                        Text(selected.networkName, fontWeight = FontWeight.Bold)
                        Text("${selected.host}:${selected.port}", color = TextMuted, style = LtrText)
                    }
                    Icon(Icons.Default.ArrowDropDown, contentDescription = "تبديل الشبكة")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    routers.forEach { r ->
                        DropdownMenuItem(
                            text = { Text(r.networkName) },
                            onClick = { expanded = false; onSelect(r) },
                        )
                    }
                }
            }
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "تعديل") }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "حذف", tint = Rose) }
        }
    }
}

@Composable
private fun ModeSwitch(mode: RouterMode, onChange: (RouterMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RouterMode.entries.forEach {
            FilterChip(selected = it == mode, onClick = { onChange(it) }, label = { Text(it.label) })
        }
    }
}

@Composable
private fun ConnectionCard(connection: Connection, onRetry: () -> Unit) {
    val color = when (connection) {
        is Connection.Connected -> Emerald
        is Connection.Failed -> Rose
        else -> Cyan
    }
    Panel(border = color.copy(alpha = 0.6f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(
                when (connection) {
                    Connection.Idle -> "غير متصل"
                    Connection.Loading -> "جارٍ الاتصال…"
                    is Connection.Connected -> "متصل"
                    is Connection.Failed -> "فشل الاتصال"
                },
                color = color,
                fontWeight = FontWeight.Bold,
            )
        }
        when (connection) {
            Connection.Loading -> LinearProgressIndicator(
                Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            is Connection.Connected -> with(connection.status) {
                Spacer(Modifier.height(8.dp))
                InfoRow("اسم الراوتر", identity)
                InfoRow("الموديل", model)
                InfoRow("إصدار النظام", version)
                InfoRow("مدة التشغيل", uptime)
            }
            is Connection.Failed -> {
                Text(connection.message, color = TextMuted, modifier = Modifier.padding(top = 8.dp))
                OutlinedButton(onClick = onRetry, modifier = Modifier.padding(top = 8.dp)) {
                    Text("إعادة المحاولة")
                }
            }
            Connection.Idle -> Unit
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = TextMuted, modifier = Modifier.weight(1f))
        Text(value.ifBlank { "—" }, style = LtrText)
    }
}

@Composable
private fun StatsGrid(status: RouterStatus) {
    val memory = if (status.freeMemory != null && status.totalMemory != null && status.totalMemory > 0) {
        val used = (status.totalMemory - status.freeMemory) * 100 / status.totalMemory
        "$used%"
    } else null
    val stats = listOf(
        "المتصلون الآن" to status.activeUsers?.let(::number),
        "إجمالي الكروت" to status.totalUsers?.let(::number),
        "الباقات" to status.profiles?.let(::number),
        "المعالج" to status.cpuLoad?.let { "$it%" },
        "الذاكرة المستخدمة" to memory,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (label, value) ->
                    Panel(Modifier.weight(1f)) {
                        Text(
                            value ?: "غير متاح",
                            fontSize = if (value == null) 16.sp else 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = Emerald,
                            style = LtrText,
                        )
                        Text(label, color = TextMuted, fontSize = 13.sp)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun number(value: Int): String = String.format(Locale.US, "%,d", value)

@Composable
private fun Modules() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("الأقسام", fontWeight = FontWeight.Bold)
        ModuleRow(Icons.Default.ConfirmationNumber, "مولّد الكروت")
        ModuleRow(Icons.Default.Palette, "استوديو القوالب")
        ModuleRow(Icons.Default.Print, "الطباعة والتصدير")
        ModuleRow(Icons.Default.History, "سجل الدفعات والوكلاء")
    }
}

@Composable
private fun ModuleRow(icon: ImageVector, title: String) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = TextMuted)
            Spacer(Modifier.width(12.dp))
            Text(title, modifier = Modifier.weight(1f))
            Text("قريباً", color = TextMuted, fontSize = 12.sp)
        }
    }
}

/** نافذة إضافة وتعديل الراوتر مع زر اختبار الاتصال. */
@Composable
private fun RouterEditorDialog(
    router: Router?,
    testResult: Connection,
    onTest: (Router, String?) -> Unit,
    onInputChanged: () -> Unit,
    onSave: (Router, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(router?.networkName.orEmpty()) }
    var host by rememberSaveable { mutableStateOf(router?.host ?: "192.168.88.1") }
    var port by rememberSaveable { mutableStateOf((router?.port ?: 8728).toString()) }
    var user by rememberSaveable { mutableStateOf(router?.username ?: "admin") }
    var password by remember { mutableStateOf("") }

    val portNumber = port.toIntOrNull()?.takeIf { it in 1..65535 }
    val valid = name.isNotBlank() && host.isNotBlank() && user.isNotBlank() && portNumber != null

    fun draft() = Router(
        id = router?.id ?: 0,
        networkName = name.trim(),
        host = host.trim(),
        port = portNumber ?: 8728,
        username = user.trim(),
        mode = router?.mode ?: RouterMode.HOTSPOT,
    )
    // عند التعديل: الحقل الفارغ يعني إبقاء كلمة المرور المحفوظة
    fun secret(): String? = if (router != null && password.isEmpty()) null else password

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (router == null) "إضافة راوتر" else "تعديل الراوتر") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Field("اسم الشبكة", name, ltr = false) { name = it; onInputChanged() } }
                item { Field("عنوان IP", host) { host = it; onInputChanged() } }
                item { Field("منفذ API", port, numeric = true) { port = it; onInputChanged() } }
                item { Field("اسم المستخدم", user) { user = it; onInputChanged() } }
                item {
                    Field(
                        if (router == null) "كلمة المرور" else "كلمة المرور (فارغة = بدون تغيير)",
                        password,
                        secret = true,
                    ) { password = it; onInputChanged() }
                }
                item {
                    OutlinedButton(
                        onClick = { onTest(draft(), secret()) },
                        enabled = valid && testResult != Connection.Loading,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (testResult == Connection.Loading) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("اختبار الاتصال")
                        }
                    }
                }
                item {
                    when (testResult) {
                        is Connection.Connected -> with(testResult.status) {
                            Column {
                                Text("نجح الاتصال", color = Emerald, fontWeight = FontWeight.Bold)
                                InfoRow("اسم الراوتر", identity)
                                InfoRow("الموديل", model)
                                InfoRow("إصدار النظام", version)
                            }
                        }
                        is Connection.Failed -> Text(testResult.message, color = Rose)
                        else -> Unit
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(draft(), secret()) }, enabled = valid) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}
