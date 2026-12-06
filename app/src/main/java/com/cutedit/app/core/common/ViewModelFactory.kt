package com.cutedit.app.core.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

/** Creates a ViewModel using the explicit dependencies supplied by the app container. */
inline fun <reified T : ViewModel> viewModelFactory(crossinline create: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = create() as VM
    }
