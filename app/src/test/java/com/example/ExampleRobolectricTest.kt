package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.media.PendingUploadsStore
import com.example.data.media.VoiceNotePlayer
import com.example.data.model.MessageType
import com.example.data.model.PendingMediaUpload
import com.example.data.notifications.CallNotificationActionReceiver
import com.example.data.notifications.FaizoNotificationHelper
import com.example.data.repository.AiChatHelperRepository
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("FaizoWorld", appName)
  }

  @Test
  fun `parseBilingualSmartReplyPairsJson parses up to three english and bangla pairs`() {
    val json = """
      {
        "replies": [
          {"englishText": "Yes, sure!", "banglaText": "হ্যাঁ, অবশ্যই!", "tone": "Confirm"},
          {"englishText": "On my way", "banglaText": "রওনা দিয়েছি", "tone": "Quick"},
          {"englishText": "What time?", "banglaText": "কয়টার দিকে?", "tone": "Ask"},
          {"englishText": "Extra fourth", "banglaText": "অতিরিক্ত", "tone": "Extra"}
        ]
      }
    """.trimIndent()

    val result = AiChatHelperRepository.parseBilingualSmartReplyPairsJson(json)
    assertEquals(3, result.size)
    assertEquals("Yes, sure!", result[0].englishText)
    assertEquals("হ্যাঁ, অবশ্যই!", result[0].banglaText)
    assertEquals("Confirm", result[0].tone)
    assertEquals("On my way", result[1].englishText)
    assertEquals("রওনা দিয়েছি", result[1].banglaText)
    assertEquals("What time?", result[2].englishText)
    assertEquals("কয়টার দিকে?", result[2].banglaText)
  }

  @Test
  fun `parseBilingualSmartReplyPairsJson filters blank items and handles empty arrays`() {
    val json = """
      {
        "replies": [
          {"englishText": "   ", "banglaText": "ভালো আছি", "tone": "Warm"},
          {"englishText": "I am good!", "banglaText": "ভালো আছি!", "tone": "Warm"}
        ]
      }
    """.trimIndent()

    val result = AiChatHelperRepository.parseBilingualSmartReplyPairsJson(json)
    assertEquals(1, result.size)
    assertEquals("I am good!", result.first().englishText)
    assertEquals("ভালো আছি!", result.first().banglaText)

    val emptyResult = AiChatHelperRepository.parseBilingualSmartReplyPairsJson("""{"replies":[]}""")
    assertTrue(emptyResult.isEmpty())
  }

  @Test
  fun `MainActivity call intent helpers identify incoming and accept intents cleanly`() {
    val messageOnlyIntent = Intent().apply {
      putExtra(FaizoNotificationHelper.EXTRA_CONVERSATION_ID, "conv_1")
    }
    assertFalse(MainActivity.isIncomingCallIntent(messageOnlyIntent))
    assertFalse(MainActivity.isAcceptCallIntent(messageOnlyIntent))

    val incomingCallIntent = Intent().apply {
      putExtra(FaizoNotificationHelper.EXTRA_CONVERSATION_ID, "conv_1")
      putExtra(FaizoNotificationHelper.EXTRA_CALL_ID, "call_99")
    }
    assertTrue(MainActivity.isIncomingCallIntent(incomingCallIntent))
    assertFalse(MainActivity.isAcceptCallIntent(incomingCallIntent))

    val acceptCallIntent = Intent().apply {
      putExtra(FaizoNotificationHelper.EXTRA_CONVERSATION_ID, "conv_1")
      putExtra(FaizoNotificationHelper.EXTRA_CALL_ID, "call_99")
      putExtra(FaizoNotificationHelper.EXTRA_CALL_ACTION, CallNotificationActionReceiver.ACTION_ACCEPT_CALL)
    }
    assertTrue(MainActivity.isIncomingCallIntent(acceptCallIntent))
    assertTrue(MainActivity.isAcceptCallIntent(acceptCallIntent))
    assertTrue(MainActivity.shouldBypassSplashForIntent(messageOnlyIntent))
    assertTrue(MainActivity.shouldBypassSplashForIntent(incomingCallIntent))
    assertFalse(MainActivity.shouldBypassSplashForIntent(Intent()))
  }

  @Test
  fun `splash caption resource matches exact branding string`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals(
      "Faizoworld Powered by ZenthioniX",
      context.getString(R.string.splash_powered_caption),
    )
  }

  @Test
  fun `PendingUploadsStore persists and cleans up text, voice blobs, and file uploads`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = PendingUploadsStore(context)
    val dummyDoc = File(context.cacheDir, "offline_doc.pdf").apply {
      writeText("%PDF-1.4 sample")
    }

    val textUpload = PendingMediaUpload(
      localId = "txt_1",
      messageType = MessageType.TEXT,
      displayName = "Offline msg",
      rawText = "Offline msg",
      errorMessage = "Queued offline",
    )
    val voiceUpload = PendingMediaUpload(
      localId = "vox_1",
      messageType = MessageType.VOICE,
      displayName = "Voice note (0:05)",
      base64Fallback = "AAAA",
      durationSec = 5L,
      errorMessage = "Queued offline",
    )
    val fileUpload = PendingMediaUpload(
      localId = "doc_1",
      messageType = MessageType.FILE,
      displayName = "offline_doc.pdf",
      uriString = Uri.fromFile(dummyDoc).toString(),
    )

    store.save("u1", "conv_offline", listOf(textUpload, voiceUpload, fileUpload))
    val loaded = store.load("u1", "conv_offline")
    assertEquals(3, loaded.size)
    assertEquals("Offline msg", loaded[0].rawText)
    assertTrue(loaded[0].isFailed)
    assertEquals("AAAA", loaded[1].base64Fallback)
    assertEquals(5L, loaded[1].durationSec)
    assertEquals(Uri.fromFile(dummyDoc).toString(), loaded[2].uriString)

    val blobsDir = File(context.filesDir, "pending_uploads/blobs")
    assertTrue(File(blobsDir, "vox_1.b64").exists())

    store.cleanupBlobsForItem("vox_1")
    assertFalse(File(blobsDir, "vox_1.b64").exists())
    store.save("u1", "conv_offline", emptyList())
    assertTrue(store.load("u1", "conv_offline").isEmpty())
    dummyDoc.delete()
  }

  @Test
  fun `VoiceNotePlayer resets state cleanly on stop`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val player = VoiceNotePlayer(context)
    assertEquals(null, player.playingMessageId.value)
    assertFalse(player.isPaused.value)
    assertEquals(0f, player.progress.value)
    player.stop()
    assertEquals(null, player.playingMessageId.value)
    assertFalse(player.isPaused.value)
    assertEquals(0L, player.currentPositionMs.value)
    assertEquals(0L, player.durationMs.value)
  }
}
