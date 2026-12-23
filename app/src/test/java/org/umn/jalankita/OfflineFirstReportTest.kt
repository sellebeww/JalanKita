package org.umn.jalankita

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.umn.jalankita.data.repository.ReportRepository
import org.umn.jalankita.data.repository.ReportSyncTrigger
import org.umn.jalankita.fake.FakeConnectivityMonitor
import org.umn.jalankita.fake.FakeNotificationDao
import org.umn.jalankita.fake.FakeReportDao
import org.umn.jalankita.fake.RecordingSyncTrigger
import org.umn.jalankita.model.DamageCategory
import org.umn.jalankita.model.ReportStatus
import org.umn.jalankita.model.SyncStatus

/**
 * The non-negotiable behaviour from the spec: Room is written first, offline is a
 * pending state rather than a failure, and retries never duplicate a report.
 */
class OfflineFirstReportTest {

    private val reportId = "11111111-2222-4333-8444-555555555555"
    private val userId = "user-1"

    private fun repository(
        online: Boolean,
        syncSucceeds: Boolean = false,
    ): Triple<ReportRepository, FakeReportDao, RecordingSyncTrigger> {
        val reportDao = FakeReportDao()
        val trigger = RecordingSyncTrigger(syncSucceeds = syncSucceeds)
        val repo = ReportRepository(
            reportDao = reportDao,
            notificationDao = FakeNotificationDao(),
            networkMonitor = FakeConnectivityMonitor(online),
            syncTrigger = trigger,
        )
        return Triple(repo, reportDao, trigger)
    }

    private suspend fun ReportRepository.submitSample(id: String = "11111111-2222-4333-8444-555555555555") =
        submitReport(
            reportId = id,
            userId = "user-1",
            reporterName = "Vassel",
            photoPath = "/files/report_photos/$id.jpg",
            category = DamageCategory.POTHOLE,
            description = "Lubang di depan sekolah",
            latitude = -6.2088,
            longitude = 106.8456,
            streetName = null,
        )

    @Test
    fun `offline submit stores the report locally and keeps it pending`() = runTest {
        val (repo, dao, trigger) = repository(online = false)

        val outcome = repo.submitSample()

        assertFalse("offline submit must not claim it was synced", outcome.synced)
        val stored = dao.getReportById(reportId)
        assertNotNull("the report must exist in Room before any network call", stored)
        assertEquals(SyncStatus.PENDING_SYNC.id, stored!!.syncStatus)
        assertEquals(ReportStatus.PENDING.id, stored.reportStatus)
        // Offline is not a failure: no attempt is made, but the pass is queued.
        assertTrue(trigger.syncNowCalls.isEmpty())
        assertEquals(1, trigger.requestSyncCalls)
    }

    @Test
    fun `online submit attempts an immediate sync`() = runTest {
        val (repo, dao, trigger) = repository(online = true, syncSucceeds = true)

        val outcome = repo.submitSample()

        assertTrue(outcome.synced)
        assertEquals(listOf(reportId), trigger.syncNowCalls)
        assertNotNull(dao.getReportById(reportId))
        // Recovery is scheduled before the immediate send; a later pass is a no-op.
        assertEquals(1, trigger.requestSyncCalls)
    }

    @Test
    fun `cancelled immediate send leaves a stored report with recovery already queued`() = runTest {
        val dao = FakeReportDao()
        val notifications = FakeNotificationDao()
        var queued = false
        val cancellation = CancellationException("Screen closed")
        val trigger = object : ReportSyncTrigger {
            override fun requestSync() { queued = true }
            override suspend fun syncNow(reportId: String): Boolean {
                assertNotNull(dao.getReportById(reportId))
                assertTrue("Recovery must precede the upload", queued)
                throw cancellation
            }
        }
        val repo = ReportRepository(dao, notifications, FakeConnectivityMonitor(true), trigger)

        val result = runCatching { repo.submitSample() }

        assertTrue(result.exceptionOrNull() === cancellation)
        assertEquals(SyncStatus.PENDING_SYNC.id, dao.getReportById(reportId)!!.syncStatus)
        assertTrue(notifications.rows.value.isEmpty())
    }

