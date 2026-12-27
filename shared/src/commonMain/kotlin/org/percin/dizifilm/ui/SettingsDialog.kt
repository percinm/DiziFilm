package org.percin.dizifilm.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.percin.dizifilm.data.remote.ApiKeyManager
import org.percin.dizifilm.data.todayIsoDate
import org.percin.dizifilm.data.remote.TmdbApiClient

sealed interface KeyTestStatus {
    data object Idle : KeyTestStatus
    data object Testing : KeyTestStatus
    data object Valid : KeyTestStatus
    data class Invalid(val reason: String) : KeyTestStatus
}

/**
 * Kullanıcının TMDB "Read Access Token" değerini girebildiği,
 * ayrıca tüm verilerini (API key, takip edilenler, favoriler, izlenen bölümler)
 * JSON formatında dışa aktarıp geri yükleyebildiği ayarlar penceresi.
 */
@Composable
fun ApiKeySettingsDialog(
    viewModel: MainViewModel? = null,
    onDismiss: () -> Unit
) {
    var apiKey by remember { mutableStateOf(ApiKeyManager.getApiKey() ?: "") }
    var isVisible by remember { mutableStateOf(false) }
    var testStatus by remember { mutableStateOf<KeyTestStatus>(KeyTestStatus.Idle) }
    val scope = rememberCoroutineScope()
    val tmdbClient = remember { TmdbApiClient() }

    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurfaceColor,
        title = {
            Text("Ayarlar", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "TMDB API Key (Read Access Token)",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "TMDB hesabınızın Ayarlar > API sayfasından alacağınız \"Read Access Token\" değerini girin.",
                    color = Color.Gray,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = {
                        apiKey = it
                        testStatus = KeyTestStatus.Idle
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("API key'inizi buraya yapıştırın", color = Color.Gray) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { isVisible = !isVisible }) {
                            Icon(
                                imageVector = if (isVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isVisible) "Gizle" else "Göster",
                                tint = Color.LightGray
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DarkPrimaryColor,
                        unfocusedBorderColor = DarkSurfaceVariantColor,
                        focusedContainerColor = DarkSurfaceVariantColor,
                        unfocusedContainerColor = DarkSurfaceVariantColor,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            if (!ApiKeyManager.isValidFormat(apiKey)) {
                                testStatus = KeyTestStatus.Invalid("Geçersiz key formatı")
                                return@TextButton
                            }
                            testStatus = KeyTestStatus.Testing
                            scope.launch {
                                val isValid = tmdbClient.validateApiKey(apiKey)
                                testStatus = if (isValid) {
                                    KeyTestStatus.Valid
                                } else {
                                    KeyTestStatus.Invalid("TMDB doğrulaması başarısız (HTTP 401/403)")
                                }
                            }
                        },
                        enabled = apiKey.isNotBlank() && testStatus != KeyTestStatus.Testing
                    ) {
                        Text("Key'i Test Et", color = DarkPrimaryColor, fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    when (val status = testStatus) {
                        KeyTestStatus.Testing -> {
                            CircularProgressIndicator(
                                color = DarkPrimaryColor,
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        }
                        KeyTestStatus.Valid -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.Green, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Geçerli Key", color = Color.Green, fontSize = 11.sp)
                            }
                        }
                        is KeyTestStatus.Invalid -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Error, contentDescription = null, tint = Color.Red, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(status.reason, color = Color.Red, fontSize = 11.sp)
                            }
                        }
                        KeyTestStatus.Idle -> Unit
                    }
                }

                if (ApiKeyManager.hasApiKey()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    TextButton(onClick = {
                        ApiKeyManager.clearApiKey()
                        apiKey = ""
                        testStatus = KeyTestStatus.Idle
                    }) {
                        Text("Kayıtlı Key'i Sil", color = DarkTertiaryColor, fontSize = 12.sp)
                    }
                }

                if (viewModel != null) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = DarkSurfaceVariantColor)

                    Text("Veri Yedekleme & Geri Yükleme", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Takip edilenler, favoriler, izlenen bölümler ve API anahtarı dahil tüm verilerinizi yedekleyin veya geri yükleyin.",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showExportDialog = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariantColor)
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, tint = DarkPrimaryColor, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Dışa Aktar", color = Color.White, fontSize = 12.sp)
                        }

                        Button(
                            onClick = { showImportDialog = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariantColor)
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null, tint = DarkSecondaryColor, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("İçe Aktar", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (apiKey.isNotBlank()) {
                        ApiKeyManager.setApiKey(apiKey)
                    }
                    onDismiss()
                }
            ) {
                Text("Kaydet", color = DarkPrimaryColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç", color = Color.Gray)
            }
        }
    )

    if (showExportDialog && viewModel != null) {
        ExportBackupDialog(viewModel = viewModel, onDismiss = { showExportDialog = false })
    }

    if (showImportDialog && viewModel != null) {
        ImportBackupDialog(viewModel = viewModel, onDismiss = { showImportDialog = false })
    }
}

