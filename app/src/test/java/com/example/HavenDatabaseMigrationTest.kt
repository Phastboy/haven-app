package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.messaging.db.HavenDatabase
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HavenDatabaseMigrationTest {
  @Test fun upgradesOriginalVersionThree() = verifyUpgrade(3, false)
  @Test fun upgradesLegacyVersionThree() = verifyUpgrade(3, true)
  @Test fun upgradesVersionTwoThroughBothMigrations() = verifyUpgrade(2, false)

  @Test fun migratesProvenSenderDespiteSharedConversationOwner() = verifyUpgrade(3, false, "verified-owner")

  private fun verifyUpgrade(oldVersion: Int, hadLocation: Boolean, sender: String = "me") {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val name = "migration-$oldVersion-$hadLocation.db"
    context.deleteDatabase(name)
    try {
      // Create every real table/index, then reconstruct the previously shipped schema.
      val initial = Room.databaseBuilder(context, HavenDatabase::class.java, name)
        .allowMainThreadQueries().build()
      initial.openHelper.writableDatabase.execSQL(
        "INSERT INTO message_outbox (clientMessageId, conversationId, text, createdAt, retryCount, lastAttemptAt, status) VALUES ('pending-id', 'conversation-id', 'Keep my message', 1, 0, 0, 'PENDING')"
      )
      kotlinx.coroutines.runBlocking {
        initial.conversationDao().upsertConversation(com.example.data.messaging.db.ConversationEntity(
          id = "conversation-id", ownerPersonId = "another-account", otherUserId = "peer", displayName = "Peer",
          handle = "peer", avatarUrl = null, lastMessageBody = "", lastMessageAt = "", lastMessageTimestamp = 0, isUnread = false))
        initial.messageDao().insertMessage(com.example.data.messaging.db.MessageEntity(
          clientMessageId = "pending-id", conversationId = "conversation-id", senderPersonId = sender,
          isFromMe = true, text = "Keep my message", timestamp = 1, status = "SENDING"))
      }
      initial.close()
      SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
        db.execSQL("ALTER TABLE messages DROP COLUMN sharedListingPath")
        if (!hadLocation) db.execSQL("ALTER TABLE feed_offers DROP COLUMN location")
        db.execSQL("ALTER TABLE feed_query_cache DROP COLUMN contextJson")
        db.execSQL("ALTER TABLE message_outbox DROP COLUMN ownerPersonId")
        db.version = oldVersion
      }
      val upgraded = Room.databaseBuilder(context, HavenDatabase::class.java, name)
        .addMigrations(HavenDatabase.MIGRATION_2_3, HavenDatabase.MIGRATION_3_4, HavenDatabase.MIGRATION_4_5)
        .allowMainThreadQueries().build()
      try {
        // Opening invokes Room's complete schema validation, not just our ALTER SQL.
        val db = upgraded.openHelper.writableDatabase
        assertEquals(5, db.version)
        db.query("SELECT sharedListingPath FROM messages WHERE clientMessageId = 'pending-id'").use { cursor ->
          assertEquals(true, cursor.moveToFirst())
          assertEquals(true, cursor.isNull(0))
        }
        db.query("SELECT text FROM message_outbox WHERE clientMessageId = 'pending-id'").use { cursor ->
          assertEquals(true, cursor.moveToFirst())
          assertEquals("Keep my message", cursor.getString(0))
        }
        db.query("SELECT ownerPersonId FROM message_outbox WHERE clientMessageId = 'pending-id'").use { cursor ->
          assertEquals(true, cursor.moveToFirst())
          assertEquals(if (sender == "me") null else sender, if (cursor.isNull(0)) null else cursor.getString(0))
        }
        db.query("SELECT location FROM feed_offers LIMIT 1").close()
      } finally {
        upgraded.close()
      }
    } finally {
      context.deleteDatabase(name)
    }
  }
}
