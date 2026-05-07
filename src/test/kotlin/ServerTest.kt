package com.splitEz

import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class ServerTest {

    @Test
    fun `test root endpoint`() = testApplication {
        environment {
            config = MapApplicationConfig("database.enabled" to "false")
        }
        application {
            module()
        }
        assertEquals(HttpStatusCode.OK, client.get("/").status)
    }
}
