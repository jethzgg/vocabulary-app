package com.group10.vocabulary

import android.app.Application
import com.group10.vocabulary.data.AppContainer

class VocabularyApplication : Application() {
    val container by lazy { AppContainer(this) }
}
