package com.example.services

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.FluidIslandApplication
import com.example.core.model.IslandEvent
import com.example.ui.theme.FluidIslandTheme

class InlineReplyActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as FluidIslandApplication).container
        val target = container.pendingReplyTarget
        if (target == null) {
            finish()
            return
        }
        val (notification, action) = target

        setContent {
            FluidIslandTheme {
                var replyText by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = {
                        container.pendingReplyTarget = null
                        finish()
                    },
                    shape = RoundedCornerShape(24.dp),
                    title = {
                        Text(
                            text = "Reply to ${notification.sender ?: notification.appName}",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            notification.message?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3
                                )
                            }
                            OutlinedTextField(
                                value = replyText,
                                onValueChange = { replyText = it },
                                label = { Text("Message") },
                                singleLine = false,
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("inline_reply_input")
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                container.notificationActionHandler.sendInlineReply(action, replyText)
                                container.pendingReplyTarget = null
                                container.stateEngine.dispatch(IslandEvent.SwipeUp)
                                finish()
                            },
                            enabled = replyText.isNotBlank(),
                            modifier = Modifier.testTag("inline_reply_send")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send reply", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(action.title)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                container.pendingReplyTarget = null
                                finish()
                            }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}
