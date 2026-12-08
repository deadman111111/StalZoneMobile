package ru.stalzone.server

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import ru.stalzone.server.auth.DeviceRegistrationDto
import ru.stalzone.server.catalog.CatalogVersionInfo
import ru.stalzone.server.clans.ClanSyncInfo
import ru.stalzone.server.exbo.ExboClan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Сквозные тесты маршрутов API: запускают настоящий сервер Ktor на случайном порту
 * со всеми плагинами (авторизация, лимиты, единый формат ошибок) на фейковых хранилищах.
 * Сеть и PostgreSQL не используются.
 */
class ApiRoutesTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun TestDependencies.deviceToken(): String = runBlocking {
        authService.registerDevice(
            DeviceRegistrationDto("11111111-2222-3333-4444-555555555555", "1.0.0"),
        ).token
    }

    private suspend fun HttpResponse.errorField(name: String) =
        json.parseToJsonElement(bodyAsText()).jsonObject.getValue(name).jsonPrimitive.content

    @Test
    fun `GET health возвращает UP, когда справочник и токен EXBO на месте`() = testApplication {
        val deps = TestDependencies().apply {
            runBlocking { exboTokenService.tokenForApp() } // как фоновая задача при старте: токен EXBO получен
            catalog.version = CatalogVersionInfo("v1", 1, 10L, "sha", fixedNow())
        }
        application { module(deps.build()) }

        val response = client.get("/api/v1/health")
        assertEquals(HttpStatusCode.OK, response.status)
        val body = json.parseToJsonElement(response.bodyAsText()).jsonObject
        assertEquals("UP", body.getValue("status").jsonPrimitive.content)
        assertEquals("UP", body.getValue("upstream").jsonPrimitive.content)
        assertEquals("v1", body.getValue("catalogVersion").jsonPrimitive.content)
    }

    @Test
    fun `GET health сообщает DEGRADED без токена EXBO`() = testApplication {
        val deps = TestDependencies(config = testConfig(demoToken = "")).apply {
            catalog.version = CatalogVersionInfo("v1", 1, 10L, "sha", fixedNow())
        }
        application { module(deps.build()) }

        val body = json.parseToJsonElement(client.get("/api/v1/health").bodyAsText()).jsonObject
        assertEquals("DEGRADED", body.getValue("status").jsonPrimitive.content)
        assertEquals("DOWN", body.getValue("upstream").jsonPrimitive.content)
    }

    @Test
    fun `неизвестный адрес возвращает 404 ROUTE_NOT_FOUND в едином формате`() = testApplication {
        application { module(TestDependencies().build()) }

        val response = client.get("/api/v1/no-such-route")
        assertEquals(HttpStatusCode.NotFound, response.status)
        assertEquals("ROUTE_NOT_FOUND", response.errorField("code"))
        assertTrue(response.errorField("requestId").isNotBlank(), "requestId обязателен в ошибке")
        assertTrue(response.errorField("timestamp").isNotBlank(), "timestamp обязателен в ошибке")
    }

    @Test
    fun `GET catalog без токена отклоняется с 401 UNAUTHORIZED`() = testApplication {
        application { module(TestDependencies().build()) }

        val response = client.get("/api/v1/catalog")
        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals("UNAUTHORIZED", response.errorField("code"))
        assertEquals(401, json.parseToJsonElement(response.bodyAsText()).jsonObject.getValue("status").jsonPrimitive.int)
    }

    @Test
    fun `POST auth device отклоняет не-UUID installId с описанием поля`() = testApplication {
        application { module(TestDependencies().build()) }

        val response = client.post("/api/v1/auth/device") {
            contentType(ContentType.Application.Json)
            setBody("""{"installId":"oops","appVersion":"1.0.0"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        val body = json.parseToJsonElement(response.bodyAsText()).jsonObject
        assertEquals("VALIDATION_ERROR", body.getValue("code").jsonPrimitive.content)
        val field = body.getValue("details").jsonArray.single().jsonObject
        assertEquals("installId", field.getValue("field").jsonPrimitive.content)
    }

    @Test
    fun `POST auth device отклоняет платформу ios`() = testApplication {
        application { module(TestDependencies().build()) }

        val response = client.post("/api/v1/auth/device") {
            contentType(ContentType.Application.Json)
            setBody("""{"installId":"11111111-2222-3333-4444-555555555555","appVersion":"1.0.0","platform":"ios"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals("VALIDATION_ERROR", response.errorField("code"))
    }

    @Test
    fun `регистрация устройства возвращает 201, затем выдаётся демо-токен EXBO`() = testApplication {
        application { module(TestDependencies().build()) }

        val register = client.post("/api/v1/auth/device") {
            contentType(ContentType.Application.Json)
            setBody("""{"installId":"11111111-2222-3333-4444-555555555555","appVersion":"1.0.0"}""")
        }
        assertEquals(HttpStatusCode.Created, register.status)
        val token = json.parseToJsonElement(register.bodyAsText())
            .jsonObject.getValue("token").jsonPrimitive.content
        assertTrue(token.startsWith("dvc_"))

        val exbo = client.get("/api/v1/auth/exbo-token") { bearerAuth(token) }
        assertEquals(HttpStatusCode.OK, exbo.status)
        val body = json.parseToJsonElement(exbo.bodyAsText()).jsonObject
        assertEquals("demo-exbo-token", body.getValue("accessToken").jsonPrimitive.content)
        assertEquals(true, body.getValue("demo").jsonPrimitive.boolean)
    }

    @Test
    fun `GET auth exbo-token без токена отклоняется с 401`() = testApplication {
        application { module(TestDependencies().build()) }

        val response = client.get("/api/v1/auth/exbo-token")
        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals("UNAUTHORIZED", response.errorField("code"))
    }

    @Test
    fun `поиск кланов отклоняет неизвестный регион`() = testApplication {
        val deps = TestDependencies()
        application { module(deps.build()) }

        val response = client.get("/api/v1/regions/XX/clans?query=тест") { bearerAuth(deps.deviceToken()) }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals("VALIDATION_ERROR", response.errorField("code"))
    }

    @Test
    fun `поиск кланов отклоняет слишком короткий запрос`() = testApplication {
        val deps = TestDependencies()
        application { module(deps.build()) }

        val response = client.get("/api/v1/regions/ru/clans?query=а") { bearerAuth(deps.deviceToken()) }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals("VALIDATION_ERROR", response.errorField("code"))
    }

    @Test
    fun `поиск кланов без загруженного списка возвращает 503 UPSTREAM_UNAVAILABLE с Retry-After`() = testApplication {
        val deps = TestDependencies()
        application { module(deps.build()) }

        val response = client.get("/api/v1/regions/ru/clans?query=альфа") { bearerAuth(deps.deviceToken()) }
        assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
        val body = json.parseToJsonElement(response.bodyAsText()).jsonObject
        assertEquals("UPSTREAM_UNAVAILABLE", body.getValue("code").jsonPrimitive.content)
        assertEquals(60, body.getValue("retryAfterSeconds").jsonPrimitive.long)
        assertEquals("60", response.headers[HttpHeaders.RetryAfter])
    }

    @Test
    fun `поиск кланов находит клан по части названия и возвращает meta`() = testApplication {
        val deps = TestDependencies().apply {
            clans.sync = ClanSyncInfo("RU", fixedNow(), 2, "OK")
            clans.clans = listOf(
                ExboClan(id = "c1", name = "Альфа", tag = "ALF", level = 5, memberCount = 20),
                ExboClan(id = "c2", name = "Омега", tag = "OMG", level = 3, memberCount = 10),
            )
        }
        application { module(deps.build()) }

        val response = client.get("/api/v1/regions/ru/clans?query=альф") { bearerAuth(deps.deviceToken()) }
        assertEquals(HttpStatusCode.OK, response.status)
        val body = json.parseToJsonElement(response.bodyAsText()).jsonObject
        val data = body.getValue("data").jsonObject
        assertEquals(1, data.getValue("total").jsonPrimitive.long)
        val item = data.getValue("items").jsonArray.single().jsonObject
        assertEquals("Альфа", item.getValue("name").jsonPrimitive.content)
        assertEquals("ALF", item.getValue("tag").jsonPrimitive.content)
        assertTrue(body.getValue("meta").jsonObject.getValue("fromCache").jsonPrimitive.boolean)
    }

    @Test
    fun `иконка предмета без токена отклоняет неверный itemId с 400`() = testApplication {
        application { module(TestDependencies().build()) }

        val response = client.get("/api/v1/catalog/icons/INVALID.PNG")
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals("VALIDATION_ERROR", response.errorField("code"))
    }

    @Test
    fun `иконка предмета без токена возвращает 404, если предмета нет в справочнике`() = testApplication {
        application { module(TestDependencies().build()) }

        val response = client.get("/api/v1/catalog/icons/abc123.png")
        assertEquals(HttpStatusCode.NotFound, response.status)
        assertEquals("ITEM_NOT_FOUND", response.errorField("code"))
    }

    @Test
    fun `справочник отдаёт ETag и отвечает 304 на If-None-Match`() = testApplication {
        val deps = TestDependencies().apply {
            catalog.version = CatalogVersionInfo("v1", 0, 2L, "sha", fixedNow())
        }
        application { module(deps.build()) }
        val token = deps.deviceToken()

        val first = client.get("/api/v1/catalog") { bearerAuth(token) }
        assertEquals(HttpStatusCode.OK, first.status)
        val etag = first.headers[HttpHeaders.ETag]
        assertTrue(etag != null && etag.contains("v1"), "ETag содержит версию")

        val second = client.get("/api/v1/catalog") {
            bearerAuth(token)
            header(HttpHeaders.IfNoneMatch, etag!!)
        }
        assertEquals(HttpStatusCode.NotModified, second.status)
    }

    @Test
    fun `журнал ошибок закрыт для токена устройства и открыт для администратора`() = testApplication {
        val deps = TestDependencies()
        application { module(deps.build()) }

        val asDevice = client.get("/api/v1/admin/errors") { bearerAuth(deps.deviceToken()) }
        assertEquals(HttpStatusCode.Forbidden, asDevice.status)
        assertEquals("FORBIDDEN", asDevice.errorField("code"))

        val asAdmin = client.get("/api/v1/admin/errors") { bearerAuth(deps.config.adminToken) }
        assertEquals(HttpStatusCode.OK, asAdmin.status)

        val badFilter = client.get("/api/v1/admin/errors?code=NO_SUCH_CODE") { bearerAuth(deps.config.adminToken) }
        assertEquals(HttpStatusCode.BadRequest, badFilter.status)
        assertEquals("VALIDATION_ERROR", badFilter.errorField("code"))
    }

    @Test
    fun `создание модели без токена администратора возвращает 403`() = testApplication {
        val deps = TestDependencies()
        application { module(deps.build()) }

        val response = client.post("/api/v1/models") { bearerAuth(deps.deviceToken()) }
        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertEquals("FORBIDDEN", response.errorField("code"))
    }

    @Test
    fun `несуществующая модель возвращает 404 MODEL_NOT_FOUND`() = testApplication {
        val deps = TestDependencies()
        application { module(deps.build()) }

        val response = client.get("/api/v1/models/999") { bearerAuth(deps.deviceToken()) }
        assertEquals(HttpStatusCode.NotFound, response.status)
        assertEquals("MODEL_NOT_FOUND", response.errorField("code"))
    }
}
