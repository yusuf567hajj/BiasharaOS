package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.rememberAsyncDrawableBitmap
import com.example.data.model.Business
import com.example.data.model.SubscriptionPlan
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiChatUiState
import com.example.ui.viewmodel.AiInsightUiState

private val QUICK_QUESTIONS = listOf(
    "How much did I sell today?",
    "Which products need restocking?",
    "Which customers owe me money?",
    "Compare profit vs expenses"
)

@Composable
fun BiasharaAiScreen(
    business: Business,
    periodLabel: String,
    messages: List<AiChatMessage>,
    chatState: AiChatUiState,
    insightState: AiInsightUiState,
    onAskQuestion: (String) -> Unit,
    onGenerateBrief: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val plan = remember(business.subscriptionPlan) { SubscriptionPlan.fromId(business.subscriptionPlan) }
    val quotaRatio = (business.aiQueriesUsedMonth.toFloat() / plan.aiMonthlyLimit.coerceAtLeast(1)).coerceIn(0f, 1f)
    val isBusy = chatState is AiChatUiState.Loading || chatState is AiChatUiState.Streaming

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Banner
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = DeepNavy)
                ) {
                    Column {
                        val bannerBitmap = rememberAsyncDrawableBitmap(R.drawable.img_biashara_ai_banner_1796915022257)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                        ) {
                            if (bannerBitmap != null) {
                                Image(
                                    bitmap = bannerBitmap,
                                    contentDescription = "Biashara AI business intelligence illustration",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, DeepNavy.copy(alpha = 0.92f))
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFF34D399))
                                Column {
                                    Text(
                                        text = "Biashara AI Advisor",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Grounded in ${business.name} ($periodLabel)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Monthly AI Quota (${plan.title})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF93C5FD)
                                )
                                Text(
                                    text = "${business.aiQueriesUsedMonth} / ${plan.aiMonthlyLimit} queries",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                            LinearProgressIndicator(
                                progress = { quotaRatio },
                                modifier = Modifier.fillMaxWidth(),
                                color = if (quotaRatio > 0.9f) WarningAmber else EmeraldGreen,
                                trackColor = Color.White.copy(alpha = 0.16f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Shield,
                                    contentDescription = "Read-only safety indicator",
                                    tint = Color(0xFF34D399),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Read-only analyst: never edits prices, refunds, or stock without your confirmation.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }
                    }
                }
            }

            // Executive Brief Structured Insights Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Executive Health Brief", style = MaterialTheme.typography.titleMedium)
                            Button(
                                onClick = onGenerateBrief,
                                enabled = insightState !is AiInsightUiState.Loading,
                                modifier = Modifier.testTag("ai_executive_brief_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Generate Brief")
                            }
                        }

                        when (insightState) {
                            is AiInsightUiState.Idle -> {
                                Text(
                                    "Generate a structured brief summarizing sales velocity, gross profit, receivables risk, and restock priorities.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            is AiInsightUiState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text("Analyzing live sales, expenses, and inventory...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            is AiInsightUiState.Ready -> {
                                val report = insightState.report
                                val badgeColor = when (report.healthStatus) {
                                    "GROWING" -> EmeraldGreen
                                    "ATTENTION_NEEDED" -> ErrorRed
                                    "NEW_WORKSPACE" -> PrimaryBlue
                                    else -> WarningAmber
                                }
                                Surface(
                                    color = badgeColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = report.healthStatus.replace('_', ' '),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(report.headline, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                if (report.recommendations.isNotEmpty()) {
                                    Text("Recommended Actions", style = MaterialTheme.typography.labelLarge)
                                    report.recommendations.forEach { rec ->
                                        Text("• $rec", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (report.restockPriority.isNotEmpty()) {
                                    Text("Restock / Pricing Watchlist", style = MaterialTheme.typography.labelLarge)
                                    report.restockPriority.forEach { item ->
                                        Text("• $item", style = MaterialTheme.typography.bodySmall, color = WarningAmber)
                                    }
                                }
                            }
                            is AiInsightUiState.Error -> {
                                Text(insightState.message, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(onClick = onGenerateBrief) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry Brief")
                                }
                            }
                        }
                    }
                }
            }

            // Quick Question Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Quick Prompts", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(QUICK_QUESTIONS) { prompt ->
                            AssistChip(
                                onClick = { if (!isBusy) onAskQuestion(prompt) },
                                label = { Text(prompt) }
                            )
                        }
                    }
                }
            }

            // Chat History
            if (messages.isEmpty() && chatState is AiChatUiState.Idle) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "Ask any question about ${business.name}'s cash flow, M-PESA collections, low stock, or customer debts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    AiMessageBubble(isUser = msg.isUser, text = msg.text)
                }
            }

            // Active Streaming / Loading / Error Bubble
            when (chatState) {
                is AiChatUiState.Loading -> {
                    item {
                        AiMessageBubble(isUser = false, text = "Thinking through your ledger...")
                    }
                }
                is AiChatUiState.Streaming -> {
                    item {
                        AiMessageBubble(isUser = false, text = chatState.partialText)
                    }
                }
                is AiChatUiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = chatState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                is AiChatUiState.Idle -> Unit
            }
        }

        // Bottom Prompt Bar
        Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask Biashara AI...") },
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input")
                )
                IconButton(
                    onClick = {
                        val q = inputText.trim()
                        if (q.isNotEmpty() && !isBusy) {
                            inputText = ""
                            onAskQuestion(q)
                        }
                    },
                    enabled = inputText.isNotBlank() && !isBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_send_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send question to Biashara AI",
                            tint = PrimaryBlue
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiMessageBubble(isUser: Boolean, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) PrimaryBlue else MaterialTheme.colorScheme.surface,
            contentColor = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            tonalElevation = if (isUser) 0.dp else 1.dp,
            modifier = Modifier.fillMaxWidth(0.88f)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}
