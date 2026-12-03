package ru.stalzone.server.clans

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import ru.stalzone.server.common.PageRequest
import ru.stalzone.server.common.Validators

/** GET /regions/{region}/clans?query= – поиск кланов по части названия. */
fun Route.clanRoutes(clanService: ClanService) {
    get("/regions/{region}/clans") {
        val region = Validators.region(call.parameters["region"])
        val page = PageRequest.from(call.request.queryParameters)
        call.respond(clanService.search(region, call.request.queryParameters["query"], page))
    }
}
