package org.flexidev.alasales

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.flexidev.alasales.data.local.AlaSalesRepository
import org.flexidev.alasales.data.remote.AlaSalesApi
import org.flexidev.alasales.data.sync.SyncManager
import org.flexidev.alasales.screens.AuthViewModel
import org.flexidev.alasales.screens.CatalogueViewModel
import org.flexidev.alasales.screens.CustomerViewModel
import org.flexidev.alasales.screens.FollowUpViewModel
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import platform.Foundation.NSData
import platform.posix.memcpy

class KoinDependencies : KoinComponent {
    val salesRepository: AlaSalesRepository by inject()
    val api: AlaSalesApi by inject()
    val syncManager: SyncManager by inject()
    val authViewModel: AuthViewModel by inject()
    val customerViewModel: CustomerViewModel by inject()
    val catalogueViewModel: CatalogueViewModel by inject()
    val followUpViewModel: FollowUpViewModel by inject()
}

fun nsDataToByteArray(data: NSData): ByteArray {
    val length = data.length.toInt()
    if (length == 0) return ByteArray(0)
    return ByteArray(length).apply {
        usePinned { pinned ->
            memcpy(pinned.addressOf(0), data.bytes, data.length)
        }
    }
}
