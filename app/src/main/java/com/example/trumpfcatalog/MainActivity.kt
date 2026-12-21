package com.example.trumpfcatalog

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
import androidx.room.*

@Entity(tableName = "fault_codes")
data class FaultCode(
    @PrimaryKey(autoGenerate = true) val id: Int,
    val code: String,
    val subsystem: String,
    val title: String,
    val cause: String?,
    val remedy: String?,
    val parts: String?
)

@Entity(tableName = "spare_parts")
data class SparePart(
    @PrimaryKey(autoGenerate = true) val id: Int,
    val name: String,
    @ColumnInfo(name = "oem_number") val oemNumber: String,
    val analogs: String,
    val notes: String?
)

@Dao
interface CatalogDao {
    @Query("SELECT * FROM fault_codes WHERE code LIKE '%' || :q || '%' OR title LIKE '%' || :q || '%' OR parts LIKE '%' || :q || '%' LIMIT 200")
    suspend fun searchCodes(q: String): List<FaultCode>

    @Query("SELECT * FROM spare_parts WHERE name LIKE '%' || :q || '%' OR oem_number LIKE '%' || :q || '%' OR analogs LIKE '%' || :q || '%'")
    suspend fun searchParts(q: String): List<SparePart>
}

@Database(entities = [FaultCode::class, SparePart::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): CatalogDao
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "trumpf.db")
            .createFromAsset("trumpf_codes.db")
            .build()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TrumpfCatalogScreen(db.dao())
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrumpfCatalogScreen(dao: CatalogDao) {
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf("Все") }
    var codes by remember { mutableStateOf<List<FaultCode>>(emptyList()) }
    var parts by remember { mutableStateOf<List<SparePart>>(emptyList()) }
    var selectedCode by remember { mutableStateOf<FaultCode?>(null) }

    val filters = listOf("Все", "DIAS", "TASC", "SINUMERIK", "SINAMICS", "PLC", "Запчасти")

    LaunchedEffect(query, selectedTab) {
        codes = dao.searchCodes(query).filter {
            selectedTab == "Все" || it.subsystem.contains(selectedTab, ignoreCase = true)
        }
        parts = dao.searchParts(query)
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
                            if (!part.notes.isNullOrBlank()) {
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
                    if (!item.cause.isNullOrBlank()) {
                        Text("Причина:\n${item.cause}")
                    }
                    if (!item.remedy.isNullOrBlank()) {
                        Text("Устранение:\n${item.remedy}")
                    }
                    if (!item.parts.isNullOrBlank()) {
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
