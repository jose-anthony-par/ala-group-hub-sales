package org.flexidev.alasales.di

import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import org.flexidev.alasales.data.local.AlaSalesRepository
import org.flexidev.alasales.data.remote.AlaSalesApi
import org.flexidev.alasales.data.sync.SyncManager
import org.flexidev.alasales.screens.AuthViewModel
import org.flexidev.alasales.screens.CustomerViewModel
import org.flexidev.alasales.screens.CatalogueViewModel
import org.flexidev.alasales.screens.FollowUpViewModel
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

val dataModule = module {
    single {
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            encodeDefaults = true
            prettyPrint = true
            isLenient = true
        }
    }
    single {
        HttpClient {
            install(ContentNegotiation) {
                json(get())
            }
        }
    }
    single { AlaSalesApi(httpClient = get()) }
    single { AlaSalesRepository(api = get()) }
    single { SyncManager(api = get(), repository = get()) }
}

val screenModelsModule = module {
    factoryOf(::AuthViewModel)
    factoryOf(::CustomerViewModel)
    factoryOf(::CatalogueViewModel)
    factoryOf(::FollowUpViewModel)
}

fun initKoin() = initKoin {}

fun initKoin(appDeclaration: KoinAppDeclaration) {
    startKoin {
        appDeclaration()
        modules(dataModule, screenModelsModule)
    }
}
