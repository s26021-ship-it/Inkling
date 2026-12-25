package com.project.inkling.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.ui.bookshelf.detail.SavedQuoteIds
import com.project.inkling.ui.quote.save.QuoteSaveArgs
import com.project.inkling.ui.share.ShareImageExporter
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify

class AppModulesTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun everyModuleTheAppStarts_hasEveryConstructorDependency() {
        module { includes(appModules) }.verify(
            // Context는 Application이 넣고, 나머지는 화면에서 만들 때 들어온다.
            extraTypes = listOf(
                Context::class,
                DataStore::class,
                String::class,
                Boolean::class,
                SavedStateHandle::class,
                ShareImageExporter::class,
                QuoteSaveArgs::class,
                SavedQuoteIds::class,
            ),
        )
    }
}
