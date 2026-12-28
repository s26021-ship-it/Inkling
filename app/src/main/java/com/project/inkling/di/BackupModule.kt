package com.project.inkling.di

import com.project.inkling.data.backup.BackupRecords
import com.project.inkling.data.backup.BackupRepository
import com.project.inkling.data.backup.DeviceBackupRepository
import com.project.inkling.ui.settings.BackupViewModel
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val backupModule = module {
    singleOf(::BackupRecords)
    singleOf(::DeviceBackupRepository) { bind<BackupRepository>() }
    viewModelOf(::BackupViewModel)
}
