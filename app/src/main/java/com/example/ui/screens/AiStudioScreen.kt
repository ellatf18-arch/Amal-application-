package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Business
import com.example.data.repository.AiChatRole
import com.example.data.repository.GroundedSearchAnswer
import com.example.ui.theme.AmalEmerald
import com.example.ui.theme.AmalForest
import com.example.ui.theme.AmalForestDarkSurface
import com.example.ui.theme.AmalGold
import com.example.ui.theme.AmalMint
import com.example.ui.theme.AmalPine
import com.example.ui.theme.AmalWarmOffWhite
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.ChatMessageUi

@Composable
fun AiStudioScreen(
    activeBusiness: Business?,
    selectedRole: AiChatRole,
    chatMessages: List<ChatMessageUi>,
    chatStreamingText: String?,
    chatError: String?,
    searchState: AiTaskState<GroundedSearchAnswer>,
    deepThinkingState: AiTaskState<String>,
    onSelectChatRole: (AiChatRole) -> Unit,
    onSendChatMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onRunMarketSearch: (String) -> Unit,
    onRunDeepThinking: (String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("AMAL Chatbot", "Search Intel", "Deep Strategy")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmalForest),
    ) {
        Surface(color = AmalForestDarkSurface) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "AMAL Intelligence Studio",
                    style = MaterialTheme.typography.titleLarge,
                    color = AmalWarmOffWhite,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Advisory AI only — never alters finances or permissions",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmalGold,
                )
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = AmalForestDarkSurface,
            contentColor = AmalGold,
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1) },
                )
            }
        }

        when (selectedTab) {
            0 -> ChatTab(
                activeBusiness = activeBusiness,
                selectedRole = selectedRole,
                messages = chatMessages,
                streamingText = chatStreamingText,
                error = chatError,
                onSelectRole = onSelectChatRole,
                onSend = onSendChatMessage,
                onClear = onClearChat,
            )
            1 -> SearchIntelTab(
                searchState = searchState,
                onRunSearch = onRunMarketSearch,
            )
            else -> DeepThinkingTab(
                activeBusiness = activeBusiness,
                deepThinkingState = deepThinkingState,
                onRunDeepThinking = onRunDeepThinking,
            )
        }
    }
}

@Composable
private fun ChatTab(
    activeBusiness: Business?,
    selectedRole: AiChatRole,
    messages: List<ChatMessageUi>,
    streamingText: String?,
    error: String?,
    onSelectRole: (AiChatRole) -> Unit,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
) {
    var input by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(AiChatRole.entries) { role ->
                    FilterChip(
                        selected = role == selectedRole,
                        onClick = { onSelectRole(role) },
                        label = { Text(role.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmalGold,
                            selectedLabelColor = AmalForest,
                            containerColor = AmalPine,
                            labelColor = AmalWarmOffWhite,
                        ),
                        border = null,
                    )
                }
            }
            IconButton(onClick = onClear) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear chat history", tint = AmalWarmOffWhite)
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            if (messages.isEmpty() && streamingText == null) {
                item {
                    Surface(
                        color = AmalForestDarkSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, AmalPine),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.SmartToy, contentDescription = null, tint = AmalMint)
                                Text(
                                    text = "Ready as ${selectedRole.label}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmalWarmOffWhite,
                                )
                            }
                            Text(
                                text = "Ask for bilingual EN/Amharic/Afaan Oromo menu descriptions, QR table-tent copy, or hospitality operations advice${activeBusiness?.let { " for ${it.name}" } ?: ""}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AmalWarmOffWhite.copy(alpha = 0.78f),
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubble(isUser = msg.isUser, roleLabel = msg.roleLabel, text = msg.text)
            }

            if (streamingText != null) {
                item {
                    ChatBubble(
                        isUser = false,
                        roleLabel = "${selectedRole.label} (streaming…)",
                        text = streamingText.ifEmpty { "Thinking…" },
                    )
                }
            }
        }

        if (error != null) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask AMAL AI…") },
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = AmalWarmOffWhite,
                    unfocusedTextColor = AmalWarmOffWhite,
                    focusedBorderColor = AmalGold,
                    unfocusedBorderColor = AmalPine,
                    focusedPlaceholderColor = AmalWarmOffWhite.copy(alpha = 0.55f),
                    unfocusedPlaceholderColor = AmalWarmOffWhite.copy(alpha = 0.55f),
                ),
                shape = RoundedCornerShape(14.dp),
            )
            Button(
                onClick = {
                    val toSend = input
                    input = ""
                    onSend(toSend)
                },
                enabled = input.isNotBlank() && streamingText == null,
                modifier = Modifier
                    .height(54.dp)
                    .testTag("ai_chat_send_button"),
                colors = ButtonDefaults.buttonColors(containerColor = AmalGold, contentColor = AmalForest),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
            }
        }
    }
}

