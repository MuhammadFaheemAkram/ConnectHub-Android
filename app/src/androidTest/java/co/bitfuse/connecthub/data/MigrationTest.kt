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

    private companion object {
        const val DB = "migration-test"
    }
}
