package co.bitfuse.connecthub.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import co.bitfuse.connecthub.core.database.ConnectHubDatabase
import co.bitfuse.connecthub.di.DatabaseModule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Step 8A: the 4 -> 5 migration against the REAL exported schemas
 * (app/schemas/.../4.json and 5.json). runMigrationsAndValidate fails if the
 * migrated tables differ from what Room expects for v5 in any column, index
 * or foreign key.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ConnectHubDatabase::class.java,
    )

    @Test
    fun fakeEraCacheIsDroppedAndUserDataKept() {
        helper.createDatabase(DB, 4).apply {
            execSQL(
                "INSERT INTO posts VALUES ('post-001','user-alex','Alex','','bio',1,2,'Fake post',NULL,1000,3,1,0,0,1)",
            )
            execSQL("INSERT INTO recent_searches VALUES ('kotlin', 5000)")
            execSQL("INSERT INTO notifications VALUES ('n1','Like','Maya liked','body',NULL,1000,0)")
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 5, true, DatabaseModule.MIGRATION_4_5)

        db.query("SELECT COUNT(*) FROM posts").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        db.query("SELECT query FROM recent_searches").use { it.moveToFirst(); assertEquals("kotlin", it.getString(0)) }
        db.query("SELECT COUNT(*) FROM notifications").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM feed_items").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
    }

    @Test
    fun fakeChatAndNotificationsAreDroppedPostsKept() {
        helper.createDatabase(DB_6, 5).apply {
            execSQL("INSERT INTO conversations VALUES ('chat-1','user-maya','Maya','','bio',1,2,'hi',1,1000)")
            execSQL("INSERT INTO messages VALUES ('m1','chat-1','user-maya','hi',1000,0)")
            execSQL("INSERT INTO posts VALUES ('p1','u1','Maya','maya',NULL,'A post',NULL,1000,0,0,0,0,0)")
            execSQL("INSERT INTO recent_searches VALUES ('kotlin', 5000)")
            close()
        }

        val db = helper.runMigrationsAndValidate(DB_6, 6, true, DatabaseModule.MIGRATION_5_6)

        db.query("SELECT COUNT(*) FROM conversations").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM messages").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM posts").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM recent_searches").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
    }

    @Test
    fun allTheWayFrom4To6() {
        helper.createDatabase(DB_ALL, 4).close()
        helper.runMigrationsAndValidate(DB_ALL, 6, true, DatabaseModule.MIGRATION_4_5, DatabaseModule.MIGRATION_5_6)
    }

    private companion object {
        const val DB = "migration-test"
        const val DB_6 = "migration-test-6"
        const val DB_ALL = "migration-test-all"
    }
}