@Composable
private fun ChatBubble(isUser: Boolean, roleLabel: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (isUser) AmalPine else AmalForestDarkSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, if (isUser) AmalMint.copy(alpha = 0.5f) else AmalPine),
            modifier = Modifier.fillMaxWidth(0.88f),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) AmalMint else AmalGold,
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmalWarmOffWhite,
                )
            }
        }
    }
}

@Composable
private fun SearchIntelTab(
    searchState: AiTaskState<GroundedSearchAnswer>,
    onRunSearch: (String) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("Jimma Ethiopia coffee tourism and hospitality trends") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Google Search Grounded Market Intelligence",
                style = MaterialTheme.typography.titleMedium,
                color = AmalWarmOffWhite,
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Hospitality or Ethiopian market query") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = AmalWarmOffWhite,
                    unfocusedTextColor = AmalWarmOffWhite,
                    focusedBorderColor = AmalGold,
                    unfocusedBorderColor = AmalPine,
                ),
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onRunSearch(query) },
                enabled = query.isNotBlank() && searchState !is AiTaskState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = AmalMint, contentColor = AmalForest),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Search, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Search with Live Google Grounding")
            }
        }

        when (searchState) {
            is AiTaskState.Idle -> {}
            is AiTaskState.Loading, is AiTaskState.Streaming -> {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = AmalGold, modifier = Modifier.size(22.dp))
                        Text("Querying live search grounding…", color = AmalWarmOffWhite)
                    }
                }
            }
            is AiTaskState.Error -> {
                item {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp)) {
                        Text(searchState.message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
                    }
                }
            }
            is AiTaskState.Success -> {
                item {
                    Surface(
                        color = AmalForestDarkSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, AmalPine),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = searchState.data.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AmalWarmOffWhite,
                            )
                            if (searchState.data.sources.isNotEmpty()) {
                                Text("Grounded Sources", style = MaterialTheme.typography.labelMedium, color = AmalGold)
                                searchState.data.sources.forEach { (title, uri) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
                                                }
                                            }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = AmalMint, modifier = Modifier.size(16.dp))
                                        Text(title, style = MaterialTheme.typography.bodySmall, color = AmalMint)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeepThinkingTab(
    activeBusiness: Business?,
    deepThinkingState: AiTaskState<String>,
    onRunDeepThinking: (String) -> Unit,
) {
    var prompt by remember(activeBusiness?.id) {
        mutableStateOf(
            "Design a 90-day Digital Menu + QR rollout and Standard-to-Premium conversion strategy for ${activeBusiness?.name ?: "a Jimma coffee house & restaurant"} expanding to 3 Ethiopian branches."
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Psychology, contentDescription = null, tint = AmalGold)
                Text(
                    text = "High-Thinking Strategic Advisor",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmalWarmOffWhite,
                )
            }
            Text(
                text = "Uses deep reasoning mode (ThinkingLevel.HIGH) for complex multi-branch & SaaS strategy.",
                style = MaterialTheme.typography.bodySmall,
                color = AmalWarmOffWhite.copy(alpha = 0.72f),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = AmalWarmOffWhite,
                    unfocusedTextColor = AmalWarmOffWhite,
                    focusedBorderColor = AmalGold,
                    unfocusedBorderColor = AmalPine,
                ),
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onRunDeepThinking(prompt) },
                enabled = prompt.isNotBlank() && deepThinkingState !is AiTaskState.Loading && deepThinkingState !is AiTaskState.Streaming,
                colors = ButtonDefaults.buttonColors(containerColor = AmalGold, contentColor = AmalForest),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Run Deep Strategic Reasoning")
            }
        }

        when (deepThinkingState) {
            is AiTaskState.Idle -> {}
            is AiTaskState.Loading -> {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = AmalGold, modifier = Modifier.size(22.dp))
                        Text("Deep reasoning in progress…", color = AmalWarmOffWhite)
                    }
                }
            }
            is AiTaskState.Streaming -> {
                item {
                    Surface(
                        color = AmalForestDarkSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, AmalGold.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = deepThinkingState.partialText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmalWarmOffWhite,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            is AiTaskState.Error -> {
                item {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp)) {
                        Text(deepThinkingState.message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
                    }
                }
            }
            is AiTaskState.Success -> {
                item {
                    Surface(
                        color = AmalForestDarkSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, AmalEmerald),
                    ) {
                        Text(
                            text = deepThinkingState.data,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmalWarmOffWhite,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
        }
    }
}
