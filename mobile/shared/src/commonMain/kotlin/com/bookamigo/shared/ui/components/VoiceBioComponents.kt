package com.bookamigo.shared.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookamigo.shared.platform.SelectedFile
import com.bookamigo.shared.platform.VoiceCaptureResult
import com.bookamigo.shared.platform.createVoiceBioAdapter
import com.bookamigo.shared.theme.BookAmigoBrandColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceBioAssistantCard(
    languageTag: String,
    onLanguageChange: (String) -> Unit,
    hasAudioAttached: Boolean,
    audioBytes: ByteArray?,
    savedAudioUrl: String? = null,
    onTranscriptCaptured: (transcript: String, audioFile: SelectedFile?) -> Unit,
    onAudioRecorded: (SelectedFile) -> Unit,
    onRemoveAudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val voiceAdapter = remember { createVoiceBioAdapter() }
    var isRecordingAudio by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableStateOf(0) }
    var isPlayingPreview by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }

    LaunchedEffect(isRecordingAudio) {
        if (isRecordingAudio) {
            recordingSeconds = 0
            while (isRecordingAudio) {
                delay(1000L)
                recordingSeconds += 1
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceAdapter.stopPlayback()
        }
    }

    val languageOptions = remember {
        listOf(
            "te-IN" to "Telugu (తెలుగు)",
            "hi-IN" to "Hindi (हिन्दी)",
            "en-IN" to "English",
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = BookAmigoBrandColors.GoldTintSurface,
        border = BorderStroke(1.dp, BookAmigoBrandColors.SecondaryGold.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(BookAmigoBrandColors.PrimaryNavy)
                        .clickable {
                            if (isRecordingAudio) return@clickable
                            scope.launch {
                                statusText = null
                                isErrorStatus = false
                                when (val res = voiceAdapter.speakAndTranscribe(languageTag)) {
                                    is VoiceCaptureResult.Success -> {
                                        val txt = res.transcript.orEmpty().trim()
                                        if (txt.isNotEmpty()) {
                                            onTranscriptCaptured(txt, res.audioFile)
                                            statusText = if (res.audioFile != null) {
                                                "Transcribed & voice saved for Admin review."
                                            } else {
                                                "Spoken text added! Tap Record Voice if you also want to save audio."
                                            }
                                        } else if (res.audioFile != null) {
                                            onAudioRecorded(res.audioFile)
                                            statusText = "Voice clip saved for Admin review."
                                        }
                                    }
                                    is VoiceCaptureResult.PermissionDenied -> {
                                        isErrorStatus = true
                                        statusText = res.message
                                    }
                                    is VoiceCaptureResult.Error -> {
                                        isErrorStatus = true
                                        statusText = res.message
                                    }
                                    VoiceCaptureResult.Cancelled -> Unit
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Speak about yourself",
                        tint = BookAmigoBrandColors.SecondaryGold,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Want to talk about yourself?",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BookAmigoBrandColors.PrimaryNavy,
                    )
                    Text(
                        text = "Tap the mic to speak in Telugu or your language — it transcribes automatically & saves voice audio for Admin review.",
                        style = MaterialTheme.typography.labelSmall,
                        color = BookAmigoBrandColors.SecondaryText,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                languageOptions.forEach { (tag, label) ->
                    FilterChip(
                        selected = languageTag == tag,
                        onClick = { onLanguageChange(tag) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BookAmigoBrandColors.PrimaryNavy,
                            selectedLabelColor = BookAmigoBrandColors.GoldenYellowHighlight,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        if (isRecordingAudio) return@Button
                        scope.launch {
                            statusText = null
                            isErrorStatus = false
                            when (val res = voiceAdapter.speakAndTranscribe(languageTag)) {
                                is VoiceCaptureResult.Success -> {
                                    val txt = res.transcript.orEmpty().trim()
                                    if (txt.isNotEmpty()) {
                                        onTranscriptCaptured(txt, res.audioFile)
                                        statusText = if (res.audioFile != null) {
                                            "Transcribed & voice audio captured."
                                        } else {
                                            "Speech transcribed into About You!"
                                        }
                                    } else if (res.audioFile != null) {
                                        onAudioRecorded(res.audioFile)
                                        statusText = "Voice clip captured for Admin review."
                                    }
                                }
                                is VoiceCaptureResult.PermissionDenied -> {
                                    isErrorStatus = true
                                    statusText = res.message
                                }
                                is VoiceCaptureResult.Error -> {
                                    isErrorStatus = true
                                    statusText = res.message
                                }
                                VoiceCaptureResult.Cancelled -> Unit
                            }
                        }
                    },
                    enabled = !isRecordingAudio,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BookAmigoBrandColors.PrimaryNavy,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp), tint = BookAmigoBrandColors.SecondaryGold)
                    Spacer(Modifier.width(5.dp))
                    Text("Speak & Transcribe", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            statusText = null
                            isErrorStatus = false
                            if (!isRecordingAudio) {
                                voiceAdapter.stopPlayback()
                                isPlayingPreview = false
                                val started = voiceAdapter.startAudioRecording()
                                if (started.isSuccess) {
                                    isRecordingAudio = true
                                    statusText = "Recording voice for Admin review..."
                                } else {
                                    isErrorStatus = true
                                    statusText = started.exceptionOrNull()?.message ?: "Unable to start microphone recording."
                                }
                            } else {
                                isRecordingAudio = false
                                when (val stopped = voiceAdapter.stopAudioRecording()) {
                                    is VoiceCaptureResult.Success -> {
                                        stopped.audioFile?.let { audio ->
                                            onAudioRecorded(audio)
                                            statusText = "Voice recording saved (${audio.bytes.size / 1024} KB) for Admin review."
                                        }
                                    }
                                    is VoiceCaptureResult.PermissionDenied -> {
                                        isErrorStatus = true
                                        statusText = stopped.message
                                    }
                                    is VoiceCaptureResult.Error -> {
                                        isErrorStatus = true
                                        statusText = stopped.message
                                    }
                                    VoiceCaptureResult.Cancelled -> Unit
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isRecordingAudio) BookAmigoBrandColors.Error else BookAmigoBrandColors.PrimaryNavy,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (isRecordingAudio) Icons.Default.Stop else Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = if (isRecordingAudio) BookAmigoBrandColors.Error else BookAmigoBrandColors.PrimaryNavy,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isRecordingAudio) "Stop (${recordingSeconds}s)" else if (hasAudioAttached) "Re-record" else "Record Audio",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isRecordingAudio) BookAmigoBrandColors.Error else BookAmigoBrandColors.PrimaryNavy,
                    )
                }
            }

            if (hasAudioAttached) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Voice intro ready for Admin review",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = BookAmigoBrandColors.Success,
                            )
                            Text(
                                text = audioBytes?.let { "${(it.size / 1024).coerceAtLeast(1)} KB audio clip attached" } ?: "Saved on your profile",
                                style = MaterialTheme.typography.labelSmall,
                                color = BookAmigoBrandColors.SecondaryText,
                            )
                        }
                        if (audioBytes != null || !savedAudioUrl.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        if (isPlayingPreview) {
                                            voiceAdapter.stopPlayback()
                                            isPlayingPreview = false
                                        } else {
                                            val playRes = if (audioBytes != null) {
                                                voiceAdapter.playAudio(audioBytes)
                                            } else {
                                                voiceAdapter.playAudioUrl(savedAudioUrl!!)
                                            }
                                            if (playRes.isSuccess) {
                                                isPlayingPreview = true
                                            } else {
                                                isErrorStatus = true
                                                statusText = "Couldn't play voice preview."
                                            }
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (isPlayingPreview) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = "Play voice intro",
                                    modifier = Modifier.size(16.dp),
                                    tint = BookAmigoBrandColors.PrimaryNavy,
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPlayingPreview) "Stop" else "Listen", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        OutlinedButton(
                            onClick = {
                                voiceAdapter.stopPlayback()
                                isPlayingPreview = false
                                onRemoveAudio()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Remove voice intro",
                                modifier = Modifier.size(16.dp),
                                tint = BookAmigoBrandColors.Error,
                            )
                        }
                    }
                }
            }

            statusText?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isErrorStatus) BookAmigoBrandColors.Error else BookAmigoBrandColors.PrimaryNavy,
                )
            }
        }
    }
}