    @Test
    fun `a failed immediate sync still leaves the report stored and queued`() = runTest {
        val (repo, dao, trigger) = repository(online = true, syncSucceeds = false)

        val outcome = repo.submitSample()

        assertFalse(outcome.synced)
        assertEquals(SyncStatus.PENDING_SYNC.id, dao.getReportById(reportId)!!.syncStatus)
        assertEquals(1, trigger.requestSyncCalls)
    }

    @Test
    fun `resubmitting the same id does not create a duplicate`() = runTest {
        val (repo, dao, _) = repository(online = false)

        repo.submitSample()
        repo.submitSample()

        assertEquals(1, dao.getReportsByUser(userId).size)
    }

    @Test
    fun `unsynced count follows the local rows`() = runTest {
        val (repo, dao, _) = repository(online = false)

        repo.submitSample()
        repo.submitSample(id = "99999999-2222-4333-8444-555555555555")
        assertEquals(2, repo.observeUnsyncedCount(userId).first())

        dao.markSynced(reportId, SyncStatus.SYNCED.id, "https://cdn/a.jpg", System.currentTimeMillis())
        assertEquals(1, repo.observeUnsyncedCount(userId).first())
    }

    @Test
    fun `pending query picks up failed reports so they are retried`() = runTest {
        val (repo, dao, _) = repository(online = false)
        repo.submitSample()

        dao.markSyncFailure(reportId, SyncStatus.FAILED.id, "boom", System.currentTimeMillis())

        val pending = repo.getPendingSyncReports(userId)
        assertEquals(1, pending.size)
        assertEquals(SyncStatus.FAILED, pending.single().syncStatus)
        assertEquals(1, pending.single().syncAttempts)
        // Another account on this phone must not upload it.
        assertTrue(repo.getPendingSyncReports("user-2").isEmpty())
    }

    @Test
    fun `only an unsent report can be deleted, and its notifications go with it`() = runTest {
        val dao = FakeReportDao()
        val notifications = FakeNotificationDao()
        val repo = ReportRepository(dao, notifications, FakeConnectivityMonitor(false), RecordingSyncTrigger())
        repo.submitSample()
        val report = repo.getReport(reportId)!!

        dao.updateSyncStatus(reportId, SyncStatus.SYNCED.id, 1)
        assertFalse(repo.deleteUnsentReport(report))
        assertNotNull(dao.getReportById(reportId))

        dao.updateSyncStatus(reportId, SyncStatus.PENDING_SYNC.id, 2)
        assertTrue(repo.deleteUnsentReport(report))
        assertNull(dao.getReportById(reportId))
        assertTrue(notifications.rows.value.isEmpty())
    }

    @Test
    fun `retry uploads directly instead of waiting for a queued pass`() = runTest {
        val (repo, _, trigger) = repository(online = true, syncSucceeds = false)
        repo.submitSample()

        repo.retrySync(reportId)

        assertEquals(listOf(reportId, reportId), trigger.syncNowCalls)
    }

    @Test
    fun `submitting records an in-app notification worded for the connectivity state`() = runTest {
        val notificationDao = FakeNotificationDao()
        val repo = ReportRepository(
            reportDao = FakeReportDao(),
            notificationDao = notificationDao,
            networkMonitor = FakeConnectivityMonitor(false),
            syncTrigger = RecordingSyncTrigger(),
        )

        repo.submitSample()

        val notification = notificationDao.rows.value.single()
        assertEquals("Laporan tersimpan di perangkat", notification.title)
        assertTrue(notification.message.contains("otomatis"))
        assertFalse(notification.isRead)
    }
}
