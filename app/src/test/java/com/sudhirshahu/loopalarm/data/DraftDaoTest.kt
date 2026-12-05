package com.sudhirshahu.loopalarm.data

import android.app.Application
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** A draft is a half-finished reminder: it must show under Drafts only, and never reach the list, the scheduler or a group switch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class DraftDaoTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()

    @Test
    fun draftsStayApartFromReminders() {
        context.deleteDatabase("draft-test.db")
        val db = AppDatabase.create(context, "draft-test.db")
        try {
            val dao = db.alarmDao()
            runBlocking {
                val real = dao.upsert(Alarm(name = "Real", groupName = "G", enabled = false))
                val draft = dao.upsert(Alarm(name = "Half done", groupName = "G", enabled = false, draft = true))

                assertEquals("the scheduler and cleanup see only reminders", listOf("Real"), dao.getAll().map { it.name })
                assertEquals("the list shows only reminders", listOf("Real"), dao.observeAll().first().map { it.name })
                assertEquals(listOf("Half done"), dao.getDrafts().map { it.name })
                assertEquals(listOf("Half done"), dao.observeDrafts().first().map { it.name })

                dao.setGroupEnabled("G", true)
                assertEquals("a group switch turns the reminder on", true, dao.get(real)!!.enabled)
                assertEquals("but never a draft", false, dao.get(draft)!!.enabled)

                // Saving a draft for real: same row, now a reminder.
                dao.upsert(dao.get(draft)!!.copy(draft = false))
                assertEquals(listOf("Real", "Half done"), dao.getAll().map { it.name }.sortedByDescending { it == "Real" })
                assertEquals(emptyList<Alarm>(), dao.getDrafts())

                // Deleting a draft removes it.
                val second = dao.upsert(Alarm(name = "Another", draft = true))
                dao.delete(dao.get(second)!!)
                assertEquals(emptyList<Alarm>(), dao.getDrafts())
            }
        } finally {
            db.close()
        }
    }
}
