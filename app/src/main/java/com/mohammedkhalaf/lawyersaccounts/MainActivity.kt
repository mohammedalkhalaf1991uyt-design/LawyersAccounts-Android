package com.mohammedkhalaf.lawyersaccounts

import android.content.ContentValues
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.room.Room
import com.mohammedkhalaf.lawyersaccounts.data.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "lawyers_accounts.db").build()
        setContent { MaterialTheme { LawyersApp(db.dao()) } }
    }
}

@Composable
fun LawyersApp(dao: LawyersDao) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lawyers by dao.observeLawyers().collectAsState(initial = emptyList())
    val cases by dao.observeCases().collectAsState(initial = emptyList())
    var tab by remember { mutableStateOf(0) }
    var selectedLawyer by remember { mutableStateOf<Lawyer?>(null) }
    var showLawyerDialog by remember { mutableStateOf(false) }
    var showCaseDialog by remember { mutableStateOf(false) }
    var lawyerName by remember { mutableStateOf("") }
    var lawyerPhone by remember { mutableStateOf("") }
    var claimant by remember { mutableStateOf("") }
    var caseNo by remember { mutableStateOf("") }
    var caseType by remember { mutableStateOf("شرعية") }
    var fee by remember { mutableStateOf("300000") }
    var advance by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }

    Scaffold(topBar = {
        TopAppBarCompat(title = "حسابات المحامين")
    }, floatingActionButton = {
        FloatingActionButton(onClick = {
            if (tab == 0) showLawyerDialog = true else showCaseDialog = true
        }) { Text("+") }
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("المحامون") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("المعاملات") })
                FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("التقارير") })
            }
            Spacer(Modifier.height(12.dp))
            when (tab) {
                0 -> {
                    SummaryCard("عدد المحامين", lawyers.size.toString())
                    LazyColumn { items(lawyers) { lawyer ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), onClick = { selectedLawyer = lawyer }) {
                            Column(Modifier.padding(14.dp)) {
                                Text(lawyer.name, fontWeight = FontWeight.Bold)
                                Text(lawyer.phone)
                                val own = cases.filter { it.lawyerId == lawyer.id }
                                Text("المعاملات: ${own.size}  •  المتبقي: ${own.sumOf { it.remaining }} ل.س")
                            }
                        }
                    } }
                }
                1 -> {
                    Text("جميع المعاملات", fontWeight = FontWeight.Bold)
                    LazyColumn { items(cases) { item ->
                        val lawyer = lawyers.firstOrNull { it.id == item.lawyerId }?.name ?: "محامٍ محذوف"
                        Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(item.claimant, fontWeight = FontWeight.Bold)
                                Text("$lawyer • ${item.caseType} • أساس ${item.caseNumber}")
                                Text("الأجرة: ${item.fee} | السلفة: ${item.advance} | المتبقي: ${item.remaining} ل.س")
                                Text(if (item.completed) "منجزة" else "قيد الإنجاز")
                                if (!item.completed) TextButton(onClick = {
                                    scope.launch { dao.updateCase(item.copy(completed = true, resolvedAt = System.currentTimeMillis())) }
                                }) { Text("تحديد كمنجزة") }
                            }
                        }
                    } }
                }
                else -> {
                    Text("التقارير وكشوف الحساب", fontWeight = FontWeight.Bold)
                    var reportLawyer by remember { mutableStateOf<Lawyer?>(null) }
                    var period by remember { mutableStateOf("كل المعاملات") }
                    Text("اختر المحامي")
                    Row {
                        lawyers.forEach { l -> FilterChip(selected = reportLawyer?.id == l.id, onClick = { reportLawyer = l }, label = { Text(l.name) }) }
                    }
                    Text("الفترة")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("كل المعاملات", "هذا الأسبوع", "هذا الشهر").forEach { p ->
                            FilterChip(selected = period == p, onClick = { period = p }, label = { Text(p) })
                        }
                    }
                    val now = System.currentTimeMillis()
                    val filtered = cases.filter { c ->
                        (reportLawyer == null || c.lawyerId == reportLawyer!!.id) &&
                        when(period) {
                            "هذا الأسبوع" -> now - c.createdAt <= 7L*24*60*60*1000
                            "هذا الشهر" -> {
                                val a = java.util.Calendar.getInstance().apply { timeInMillis = now }
                                val b = java.util.Calendar.getInstance().apply { timeInMillis = c.createdAt }
                                a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR) && a.get(java.util.Calendar.MONTH) == b.get(java.util.Calendar.MONTH)
                            }
                            else -> true
                        }
                    }
                    SummaryCard("إجمالي الأجور", filtered.sumOf { it.fee }.toString() + " ل.س")
                    SummaryCard("إجمالي السلف", filtered.sumOf { it.advance }.toString() + " ل.س")
                    SummaryCard("صافي المتبقي", filtered.sumOf { it.remaining }.toString() + " ل.س")
                    Button(onClick = { createPdf(context, reportLawyer?.name ?: "جميع المحامين", period, filtered, lawyers) }) {
                        Text("إنشاء كشف PDF")
                    }
                    Text("ملاحظة: اختيار محامٍ محدد ينشئ كشفاً باسمه، وعدم الاختيار ينشئ كشفاً شاملاً.")
                }
            }
        }
    }

    if (showLawyerDialog) {
        AlertDialog(onDismissRequest = { showLawyerDialog = false }, title = { Text("إضافة محامٍ") },
            text = { Column {
                OutlinedTextField(lawyerName, { lawyerName = it }, label = { Text("اسم المحامي") })
                OutlinedTextField(lawyerPhone, { lawyerPhone = it }, label = { Text("رقم الهاتف") })
            } },
            confirmButton = { TextButton(onClick = {
                if (lawyerName.isNotBlank()) scope.launch {
                    dao.insertLawyer(Lawyer(name = lawyerName.trim(), phone = lawyerPhone.trim()))
                    lawyerName = ""; lawyerPhone = ""; showLawyerDialog = false
                }
            }) { Text("حفظ") } },
            dismissButton = { TextButton(onClick = { showLawyerDialog = false }) { Text("إلغاء") } })
    }

    if (showCaseDialog) {
        AlertDialog(onDismissRequest = { showCaseDialog = false }, title = { Text("إضافة معاملة") },
            text = { Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState())) {
                Text("المحامي صاحب المعاملة")
                lawyers.forEach { l -> FilterChip(selected = selectedLawyer?.id == l.id, onClick = { selectedLawyer = l }, label = { Text(l.name) }) }
                OutlinedTextField(claimant, { claimant = it }, label = { Text("اسم المدعي") })
                Text("نوع الدعوى")
                Row {
                    listOf("شرعية", "مدنية", "جزائية").forEach { t -> FilterChip(selected = caseType == t, onClick = { caseType = t }, label = { Text(t) }) }
                }
                OutlinedTextField(caseNo, { caseNo = it }, label = { Text("أساس الدعوى") })
                OutlinedTextField(fee, { fee = it.filter(Char::isDigit) }, label = { Text("أجرة المعاملة (ل.س)") })
                OutlinedTextField(advance, { advance = it.filter(Char::isDigit) }, label = { Text("السلفة (ل.س)") })
                OutlinedTextField(notes, { notes = it }, label = { Text("ملاحظات") })
            } },
            confirmButton = { TextButton(onClick = {
                val f = fee.toLongOrNull() ?: 300000L
                val a = advance.toLongOrNull() ?: 0L
                if (selectedLawyer == null || claimant.isBlank() || caseNo.isBlank() || a > f) {
                    Toast.makeText(context, "اختر المحامي وأدخل البيانات الصحيحة، ويجب ألا تتجاوز السلفة الأجرة", Toast.LENGTH_LONG).show()
                } else scope.launch {
                    dao.insertCase(LegalCase(lawyerId = selectedLawyer!!.id, claimant = claimant.trim(), caseType = caseType,
                        caseNumber = caseNo.trim(), fee = f, advance = a, notes = notes))
                    claimant = ""; caseNo = ""; fee = "300000"; advance = "0"; notes = ""; showCaseDialog = false
                }
            }) { Text("حفظ المعاملة") } },
            dismissButton = { TextButton(onClick = { showCaseDialog = false }) { Text("إلغاء") } })
    }

    selectedLawyer?.let { l ->
        AlertDialog(onDismissRequest = { selectedLawyer = null }, title = { Text(l.name) },
            text = { val own = cases.filter { it.lawyerId == l.id }
                Column { Text("عدد المعاملات: ${own.size}"); Text("إجمالي المتبقي: ${own.sumOf { it.remaining }} ل.س") } },
            confirmButton = { TextButton(onClick = { selectedLawyer = null }) { Text("إغلاق") } })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopAppBarCompat(title: String) {
    CenterAlignedTopAppBar(title = { Text(title, fontWeight = FontWeight.Bold) })
}

@Composable
fun SummaryCard(label: String, value: String) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) { Text(label); Text(value, fontWeight = FontWeight.Bold) }
    }
}

