package com.jara.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.speech.RecognizerIntent
import android.telecom.TelecomManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.Locale

data class ChatMessage(val id: Int, val sender: String, val text: String, val isUser: Boolean)

class MainActivity : ComponentActivity() {

    private var statusText by mutableStateOf("JARA AI तैयार है")
    private val messages = mutableStateListOf<ChatMessage>()
    private var messageIdCounter = 0

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.firstOrNull()?.trim().orEmpty()
            if (spokenText.isNotEmpty()) {
                addMessage(spokenText, isUser = true)
                handleVoiceCommand(spokenText)
            } else {
                statusText = "आवाज़ समझ नहीं आई"
            }
        }
    }

    private val callPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        statusText = if (granted) "अनुमति मिल गई" else "अनुमति नहीं मिली"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addMessage("नमस्ते, मैं ज़ारा हूँ। बताइए मैं आपकी क्या मदद करूँ?", isUser = false)
        
        setContent {
            MaterialTheme {
                JaraAssistantScreen(
                    statusText = statusText,
                    messages = messages,
                    onMicClick = { startVoiceListening() },
                    onQuickCommand = { cmd -> handleVoiceCommand(cmd) }
                )
            }
        }
    }

    private fun addMessage(text: String, isUser: Boolean) {
        messages.add(
            ChatMessage(
                id = messageIdCounter++,
                sender = if (isUser) "आप" else "ZARA",
                text = text,
                isUser = isUser
            )
        )
    }

    private fun startVoiceListening() {
        statusText = "सुन रही हूँ..."
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            statusText = "डिवाइस पर वॉयस सपोर्ट नहीं है"
        }
    }

    private fun handleVoiceCommand(command: String) {
        val lower = command.lowercase(Locale.getDefault())

        when {
            lower.contains("kaटो") || lower.contains("कट") || lower.contains("end") -> {
                statusText = "कॉल कट कर रही हूँ"
                addMessage("ठीक है, कॉल काट रही हूँ।", isUser = false)
                endActiveCall()
            }
            lower.contains("video వీడియో") || lower.contains("video") -> {
                val digits = lower.filter { it.isDigit() }
                statusText = "वीडियो कॉल शुरू हो रहा है"
                addMessage("वीडियो कॉल लगा रही हूँ: $digits", isUser = false)
                startVideoCall(digits)
            }
            lower.contains("new") || lower.contains("नया") || lower.contains("save") || lower.contains("सेव") -> {
                val digits = lower.filter { it.isDigit() }
                statusText = "नया कॉन्टैक्ट खोल रही हूँ"
                addMessage("कॉन्टैक्ट में जोड़ रही हूँ...", isUser = false)
                addNewContact(digits)
            }
            lower.contains("youtube") || lower.contains("गाना") || lower.contains("song") -> {
                val query = lower.replace("youtube", "").replace("गाना", "").trim()
                statusText = "यूट्यूब पर चला रही हूँ"
                addMessage("यूट्यूब पर $query चला रही हूँ।", isUser = false)
                openYouTubeSearch(query)
            }
            lower.contains("call") || lower.contains("कॉल") -> {
                val digits = lower.filter { it.isDigit() }
                statusText = "कॉल लगा रही हूँ"
                addMessage("कॉल लग रहा है: $digits", isUser = false)
                makePhoneCall(digits)
            }
            else -> {
                statusText = "कमांड समझ नहीं आई"
                addMessage("माफ़ कीजिएगा, मैं यह नहीं कर सकती।", isUser = false)
            }
        }
    }

    private fun openYouTubeSearch(query: String) {
        val uri = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
        startActivity(Intent(Intent.ACTION_VIEW, uri))
    }

    private fun makePhoneCall(number: String) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$number")))
        } else {
            callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
        }
    }

    private fun endActiveCall() {
        val telecomManager = getSystemService(TELECOM_SERVICE) as? TelecomManager
        try {
            telecomManager?.endCall()
        } catch (_: SecurityException) {}
    }

    private fun startVideoCall(number: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
            putExtra("android.telecom.extra.START_CALL_WITH_VIDEO_STATE", 3)
        }
        startActivity(intent)
    }

    private fun addNewContact(number: String) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            if (number.isNotEmpty()) putExtra(ContactsContract.Intents.Insert.PHONE, number)
        }
        startActivity(intent)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JaraAssistantScreen(
    statusText: String,
    messages: List<ChatMessage>,
    onMicClick: () -> Unit,
    onQuickCommand: (String) -> Unit
) {
    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shadowElevation = 4.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Color.Magenta, Color.Blue))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SmartToy, contentDescription = null, tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("ZARA AI", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                        Text(statusText, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(text = "${msg.sender}: ${msg.text}", modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { onQuickCommand("YouTube पर गाना") }, label = { Text("यूट्यूब गाना") })
                AssistChip(onClick = { onQuickCommand("कॉल 9123456789") }, label = { Text("कॉल करें") })
                AssistChip(onClick = { onQuickCommand("वीडियो कॉल 9123456789") }, label = { Text("वीडियो कॉल") })
                AssistChip(onClick = { onQuickCommand("काटो") }, label = { Text("कॉल कट") })
            }

            Button(
                onClick = onMicClick,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Mic, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("बोलकर कमांड दें", fontWeight = FontWeight.Bold)
            }
        }
    }
}
