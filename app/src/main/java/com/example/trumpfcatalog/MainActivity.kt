package com.example.trumpfcatalog

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.FileOutputStream

data class FaultCode(
    val id: Int,
    val code: String,
    val subsystem: String,
    val title: String,
    val cause: String,
    val remedy: String,
    val parts: String
)

data class SparePart(
    val id: Int,
    val name: String,
    val oemNumber: String,
    val analogs: String,
    val notes: String
)
class DbHelper(context: Context) {
    private val dbFile = context.getDatabasePath("trumpf_v1.db")

    init {
        if (!dbFile.exists()) {
            dbFile.parentFile?.mkdirs()
            context.assets.open("trumpf_codes.db").use { input ->
                FileOutputStream(dbFile).use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    fun searchCodes(query: String, subsystemFilter: String): List<FaultCode> {
        val list = mutableListOf<FaultCode>()
        val db = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
        val q = "%${query.trim()}%"
        val cursor = db.rawQuery(
            "SELECT id, code, subsystem, title, IFNULL(cause,''), IFNULL(remedy,''), IFNULL(parts,'') " +
            "FROM fault_codes WHERE (code LIKE ? OR title LIKE ? OR parts LIKE ?) LIMIT 200",
            arrayOf(q, q, q)
        )
        while (cursor.moveToNext()) {
            val sub = cursor.getString(2)
            if (subsystemFilter == "Все" || sub.contains(subsystemFilter, ignoreCase = true)) {
                list.add(
                    FaultCode(
                        id = cursor.getInt(0),
                        code = cursor.getString(1),
                        subsystem = sub,
                        title = cursor.getString(3),
                        cause = cursor.getString(4),
                        remedy = cursor.getString(5),
                        parts = cursor.getString(6)
                    )
                )
            }
        }
        cursor.close()
        db.close()
        return list
    }
    fun searchParts(query: String): List<SparePart> {
        val list = mutableListOf<SparePart>()
        val db = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
        val q = "%${query.trim()}%"
        val cursor = db.rawQuery(
            "SELECT id, name, oem_number, analogs, IFNULL(notes,'') " +
            "FROM spare_parts WHERE name LIKE ? OR oem_number LIKE ? OR analogs LIKE ?",
            arrayOf(q, q, q)
        )
        while (cursor.moveToNext()) {
            list.add(
                SparePart(
                    id = cursor.getInt(0),
                    name = cursor.getString(1),
                    oemNumber = cursor.getString(2),
                    analogs = cursor.getString(3),
                    notes = cursor.getString(4)
                )
            )
        }
        cursor.close()
        db.close()
        return list
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val helper = DbHelper(applicationContext)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TrumpfCatalogScreen(helper)
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrumpfCatalogScreen(helper: DbHelper) {
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf("Все") }
    var selectedCode by remember { mutableStateOf<FaultCode?>(null) }

    val filters = listOf("Все", "DIAS", "TASC", "SINUMERIK", "SINAMICS", "PLC", "Запчасти")

    val codes = remember(query, selectedTab) {
        if (selectedTab != "Запчасти") helper.searchCodes(query, selectedTab) else emptyList()
    }
    val parts = remember(query, selectedTab) {
        if (selectedTab == "Запчасти") helper.searchParts(query) else emptyList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "TRUMPF TruLaser 3030 — Справочник",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Код (14 Flash, 25050) или артикул...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filters) { filter ->
                FilterChip(
                    selected = selectedTab == filter,
                    onClick = { selectedTab = filter },
                    label = { Text(filter) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (selectedTab == "Запчасти") {
                items(parts) { part ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = part.name,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "OEM TRUMPF: ${part.oemNumber}",
                                color = Color(0xFF64B5F6),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Аналоги: ${part.analogs}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (part.notes.isNotBlank()) {
                                Text(
                                    text = part.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }
            } else {
                items(codes) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedCode = item }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = item.code,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFF8A65),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = item.subsystem,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.Gray
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
    selectedCode?.let { item ->
        AlertDialog(
            onDismissRequest = { selectedCode = null },
            title = { Text("${item.code} (${item.subsystem})") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(item.title, fontWeight = FontWeight.Bold)
                    if (item.cause.isNotBlank()) {
                        Text("Причина:\n${item.cause}")
                    }
                    if (item.remedy.isNotBlank()) {
                        Text("Устранение:\n${item.remedy}")
                    }
                    if (item.parts.isNotBlank()) {
                        Text(
                            text = "Детали и аналоги:\n${item.parts}",
                            color = Color(0xFF81C784)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedCode = null }) {
                    Text("Закрыть")
                }
            }
        )
    }
}