fun createPdf(context: android.content.Context, lawyerName: String, period: String, data: List<LegalCase>, lawyers: List<Lawyer>) {
    val doc = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
    val page = doc.startPage(pageInfo)
    val canvas = page.canvas
    val paint = Paint().apply { textSize = 12f; typeface = Typeface.create("sans-serif", Typeface.NORMAL) }
    var y = 50f
    fun line(s: String, size: Float = 12f, bold: Boolean = false) {
        paint.textSize = size
        paint.typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        canvas.drawText(s, 40f, y, paint); y += size + 12f
    }
    line("كشف حساب معاملات قانونية", 20f, true)
    line("السيد المحامي الأستاذ/ $lawyerName")
    line("الفترة: $period")
    line("تحية طيبة وبعد،")
    line("نحيطكم علماً ببيانات المعاملات التالية:")
    y += 8
    data.take(28).forEachIndexed { index, c ->
        val name = lawyers.firstOrNull { it.id == c.lawyerId }?.name ?: ""
        line("${index+1}) المدعي: ${c.claimant} | ${c.caseType} | أساس: ${c.caseNumber}", 10f)
        line("المحامي: $name | الأجرة: ${c.fee} | السلفة: ${c.advance} | المتبقي: ${c.remaining}", 9f)
        line("الحالة: ${if(c.completed) "منجزة" else "قيد الإنجاز"}", 9f)
        y += 4
        if (y > 740) return@forEachIndexed
    }
    y += 10
    line("إجمالي الأجور: ${data.sumOf { it.fee }} ل.س", 11f, true)
    line("إجمالي السلف: ${data.sumOf { it.advance }} ل.س", 11f, true)
    line("صافي المتبقي: ${data.sumOf { it.remaining }} ل.س", 12f, true)
    y += 10
    line("تم تطوير هذا التطبيق من قبل المحامي محمد الخلف", 10f, true)
    line("للتواصل: 0998611587", 10f)
    line("تاريخ إصدار الكشف: ${SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())}", 9f)
    doc.finishPage(page)
    val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, "كشف_حساب_${System.currentTimeMillis()}.pdf")
        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
        put(MediaStore.Downloads.IS_PENDING, 1)
    }
    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
    if (uri != null) {
        context.contentResolver.openOutputStream(uri)?.use { doc.writeTo(it) }
        values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        Toast.makeText(context, "تم حفظ ملف PDF في التنزيلات", Toast.LENGTH_LONG).show()
    }
    doc.close()
}
