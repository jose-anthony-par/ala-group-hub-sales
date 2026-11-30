package org.flexidev.alasales

import org.flexidev.alasales.data.local.AlaSalesRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class KoinDependencies : KoinComponent {
    val salesRepository: AlaSalesRepository by inject()
}
