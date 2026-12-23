package androidx.activity.compose

import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileNameExtensionFilter

class ManagedActivityResultLauncher<I, O> internal constructor(
    private val run: (I) -> Unit,
) {
    fun launch(input: I) = run(input)
}

@Composable
fun <I, O> rememberLauncherForActivityResult(
    contract: ActivityResultContract<I, O>,
    onResult: (O) -> Unit,
): ManagedActivityResultLauncher<I, O> {
    val latestOnResult = rememberUpdatedState(onResult)
    val scope = rememberCoroutineScope()
    return remember(contract) {
        ManagedActivityResultLauncher { input ->
            @Suppress("UNCHECKED_CAST")
            when (contract) {
                is ActivityResultContracts.CreateDocument -> {
                    scope.launch {
                        val uri = withContext(Dispatchers.IO) {
                            chooseFile(save = true, defaultName = input as? String ?: "algoforge-backup.json")
                                ?.let { file ->
                                    val normalized = if (file.name.contains('.')) file else File(file.parentFile, "${file.name}.json")
                                    Uri.fromFile(normalized)
                                }
                        }
                        latestOnResult.value(uri as O)
                    }
                }
                is ActivityResultContracts.OpenDocument -> {
                    scope.launch {
                        val uri = withContext(Dispatchers.IO) {
                            chooseFile(save = false, defaultName = null)?.let(Uri::fromFile)
                        }
                        latestOnResult.value(uri as O)
                    }
                }
                is ActivityResultContracts.RequestPermission -> {
                    latestOnResult.value(true as O)
                }
            }
        }
    }
}

internal fun chooseFile(save: Boolean, defaultName: String?): File? {
    var chosen: File? = null
    val task = Runnable {
        val usedDialog = runCatching {
            val mode = if (save) FileDialog.SAVE else FileDialog.LOAD
            val dialog = FileDialog(null as Frame?, if (save) "Save file" else "Open file", mode)
            if (save && !defaultName.isNullOrBlank()) dialog.file = defaultName
            dialog.isVisible = true
            val dir = dialog.directory
            val file = dialog.file
            if (dir != null && file != null) chosen = File(dir, file)
            true
        }.getOrDefault(false)
        if (!usedDialog) {
            val chooser = JFileChooser()
            chooser.fileFilter = FileNameExtensionFilter("JSON files (*.json)", "json")
            if (save && !defaultName.isNullOrBlank()) chooser.selectedFile = File(defaultName)
            val result = if (save) chooser.showSaveDialog(null) else chooser.showOpenDialog(null)
            if (result == JFileChooser.APPROVE_OPTION) chosen = chooser.selectedFile
        }
    }
    if (SwingUtilities.isEventDispatchThread()) task.run() else SwingUtilities.invokeAndWait(task)
    return chosen
}
