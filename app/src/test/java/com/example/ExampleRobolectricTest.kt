package com.example

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.example.data.media.ChatImageCodec
import com.example.data.media.PendingUploadsStore
import com.example.data.media.VoiceNotePlayer
import com.example.data.model.MessageType
import com.example.data.model.PendingMediaUpload
import com.example.data.notifications.CallNotificationActionReceiver
import com.example.data.notifications.FaizoNotificationHelper
import com.example.data.repository.AiChatHelperRepository
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

  @Test
  fun `FaizoNotificationHelper deletes legacy channels and creates v3 message channel with sound`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val legacyChannel = NotificationChannel(
        FaizoNotificationHelper.LEGACY_CHANNEL_MESSAGES,
        "Legacy Messages",
        NotificationManager.IMPORTANCE_DEFAULT,
      )
      val legacyV2Channel = NotificationChannel(
        FaizoNotificationHelper.LEGACY_CHANNEL_MESSAGES_V2,
        "Legacy Messages V2",
        NotificationManager.IMPORTANCE_DEFAULT,
      )
      manager.createNotificationChannel(legacyChannel)
      manager.createNotificationChannel(legacyV2Channel)
      assertNotNull(manager.getNotificationChannel(FaizoNotificationHelper.LEGACY_CHANNEL_MESSAGES))
      assertNotNull(manager.getNotificationChannel(FaizoNotificationHelper.LEGACY_CHANNEL_MESSAGES_V2))

      FaizoNotificationHelper.ensureChannels(context)

      assertNull(manager.getNotificationChannel(FaizoNotificationHelper.LEGACY_CHANNEL_MESSAGES))
      assertNull(manager.getNotificationChannel(FaizoNotificationHelper.LEGACY_CHANNEL_MESSAGES_V2))
      val v3Channel = manager.getNotificationChannel(FaizoNotificationHelper.CHANNEL_MESSAGES)
      assertNotNull(v3Channel)
      assertEquals(NotificationManager.IMPORTANCE_HIGH, v3Channel!!.importance)
      assertTrue(v3Channel.shouldVibrate())
      assertNotNull(v3Channel.sound)

      val inAppChannel = manager.getNotificationChannel(FaizoNotificationHelper.CHANNEL_MESSAGES_INAPP_SILENT)
      assertNotNull(inAppChannel)
      assertEquals(NotificationManager.IMPORTANCE_HIGH, inAppChannel!!.importance)
      assertNull(inAppChannel.sound)
    }
  }

  @Test
  fun `ChatImageCodec compresses large photo and avatar URIs and decodes data prefix bitmaps`() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val bitmap = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888).apply {
        eraseColor(Color.rgb(38, 120, 210))
      }
      val photoFile = File(context.cacheDir, "test_photo.png")
      FileOutputStream(photoFile).use { out ->
        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
      }
      bitmap.recycle()

      val uri = Uri.fromFile(photoFile)
      val photoResult = ChatImageCodec.compressUriToBase64(context, uri)
      assertTrue("Expected photo compression to succeed", photoResult.isSuccess)
      val photoBase64 = photoResult.getOrThrow()
      assertTrue(photoBase64.isNotBlank())

      val avatarResult = ChatImageCodec.compressUriToAvatarBase64(context, uri)
      assertTrue("Expected avatar compression to succeed", avatarResult.isSuccess)
      val avatarBase64 = avatarResult.getOrThrow()
      assertTrue(avatarBase64.isNotBlank())

      val decodedPlain = ChatImageCodec.decodeBase64ToBitmap(photoBase64)
      assertNotNull(decodedPlain)

      val decodedWithPrefix = ChatImageCodec.decodeBase64ToBitmap("data:image/jpeg;base64,$avatarBase64")
      assertNotNull(decodedWithPrefix)
      assertEquals(decodedWithPrefix!!.width, decodedWithPrefix.height)

      assertNull(ChatImageCodec.decodeBase64ToBitmap("https://example.com/photo.jpg"))

      val cachedBefore = ChatImageCodec.getCachedImageBitmap(photoBase64)
      assertNull(cachedBefore)
      val decodedAsync = ChatImageCodec.decodeBase64ToImageBitmapCached(photoBase64)
      assertNotNull(decodedAsync)
      val cachedAfter = ChatImageCodec.getCachedImageBitmap(photoBase64)
      assertNotNull(cachedAfter)

      photoFile.delete()
    }
  }

  @Test
  fun `ludoGameState jsonRoundTripPreservesSlotsTokensAndRankings`() {
    val initial = com.example.ui.components.LudoGameEngine.createInitialGroupLobby("u1", "Rahim")
    val joined = com.example.ui.components.LudoGameEngine.joinLobbySlot(
      initial,
      com.example.ui.components.LudoColor.YELLOW,
      "u2",
      "Karim",
    )!!
    val started = com.example.ui.components.LudoGameEngine.startGroupMatch(joined, "u1")!!
    val rolled = com.example.ui.components.LudoGameEngine.applyRoll(started, "u1", 6)!!
    val moved = com.example.ui.components.LudoGameEngine.applyMove(rolled, "u1", 0)!!

    val json = moved.toJson()
    val decoded = com.example.ui.components.LudoGameState.fromJson(json)
    assertNotNull(decoded)
    assertEquals(moved.mode, decoded!!.mode)
    assertEquals(moved.phase, decoded.phase)
    assertEquals(moved.turnColor, decoded.turnColor)
    assertEquals(moved.diceValue, decoded.diceValue)
    assertEquals(listOf(0, -1, -1, -1), decoded.slot(com.example.ui.components.LudoColor.RED).tokens)
    assertEquals("Karim", decoded.slot(com.example.ui.components.LudoColor.YELLOW).name)
  }
}
