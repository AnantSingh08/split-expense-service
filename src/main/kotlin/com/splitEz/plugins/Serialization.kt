package com.splitEz.plugins

import com.splitEz.serialization.BigDecimalAsNumberSerializer
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import java.math.BigDecimal
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule

fun Application.configureSerialization() {
    install(ContentNegotiation) {
        json(
            Json {
                serializersModule =
                    SerializersModule {
                        contextual(BigDecimal::class, BigDecimalAsNumberSerializer)
                    }
                ignoreUnknownKeys = true
                isLenient = true
                encodeDefaults = false
            },
        )
    }
}
