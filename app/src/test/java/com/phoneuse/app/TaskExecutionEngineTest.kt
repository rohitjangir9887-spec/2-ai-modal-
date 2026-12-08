package com.phoneuse.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.DriverManager

class TaskExecutionEngineTest {
    @Test
    fun queueEnforcesSingleActiveExecutorAndFifoOrder() {
        val q = TaskQueueManager()
        val first = q.enqueueOrAcquire(1L, "First task")
        assertTrue(first is TaskQueueManager.EnqueueResult.StartedImmediately)
        assertEquals("First task", q.activeTask.value?.prompt)

        val second = q.enqueueOrAcquire(1L, "Second task")
        val third = q.enqueueOrAcquire(2L, "Third task")
        assertTrue(second is TaskQueueManager.EnqueueResult.Queued)
        assertTrue(third is TaskQueueManager.EnqueueResult.Queued)
        assertEquals(2, q.queuedTasks.value.size)

        // Releasing active task pops FIFO ("Second task")
        val next = q.releaseAndPopNext()
        assertEquals("Second task", next?.prompt)
        assertEquals("Second task", q.activeTask.value?.prompt)
        assertEquals(listOf("Third task"), q.queuedTasks.value.map { it.prompt })

        // Cancel remaining queued item
        val thirdId = q.queuedTasks.value.single().id
        assertTrue(q.cancelQueued(thirdId))
        assertTrue(q.queuedTasks.value.isEmpty())
    }

    @Test
    fun pauseAndResumeToggleOnlyWhenTaskIsActive() {
        val q = TaskQueueManager()
        assertFalse(q.togglePaused())
        q.enqueueOrAcquire(1L, "Active")
        assertTrue(q.togglePaused())
        assertTrue(q.paused.value)
        assertFalse(q.togglePaused())
        assertFalse(q.paused.value)
        q.releaseActiveOnly()
        assertNull(q.activeTask.value)
    }

    @Test
    fun checkpointStoreScrubsSecretsAndMarksInterruptedOnRestart() {
        val store = TaskCheckpointStore(
            backend = InMemoryTaskCheckpointBackend(),
            knownSecrets = { listOf("nvapi-secret-998877") },
        )
        store.save(
            TaskCheckpoint(
                taskId = "t1",
                conversationId = 10L,
                prompt = "Use Bearer nvapi-secret-998877 to check settings",
                status = TaskRunStatus.RUNNING,
                stepCount = 3,
                lastError = "password=hunter2 failed",
            ),
        )
        val saved = store.get("t1")
        assertNotNull(saved)
        assertFalse(saved!!.prompt.contains("nvapi-secret-998877"))
        assertFalse(saved.lastError!!.contains("hunter2"))

        val restartedAt = saved.updatedAtMs + 1
        store.save(saved.copy(taskId = "new", updatedAtMs = restartedAt))
        val changed = store.markActiveInterrupted(nowMs = restartedAt, reason = "App stopped")
        assertEquals(1, changed)
        assertEquals(TaskRunStatus.INTERRUPTED, store.get("t1")?.status)
        assertEquals(TaskRunStatus.RUNNING, store.get("new")?.status)
    }

    @Test
    fun taskExecutionLogRedactsSensitiveTokensAndRespectsCapacity() {
        val log = TaskExecutionLog(capacity = 3)
        log.append("t1", "Bearer nvapi-xyz1234567890")
        log.append("t1", "otp=654321")
        log.append("t1", "Step 3 completed")
        log.append("t1", "Step 4 completed")
        val entries = log.entries.value
        assertEquals(3, entries.size)
        assertFalse(entries.any { it.message.contains("nvapi-xyz") || it.message.contains("654321") })
        assertEquals("Step 4 completed", entries.last().message)
    }

    @Test
    fun checkpointUpdateKeepsOriginalMessageAndCreationTime() {
        val store = TaskCheckpointStore()
        store.save(TaskCheckpoint("task", 1L, "Check battery", TaskRunStatus.RUNNING, userMessageId = 7L, createdAtMs = 100L))
        store.save(TaskCheckpoint("task", 1L, "Check battery", TaskRunStatus.FAILED, createdAtMs = 200L))
        assertEquals(7L, store.get("task")?.userMessageId)
        assertEquals(100L, store.get("task")?.createdAtMs)
        assertEquals(TaskRunStatus.FAILED, store.get("task")?.status)
    }

    @Test
    fun inMemoryProgressCannotReopenCompletedCheckpoint() {
        val store = TaskCheckpointStore()
        val complete = TaskCheckpoint("task", 1L, "Check battery", TaskRunStatus.COMPLETED, stepCount = 3)
        store.save(complete)
        store.save(complete.copy(status = TaskRunStatus.PAUSED, stepCount = 1))
        assertEquals(complete, store.get("task"))
        assertEquals(listOf(complete), store.recent.value)
    }

    @Test
    fun sqliteProgressCannotReopenCompletedCheckpoint() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            connection.createStatement().use { statement ->
                SqliteTaskCheckpointBackend.CREATE_SQL.forEach { statement.execute(it) }
            }
            connection.prepareStatement(SqliteTaskCheckpointBackend.UPSERT_SQL).use { statement ->
                for (status in listOf("COMPLETED", "PAUSED", "RUNNING")) {
                    val params = listOf("task", 1L, "Check battery", status, 0, "", "", "", null, 1L, 2L, null)
                    params.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
                    statement.executeUpdate()
                }
            }
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT status FROM task_checkpoints WHERE task_id='task'").use { row ->
                    assertTrue(row.next())
                    assertEquals("COMPLETED", row.getString("status"))
                }
            }
        }
    }

    @Test
    fun sqliteMigrationPreservesVersionOneRows() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            connection.createStatement().use { statement ->
                val oldSchema = SqliteTaskCheckpointBackend.CREATE_SQL.first().removeSuffix(", user_message_id INTEGER)") + ")"
                statement.execute(oldSchema)
                statement.execute("INSERT INTO task_checkpoints(task_id, conversation_id, prompt, status, created_at, updated_at) VALUES('task', 1, 'Check battery', 'INTERRUPTED', 1, 2)")
                statement.execute(SqliteTaskCheckpointBackend.ADD_MESSAGE_ID_SQL)
                statement.executeQuery("SELECT status, user_message_id FROM task_checkpoints WHERE task_id='task'").use { row ->
                    assertTrue(row.next())
                    assertEquals("INTERRUPTED", row.getString("status"))
                    assertNull(row.getObject("user_message_id"))
                }
            }
        }
    }

    @Test
    fun sqliteCheckpointSchemaCreatesAndUpsertsCleanly() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { st ->
                SqliteTaskCheckpointBackend.CREATE_SQL.forEach { st.execute(it) }
                st.execute(
                    "INSERT INTO task_checkpoints(task_id, conversation_id, prompt, status, step_count, created_at, updated_at) " +
                        "VALUES('row1', 1, 'Open calendar', 'RUNNING', 2, 100, 200)",
                )
            }
            conn.createStatement().use { st ->
                st.executeQuery("SELECT status, step_count FROM task_checkpoints WHERE task_id='row1'").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("RUNNING", rs.getString(1))
                    assertEquals(2, rs.getInt(2))
                }
            }
        }
    }
}
