package com.hutao.launcher.ui.screens.content.elements

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hutao.launcher.R
import com.hutao.launcher.game.account.Account
import com.hutao.launcher.game.account.wardrobe.CapeValidationResult
import com.hutao.launcher.game.account.wardrobe.OfflinePresetCape
import com.hutao.launcher.game.account.wardrobe.loadPresetCapeBytes
import com.hutao.launcher.game.account.wardrobe.saveOfflineCapeBytes
import com.hutao.launcher.game.account.wardrobe.validateCapeBytes
import com.hutao.launcher.ui.components.AppDialog
import com.hutao.launcher.ui.components.MarqueeText
import com.hutao.launcher.ui.theme.cardColor
import com.hutao.launcher.ui.theme.itemColor
import com.hutao.launcher.ui.theme.onCardColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun OfflineCapeControls(
    account: Account,
    showBackPreview: Boolean,
    onTogglePreviewSide: () -> Unit,
    onCapeUpdated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showWardrobeDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalButton(
            modifier = Modifier.weight(1f),
            onClick = { showWardrobeDialog = true }
        ) {
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(R.drawable.ic_checkroom),
                contentDescription = null
            )
            Spacer(Modifier.width(6.dp))
            MarqueeText(text = stringResource(R.string.account_offline_cape_button))
        }

        OutlinedButton(
            onClick = onTogglePreviewSide
        ) {
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(R.drawable.ic_autorenew),
                contentDescription = null
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(
                    if (showBackPreview) R.string.account_preview_front
                    else R.string.account_preview_back
                )
            )
        }
    }

    if (showWardrobeDialog) {
        OfflineCapeWardrobeDialog(
            account = account,
            onApplied = {
                onCapeUpdated()
                showWardrobeDialog = false
            },
            onDismiss = { showWardrobeDialog = false }
        )
    }
}

@Composable
private fun OfflineCapeWardrobeDialog(
    account: Account,
    onApplied: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val presetsWithBitmaps = remember {
        OfflinePresetCape.entries.mapNotNull { preset ->
            val bytes = loadPresetCapeBytes(context, preset) ?: return@mapNotNull null
            val bmp = runCatching {
                val full = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
                // Crop standard Minecraft cape front UV rectangle (1..10, 1..16) for clean preview
                android.graphics.Bitmap.createBitmap(full, 1, 1, 10, 16).asImageBitmap()
            }.getOrNull() ?: return@mapNotNull null
            Triple(preset, bytes, bmp)
        }
    }

    val invalidCapeText = stringResource(R.string.account_offline_cape_invalid)

    val pngPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            errorMessage = null
            val result = withContext(Dispatchers.IO) {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext false
                if (validateCapeBytes(bytes) !is CapeValidationResult.Valid) return@withContext false
                saveOfflineCapeBytes(account, bytes)
            }
            busy = false
            if (result) {
                onApplied()
            } else {
                errorMessage = invalidCapeText
            }
        }
    }

    AppDialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(20.dp),
            color = cardColor(),
            contentColor = onCardColor(),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.account_offline_cape_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = stringResource(R.string.account_offline_cape_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = stringResource(R.string.account_offline_cape_presets_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(presetsWithBitmaps, key = { it.first.name }) { (preset, bytes, bmp) ->
                        Surface(
                            modifier = Modifier
                                .width(88.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !busy) {
                                    scope.launch {
                                        busy = true
                                        errorMessage = null
                                        val ok = saveOfflineCapeBytes(account, bytes)
                                        busy = false
                                        if (ok) onApplied() else errorMessage = invalidCapeText
                                    }
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = itemColor()
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Image(
                                    modifier = Modifier
                                        .size(width = 40.dp, height = 64.dp)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp)),
                                    bitmap = bmp,
                                    contentDescription = stringResource(preset.titleRes),
                                    filterQuality = FilterQuality.None
                                )
                                Text(
                                    text = stringResource(preset.titleRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                saveOfflineCapeBytes(account, null)
                                busy = false
                                onApplied()
                            }
                        }
                    ) {
                        Text(text = stringResource(R.string.account_offline_cape_clear))
                    }

                    Spacer(Modifier.weight(1f))

                    TextButton(enabled = !busy, onClick = onDismiss) {
                        Text(text = stringResource(R.string.generic_close))
                    }

                    Button(
                        enabled = !busy,
                        onClick = { pngPicker.launch(arrayOf("image/png", "image/*")) }
                    ) {
                        Icon(
                            modifier = Modifier.size(16.dp),
                            painter = painterResource(R.drawable.ic_upload),
                            contentDescription = null
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(text = stringResource(R.string.account_offline_cape_upload_png))
                    }
                }
            }
        }
    }
}
