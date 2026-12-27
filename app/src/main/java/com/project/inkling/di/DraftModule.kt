package com.project.inkling.di

import com.project.inkling.data.draft.DraftDatabase
import com.project.inkling.data.draft.DraftStore
import com.project.inkling.data.draft.RoomDraftStore
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import org.koin.dsl.onClose

val draftModule = module {
    single { DraftDatabase.create(androidContext()) } onClose { it?.close() }
    single<DraftStore> { RoomDraftStore(get<DraftDatabase>().draftDao(), get(), get()) }
}
