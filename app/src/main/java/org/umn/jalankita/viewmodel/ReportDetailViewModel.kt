package org.umn.jalankita.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.umn.jalankita.data.media.PhotoStorage
import org.umn.jalankita.data.repository.ReportRepository
import org.umn.jalankita.model.Report
import org.umn.jalankita.model.ReporterProfile
import org.umn.jalankita.model.SyncStatus
import org.umn.jalankita.util.ConnectivityMonitor

data class ReportDetailUiState(
    val report: Report? = null,
    val reporter: ReporterProfile? = null,
    val isOnline: Boolean = true,
    val isLoading: Boolean = true,
    /** False while no server is configured: reports then stay on this device. */
    val canSync: Boolean = false,
    /** Reports from other accounts on this phone are readable, not editable. */
    val isOwn: Boolean = false,
) {
    /** Mine, and not on the server or on its way there. */
    val canDelete: Boolean
        get() = isOwn && report != null && report.syncStatus != SyncStatus.SYNCED &&
            report.syncStatus != SyncStatus.SYNCING

    /** Offering a retry only makes sense when it could actually do something. */
    val canRetrySync: Boolean get() = canDelete && canSync && isOnline
}

class ReportDetailViewModel(
    private val reportRepository: ReportRepository,
    private val photoStorage: PhotoStorage,
    private val reportId: String,
    networkMonitor: ConnectivityMonitor,
    currentUserId: String?,
    canSync: Boolean,
) : ViewModel() {

    private val report = reportRepository.observeReport(reportId)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val reporter = report
        .map { it?.userId }
        .distinctUntilChanged()
        .flatMapLatest { userId ->
            if (userId == null) flowOf(null) else reportRepository.observeReporter(userId)
        }

    val uiState: StateFlow<ReportDetailUiState> = combine(
        report,
        reporter,
        networkMonitor.isOnline,
    ) { report, reporter, isOnline ->
        ReportDetailUiState(
            report = report,
            reporter = reporter,
            isOnline = isOnline,
            isLoading = false,
            canSync = canSync,
            isOwn = report != null && report.userId == currentUserId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReportDetailUiState(),
    )

    fun retrySync() {
        viewModelScope.launch { reportRepository.retrySync(reportId) }
    }

    /** [onDeleted] only runs when the report was really removed. */
    fun delete(onDeleted: () -> Unit) {
        val report = uiState.value.takeIf { it.canDelete }?.report ?: return
        viewModelScope.launch {
            if (reportRepository.deleteUnsentReport(report)) {
                photoStorage.delete(report.photoPath)
                onDeleted()
            }
        }
    }
}
