package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.media.ChatImageCodec
import com.example.data.model.BanglishAssistResult
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMood
import com.example.data.model.Conversation
import com.example.data.model.MessageType
import com.example.data.model.SmartReplyPair
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "AiChatHelper"

class AiChatHelperRepository {

    private val translationModel by lazy {
        Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
    }

    private val smartReplySchema = Schema.obj(
        properties = mapOf(
            "replies" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "englishText" to Schema.string(
                            description = "A concise, natural context-aware reply in conversational English (under 42 chars)"
                        ),
                        "banglaText" to Schema.string(
                            description = "A natural, warm equivalent reply in Bangladeshi Bangla script (বাংলা, under 42 chars)"
                        ),
                        "tone" to Schema.string(
                            description = "One-word intent/tone label like Quick, Warm, Confirm, or Ask"
                        ),
                    )
                ),
                description = "Exactly 3 distinct, quick, context-aware replies, each in both English and Bangladeshi Bangla script"
            ),
        )
    )

    private val smartReplyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = smartReplySchema
            }
        )
    }

    private val banglishAssistSchema = Schema.obj(
        properties = mapOf(
            "banglaScript" to Schema.string(description = "Natural everyday Bangladeshi Bangla in Bengali script"),
            "naturalEnglish" to Schema.string(description = "Natural conversational English translation"),
            "polishedBanglish" to Schema.string(description = "Clean, natural Banglish written in Latin script"),
        )
    )

    private val banglishAssistModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = banglishAssistSchema
            }
        )
    }

    private val moodDetectSchema = Schema.obj(
        properties = mapOf(
            "moodKey" to Schema.enumeration(
                values = ChatMood.entries.map { it.key },
                description = "Best matching conversation mood palette key"
            )
        )
    )

    private val moodDetectModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = moodDetectSchema
            }
        )
    }

    suspend fun translateMessage(messageText: String): Result<String> {
        return try {
            val prompt = buildString {
                appendLine("You are a helpful Bangladeshi bilingual translator inside FaizoWorld chat.")
                appendLine("If the text is in Bangla (Bengali script) or Banglish (Bangla written in Latin letters like 'kemon acho', 'ajke dekha hobe'), translate it naturally into English AND also provide the clean Bengali script if it was Banglish (format: English • বাংলা: ...).")
                appendLine("If the text is in English, translate it naturally into polite everyday Bangla (Bengali script).")
                appendLine("Return ONLY the translated output with no extra preamble or quotes.")
                appendLine()
                appendLine("Message: $messageText")
            }
            val response = withTimeout(60_000L) {
                translationModel.generateContent(prompt)
            }
            val translated = response.text?.trim()
            if (!translated.isNullOrBlank()) {
                Result.success(translated)
            } else {
                Result.failure(IllegalStateException("Translation returned an empty response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Translation timed out", e)
            Result.failure(IllegalStateException("Translation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Translation failed", e)
            Result.failure(e)
        }
    }

    suspend fun assistBanglish(draftText: String): Result<BanglishAssistResult> {
        val cleanDraft = draftText.trim()
        if (cleanDraft.isBlank()) {
            return Result.failure(IllegalArgumentException("Type some Banglish, Bangla, or English text first."))
        }
        return try {
            val prompt = buildString {
                appendLine("You are a natural Bangladeshi Banglish-to-Bangla and English writing assistant for FaizoWorld.")
                appendLine("Convert the user's chat draft into:")
                appendLine("1. banglaScript: warm, natural everyday Bangladeshi Bengali script (বাংলা).")
                appendLine("2. naturalEnglish: natural friendly conversational English.")
                appendLine("3. polishedBanglish: clear, natural Banglish in Latin letters.")
                appendLine("Preserve the sender's tone and meaning accurately.")
                appendLine()
                appendLine("Draft: $cleanDraft")
            }
            val response = withTimeout(60_000L) {
                banglishAssistModel.generateContent(prompt)
            }
            val jsonString = response.text
                ?: throw IllegalStateException("Banglish assistant returned an empty response.")
            val json = JSONObject(jsonString)
            Result.success(
                BanglishAssistResult(
                    banglaScript = json.optString("banglaScript", cleanDraft).ifBlank { cleanDraft },
                    naturalEnglish = json.optString("naturalEnglish", cleanDraft).ifBlank { cleanDraft },
                    polishedBanglish = json.optString("polishedBanglish", cleanDraft).ifBlank { cleanDraft },
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Banglish assist timed out", e)
            Result.failure(IllegalStateException("Banglish assistant timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Banglish assist failed", e)
            Result.failure(e)
        }
    }

    suspend fun detectConversationMood(recentMessages: List<ChatMessage>): Result<ChatMood> {
        return try {
            val snippet = recentMessages.takeLast(8).joinToString("\n") { "${it.senderName}: ${it.text}" }
            val prompt = buildString {
                appendLine("Analyze the emotional tone of these recent FaizoWorld chat messages and pick the single best moodKey:")
                appendLine("- indigo_sky: everyday balanced friendly chat")
                appendLine("- dhaka_sunset: warm, excited, celebratory, evening hangout plans")
                appendLine("- emerald_tea: calm, relaxed, grateful, peaceful morning/tea vibes")
                appendLine("- lavender_calm: thoughtful, supportive, empathetic, late-night talk")
                appendLine("- midnight_focus: deep focus, study/work coordination, minimal distraction")
                appendLine()
                appendLine("Messages:")
                appendLine(snippet.ifBlank { "Starting a fresh friendly conversation" })
            }
            val response = withTimeout(60_000L) {
                moodDetectModel.generateContent(prompt)
            }
            val jsonString = response.text
                ?: throw IllegalStateException("Mood detection returned empty text.")
            val key = JSONObject(jsonString).optString("moodKey", ChatMood.INDIGO_SKY.key)
            Result.success(ChatMood.fromKey(key))
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Mood detection timed out", e)
            Result.failure(IllegalStateException("Mood analysis timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Mood detection failed", e)
            Result.failure(e)
        }
    }

    suspend fun suggestSmartReplies(
        conversation: Conversation?,
        recentMessages: List<ChatMessage>,
        currentUserId: String,
    ): Result<List<SmartReplyPair>> {
        var attachedPhoto: Bitmap? = null
        return try {
            val contextMessages = recentMessages.takeLast(8)
            val contextLines = contextMessages.joinToString("\n") { msg ->
                val speaker = if (msg.senderId == currentUserId) "Me" else msg.senderName.ifBlank { "Friend" }
                val typePrefix = when (msg.resolvedType()) {
                    MessageType.IMAGE -> "[Photo] "
                    MessageType.VOICE -> "[Voice note ${msg.mediaDurationSec ?: 0}s] "
                    MessageType.VIDEO -> "[Video${msg.fileName?.let { ": $it" } ?: ""}] "
                    MessageType.FILE -> "[File${msg.fileName?.let { ": $it" } ?: ""}] "
                    MessageType.CALL_LOG -> "[Voice call] "
                    MessageType.TEMP_NOTE -> "[Temporary note] "
                    MessageType.POLL -> "[Poll] "
                    MessageType.GAME -> "[Tic-Tac-Toe game] "
                    MessageType.COUNTDOWN -> "[Event countdown] "
                    MessageType.TEXT -> ""
                }
                val replyNote = if (msg.hasReplyAnchor()) " (replying to \"${msg.replyToSnippet?.take(50)}\")" else ""
                "$speaker$replyNote: $typePrefix${msg.text}"
            }

            val latestIncoming = latestIncomingMessageForSmartReply(recentMessages, currentUserId)
                ?: recentMessages.lastOrNull { it.senderId != currentUserId && it.resolvedType() != MessageType.CALL_LOG }

            if (latestIncoming?.resolvedType() == MessageType.IMAGE && !latestIncoming.mediaData.isNullOrBlank()) {
                attachedPhoto = ChatImageCodec.decodeBase64ToBitmap(latestIncoming.mediaData)
            }

            val chatTitle = conversation?.displayTitle(currentUserId).orEmpty().ifBlank { "FaizoWorld Chat" }
            val chatKind = if (conversation?.isGroup() == true) "Group chat (${conversation.memberUids.size} members)" else "1-on-1 chat"
            val moodLabel = conversation?.resolvedMood()?.label ?: ChatMood.INDIGO_SKY.label
            val anchorLine = if (conversation?.hasActiveAnchor() == true) {
                "Pinned thread anchor by ${conversation.anchorAuthorName}: ${conversation.anchorText}"
            } else {
                ""
            }

            val prompt = buildString {
                appendLine("You generate exactly 3 quick, context-aware smart reply pairs (in BOTH English and Bangladeshi Bangla script) for an incoming message in FaizoWorld.")
                appendLine("Chat details: $chatKind titled \"$chatTitle\" • Mood: $moodLabel")
                if (anchorLine.isNotBlank()) {
                    appendLine(anchorLine)
                }
                if (latestIncoming != null) {
                    val sender = latestIncoming.senderName.ifBlank { "Friend" }
                    val incomingText = latestIncoming.text.ifBlank {
                        when (latestIncoming.resolvedType()) {
                            MessageType.IMAGE -> "[Sent a photo]"
                            MessageType.VOICE -> "[Sent a ${latestIncoming.mediaDurationSec ?: 0}s voice note]"
                            MessageType.VIDEO -> "[Sent a video${latestIncoming.fileName?.let { ": $it" } ?: ""}]"
                            MessageType.FILE -> "[Sent a file${latestIncoming.fileName?.let { ": $it" } ?: ""}]"
                            else -> "[Incoming message]"
                        }
                    }
                    appendLine("Latest incoming message from $sender to reply to: \"$incomingText\"")
                }
                if (attachedPhoto != null) {
                    appendLine("The incoming message includes the attached photo—incorporate what is visible in the photo into your replies.")
                }
                appendLine("Rules:")
                appendLine("1. Return EXACTLY 3 distinct items in `replies` covering varied natural intents (e.g., affirmative/warm, quick acknowledgment, thoughtful follow-up/question).")
                appendLine("2. Each item MUST have `englishText` (conversational English, <= 42 chars), `banglaText` (natural everyday Bangladeshi Bengali script বাংলা, <= 42 chars), and a 1-word `tone`.")
                appendLine("3. Replies must directly and naturally respond to the incoming message (understand Banglish/Bangla/English seamlessly).")
                appendLine("4. If the conversation has no incoming message yet, suggest 3 friendly bilingual greeting options.")
                appendLine()
                appendLine("Recent conversation:")
                appendLine(contextLines.ifBlank { "New active conversation — no messages sent yet." })
            }

            val response = withTimeout(60_000L) {
                val bitmap = attachedPhoto
                if (bitmap != null) {
                    smartReplyModel.generateContent(
                        content {
                            image(bitmap)
                            text(prompt)
                        }
                    )
                } else {
                    smartReplyModel.generateContent(prompt)
                }
            }
            val jsonString = response.text
                ?: throw IllegalStateException("Smart reply model returned empty text.")
            val replies = parseBilingualSmartReplyPairsJson(jsonString)

            if (replies.isNotEmpty()) {
                Result.success(replies)
            } else {
                Result.failure(IllegalStateException("No smart replies generated."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Smart reply timed out", e)
            Result.failure(IllegalStateException("Smart replies timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Smart reply failed", e)
            Result.failure(e)
        } finally {
            attachedPhoto?.let { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    }

    companion object {
        fun latestIncomingMessageForSmartReply(
            messages: List<ChatMessage>,
            currentUserId: String,
        ): ChatMessage? {
            val latest = messages.lastOrNull() ?: return null
            if (latest.senderId.isBlank() || latest.senderId == currentUserId) return null
            if (latest.resolvedType() == MessageType.CALL_LOG) return null
            return latest
        }

        internal fun parseBilingualSmartReplyPairsJson(jsonString: String): List<SmartReplyPair> {
            val json = JSONObject(jsonString)
            val arr = json.optJSONArray("replies") ?: return emptyList()
            val results = mutableListOf<SmartReplyPair>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val en = item.optString("englishText").trim()
                val bn = item.optString("banglaText").trim()
                val tone = item.optString("tone").trim()
                if (en.isNotBlank() && bn.isNotBlank()) {
                    results.add(
                        SmartReplyPair(
                            id = "reply_${i}_${en.hashCode()}",
                            englishText = en,
                            banglaText = bn,
                            tone = tone,
                        )
                    )
                }
                if (results.size >= 3) break
            }
            return results
        }
    }
}
