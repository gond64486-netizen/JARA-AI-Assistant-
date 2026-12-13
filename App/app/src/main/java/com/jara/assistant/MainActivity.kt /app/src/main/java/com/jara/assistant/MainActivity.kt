package com.jara.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : ComponentActivity() {

    private var statusText by mutableStateOf("JARA AI Ready - बटन दबाएं या बोलें")
    private var lastCommand by mutableStateOf("")

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.firstOrNull()?.trim().orEmpty()
            if (spokenText.isNotEmpty()) {
                lastCommand = spokenText
                handleVoiceCommand(spokenText)
            } else {
                statusText = "आवाज़ साफ़ नहीं आई, फिर कोशिश करें"
            }
        }
    }

    private val callPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            statusText = "कॉल अनुमति मिल गई, अब कॉल कमांड बोलें"
        } else {
            statusText = "कॉल अनुमति नहीं मिली (डायलर खुलेगा)"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (lastCommand.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "कमांड: $lastCommand",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(onClick = { startVoiceListening() }) {
                            Text("वॉयस कमांड सुनें")
                        }
                    }
                }
            }
        }
    }

    private fun startVoiceListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "JARA AI से बोलें...")
        }
        speechLauncher.launch(intent)
    }

    private fun handleVoiceCommand(command: String) {
        val lower = command.lowercase(Locale.getDefault())

        when {
            lower.contains("youtube") || lower.contains("गाना") || lower.contains("song") -> {
                val query = lower
                    .replace("youtube", "")
                    .replace("पर", "")
                    .replace("गाना", "")
                    .replace("चलाओ", "")
                    .replace("प्ले", "")
                    .trim()
                val searchQuery = if (query.isEmpty()) "trending songs" else query
                statusText = "YouTube खोल रहा हूँ: $searchQuery"
                openYouTubeSearch(searchQuery)
            }

            lower.contains("call") || lower.contains("कॉल") || lower.contains("फोन") -> {
                val digits = lower.filter { it.isDigit() }
                if (digits.isNotEmpty()) {
                    statusText = "नंबर पर कॉल कर रहा हूँ: $digits"
                    makePhoneCall(digits)
                } else {
                    statusText = "कृपया कॉल करने के लिए नंबर बोलें"
                }
            }

            else -> {
                statusText = "यह कमांड अभी समर्थित नहीं है: $command"
            }
        }
    }

    private fun openYouTubeSearch(query: String) {
        val uri = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        startActivity(intent)
    }

    private fun makePhoneCall(number: String) {
        val hasPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$number"))
            startActivity(intent)
        } else {
            callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
            startActivity(dialIntent)
        }
    }
}
// handleVoiceCommand के अंदर when ब्लॉक में ये केस जोड़ें:
lower.contains("काटो") || lower.contains("कट") || lower.contains("end call") || lower.contains("hang up") -> {
    statusText = "कॉल कट करने की कोशिश कर रहा हूँ..."
    endActiveCall()
}

lower.contains("वीडियो") || lower.contains("video") -> {
    val digits = lower.filter { it.isDigit() }
    if (digits.isNotEmpty()) {
        statusText = "$digits पर वीडियो कॉल शुरू कर रहा हूँ..."
        startVideoCall(digits)
    } else {
        statusText = "कृपया वीडियो कॉल के लिए नंबर बोलें"
    }
}
private fun endActiveCall() {
    val hasPermission = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.ANSWER_PHONE_CALLS
    ) == PackageManager.PERMISSION_GRANTED

    if (!hasPermission) {
        callPermissionLauncher.launch(Manifest.permission.ANSWER_PHONE_CALLS)
        statusText = "कॉल कट करने के लिए अनुमति दें"
        return
    }

    try {
        val telecomManager = getSystemService(TELECOM_SERVICE) as? android.telecom.TelecomManager
        val ended = telecomManager?.endCall() ?: false
        statusText = if (ended) {
            "कॉल कट कर दी गई"
        } else {
            "इस डिवाइस या Android वर्ज़न पर कॉल कट नहीं हो सकी"
        }
    } catch (e: SecurityException) {
        statusText = "सुरक्षा अनुमति के कारण कॉल कट नहीं हो सकी"
    }
}

private fun startVideoCall(number: String) {
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
        putExtra("android.telecom.extra.START_CALL_WITH_VIDEO_STATE", 3) // 3 = BIDIRECTIONAL video
    }
    startActivity(intent)
}
lower.contains("नया") || lower.contains("add") || lower.contains("सेव") || lower.contains("save") -> {
    val digits = lower.filter { it.isDigit() }
    if (digits.isNotEmpty()) {
        statusText = "नया नंबर जोड़ने के लिए कॉन्टैक्ट खोल रहा हूँ: $digits"
        addNewContact(number = digits)
    } else {
        statusText = "नया कॉन्टैक्ट जोड़ने की स्क्रीन खोल रहा हूँ..."
        addNewContact(number = "")
    }
}
private fun addNewContact(number: String) {
    val intent = Intent(android.content.Intent.ACTION_INSERT).apply {
        type = android.provider.ContactsContract.RawContacts.CONTENT_TYPE
        if (number.isNotEmpty()) {
            putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, number)
        }
    }
    startActivity(intent)
}
