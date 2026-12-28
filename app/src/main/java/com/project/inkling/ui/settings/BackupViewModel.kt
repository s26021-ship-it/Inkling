package com.project.inkling.ui.settings

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.R
import com.project.inkling.data.backup.BackupCreateResult
import com.project.inkling.data.backup.BackupFile
import com.project.inkling.data.backup.BackupReadResult
import com.project.inkling.data.backup.BackupRepository
import com.project.inkling.data.backup.ImportedCounts
import com.project.inkling.domain.CurrentTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 백업 만들기나 가져오기의 결과. 같은 결과가 잇달아 나와도 새 결과로 보이도록 data class로 두지 않는다.
 *
 * @param hasNewRecords 가져오기로 기록이 늘었는지 여부
 */
class BackupOutcome(
    val message: SettingsMessage,
    val hasNewRecords: Boolean = false,
)

class BackupViewModel(
    private val backupRepository: BackupRepository,
    private val currentTime: CurrentTime,
) : ViewModel() {
    // 창이 없어도 파일을 고르거나 읽고 쓰는 동안에는 true라서 다시 시작하지 못한다.
    private var isBusy = false

    // 파일이 클 수 있어 화면 상태에는 개수만 두고, 끝나거나 취소하면 버린다.
    private var readFile: BackupFile? = null

    private val _dialog = MutableStateFlow<BackupDialog?>(null)
    val dialog: StateFlow<BackupDialog?> = _dialog.asStateFlow()

    private val _outcome = MutableStateFlow<BackupOutcome?>(null)

    // 화면이 없는 동안 끝나도 남아 있다가 한 번만 처리되도록 이벤트 흐름 대신 상태로 둔다.
    val outcome: StateFlow<BackupOutcome?> = _outcome.asStateFlow()

    // 백업할 책이 있으면 안내 창을 띄운다.
    fun requestCreate() {
        if (isBusy) return
        isBusy = true
        viewModelScope.launch {
            when (backupRepository.countBooks()) {
                null -> finish(R.string.backup_create_failed)
                0 -> finish(R.string.backup_no_records)
                else -> _dialog.value = BackupDialog.Create
            }
        }
    }

    // 저장 화면에 넘길 파일 이름을 돌려준다. 연속으로 눌러도 처음 한 번만 준다.
    fun confirmCreate(): String? {
        if (_dialog.value != BackupDialog.Create) return null
        _dialog.value = null
        return "inkling-backup-${currentTime.today()}.json"
    }

    // 저장 화면이 떠 있는 동안 앱이 종료되면 새 ViewModel이 위치만 받으므로 앞 단계를 확인하지 않는다.
    fun saveTo(documentUri: String?) {
        if (documentUri == null) {
            isBusy = false
            return
        }
        isBusy = true
        viewModelScope.launch {
            finish(
                when (backupRepository.createBackup(documentUri)) {
                    BackupCreateResult.CREATED -> R.string.backup_created
                    BackupCreateResult.NO_RECORDS -> R.string.backup_no_records
                    BackupCreateResult.TOO_LARGE -> R.string.backup_records_too_large
                    BackupCreateResult.FAILED -> R.string.backup_create_failed
                },
            )
        }
    }

    // 저장 화면을 열 앱이 없을 때 부른다.
    fun onCreateLaunchFailed() = finish(R.string.backup_create_failed)

    // 파일 고르는 화면을 열어도 되면 true다.
    fun requestImport(): Boolean {
        if (isBusy) return false
        isBusy = true
        return true
    }

    // 고른 파일을 읽어 보고 가져올지 묻는다.
    fun readFrom(documentUri: String?) {
        if (documentUri == null) {
            isBusy = false
            return
        }
        isBusy = true
        viewModelScope.launch {
            when (val readResult = backupRepository.readBackup(documentUri)) {
                is BackupReadResult.Ready -> {
                    readFile = readResult.file
                    _dialog.value = BackupDialog.Import(
                        bookCount = readResult.file.books.size,
                        quoteCount = readResult.file.quotes.size,
                    )
                }

                BackupReadResult.Invalid -> finish(R.string.backup_invalid_file)
                BackupReadResult.NewerVersion -> finish(R.string.backup_newer_version)
                BackupReadResult.TooLarge -> finish(R.string.backup_file_too_large)
                BackupReadResult.Failed -> finish(R.string.backup_read_failed)
            }
        }
    }

    // 파일을 고를 앱이 없을 때 부른다.
    fun onImportLaunchFailed() = finish(R.string.backup_read_failed)

    fun confirmImport() {
        val importDialog = _dialog.value as? BackupDialog.Import ?: return
        val file = readFile ?: return
        if (importDialog.isImporting) return
        _dialog.value = importDialog.copy(isImporting = true)
        viewModelScope.launch { finish(backupRepository.importBackup(file).toOutcome()) }
    }

    fun dismissDialog() {
        val openDialog = _dialog.value ?: return
        if (openDialog is BackupDialog.Import && openDialog.isImporting) return
        close()
    }

    // 결과를 처음 가져간 쪽만 받는다.
    fun consumeOutcome(): BackupOutcome? {
        val finishedOutcome = _outcome.value ?: return null
        return finishedOutcome.takeIf { _outcome.compareAndSet(expect = it, update = null) }
    }

    private fun finish(@StringRes textId: Int) = finish(BackupOutcome(SettingsMessage(textId)))

    private fun finish(finishedOutcome: BackupOutcome) {
        close()
        _outcome.value = finishedOutcome
    }

    private fun close() {
        _dialog.value = null
        readFile = null
        isBusy = false
    }

    private fun ImportedCounts?.toOutcome(): BackupOutcome = when {
        this == null -> BackupOutcome(SettingsMessage(R.string.backup_import_failed))

        books == 0 && quotes == 0 ->
            BackupOutcome(SettingsMessage(R.string.backup_nothing_to_import))

        else -> BackupOutcome(
            message = SettingsMessage(
                R.string.backup_imported,
                listOf(books.toString(), quotes.toString()),
            ),
            hasNewRecords = true,
        )
    }
}