@Composable
private fun ExportBackupDialog(viewModel: MainViewModel, onDismiss: () -> Unit) {
    var exportedJson by remember { mutableStateOf<String?>(null) }
    var saveResult by remember { mutableStateOf<Boolean?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    // JSON verisini yükle
    LaunchedEffect(Unit) {
        exportedJson = viewModel.exportDataJson()
        isLoading = false
    }

    // Tarihli dosya adı oluştur (ör. dizifilm_backup_20240115.json)
    val today = remember { todayIsoDate().replace("-", "") }
    val suggestedFileName = "dizifilm_backup_$today.json"

    val saveFileLauncher = rememberFileSaverLauncher(
        suggestedFileName = suggestedFileName,
        json = exportedJson ?: "",
        onResult = { success -> saveResult = success }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurfaceColor,
        title = {
            Text(
                "Verileri Dışa Aktar",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(
                    "API anahtarı, takip edilenler, favoriler ve tüm izleme durumlarınız bir JSON dosyasına kaydedilecek.",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Dosya adı önizlemesi
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.FileDownload,
                        contentDescription = null,
                        tint = DarkPrimaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        suggestedFileName,
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )
                }

                if (isLoading) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = DarkPrimaryColor,
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Veriler hazırlanıyor...", color = Color.Gray, fontSize = 11.sp)
                    }
                }

                saveResult?.let { success ->
                    Spacer(modifier = Modifier.height(8.dp))
                    if (success) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = Color.Green, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("✓ Dosya başarıyla kaydedildi!", color = Color.Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Error, null, tint = Color.Red, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("✕ Kaydetme iptal edildi veya başarısız.", color = Color.Red, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (!isLoading && exportedJson != null) saveFileLauncher() },
                enabled = !isLoading && exportedJson != null,
                colors = ButtonDefaults.buttonColors(containerColor = DarkPrimaryColor)
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Dosyayı Kaydet", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat", color = Color.Gray)
            }
        }
    )
}

@Composable
private fun ImportBackupDialog(viewModel: MainViewModel, onDismiss: () -> Unit) {
    var loadedJson by remember { mutableStateOf<String?>(null) }
    var importResult by remember { mutableStateOf<Result<String>?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val filePickerLauncher = rememberFilePickerLauncher { content ->
        if (content != null) {
            loadedJson = content
            importResult = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurfaceColor,
        title = {
            Text(
                "Verileri İçe Aktar",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(
                    "Daha önce aldığınız JSON yedek dosyasını seçin. Mevcut verileriniz yedektekilerle birleştirilecek.",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Dosya seç butonu
                OutlinedButton(
                    onClick = { filePickerLauncher() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(),
                    border = androidx.compose.foundation.BorderStroke(1.dp, DarkSurfaceVariantColor)
                ) {
                    Icon(
                        Icons.Default.FileOpen,
                        contentDescription = null,
                        tint = DarkSecondaryColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (loadedJson != null) "✓ Dosya seçildi — tekrar seç" else "Yedek Dosyası Seç (.json)",
                        color = if (loadedJson != null) Color.Green else Color.LightGray,
                        fontSize = 13.sp
                    )
                }

                // Yüklenen dosya bilgisi
                if (loadedJson != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Dosya yüklendi (${loadedJson!!.length} karakter). Geri yüklemek için \"Yedekten Yükle\" butonuna basın.",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }

                importResult?.let { res ->
                    Spacer(modifier = Modifier.height(8.dp))
                    res.onSuccess { msg ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = Color.Green, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("✓ $msg", color = Color.Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }.onFailure { err ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Error, null, tint = Color.Red, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("✕ ${err.message}", color = Color.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val json = loadedJson ?: return@Button
                    isProcessing = true
                    scope.launch {
                        importResult = viewModel.importDataJson(json)
                        isProcessing = false
                    }
                },
                enabled = loadedJson != null && !isProcessing,
                colors = ButtonDefaults.buttonColors(containerColor = DarkSecondaryColor)
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.FileUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yedekten Yükle", color = Color.White)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat", color = Color.Gray)
            }
        }
    )
}
