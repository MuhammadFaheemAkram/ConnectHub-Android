package co.bitfuse.connecthub.core.designsystem.component

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File

/**
 * "Gallery" and "Camera" buttons (step 8B), the standard Android way:
 *
 *  - GALLERY: the system Photo Picker (PickVisualMedia). No storage
 *    permission: the user picks ONE photo and the app only gets that one.
 *    On older phones the same call falls back to the documents picker.
 *  - CAMERA: the camera app (TakePicture) writes into a file in our cache,
 *    shared through the FileProvider. The app doesn't declare the CAMERA
 *    permission, so none is asked: the camera app takes the picture.
 *
 * onPicked gets a content:// URI; the ViewModel uploads it.
 */
@Composable
fun PhotoPickerButtons(
    onPicked: (Uri) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val context = LocalContext.current
    // The pending camera file survives rotation / process death while the camera app is open.
    var pendingCameraUri by rememberSaveable { mutableStateOf<String?>(null) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPicked(uri)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = pendingCameraUri
        if (saved && uri != null) onPicked(Uri.parse(uri))
        pendingCameraUri = null
    }
    val newCameraUri = remember(context) { { createCameraUri(context) } }

    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = enabled,
        ) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = "Gallery", modifier = Modifier.padding(start = 8.dp))
        }
        OutlinedButton(
            onClick = {
                val uri = newCameraUri()
                pendingCameraUri = uri.toString()
                camera.launch(uri)
            },
            enabled = enabled,
        ) {
            Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = "Camera", modifier = Modifier.padding(start = 8.dp))
        }
    }
}

private fun createCameraUri(context: Context): Uri {
    val folder = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(folder, "photo_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
