package com.splitEz.routes

import com.splitEz.auth.AuthProvider
import com.splitEz.models.ApiError
import com.splitEz.models.CreateGroupRequest
import com.splitEz.models.toCreateGroupResponse
import com.splitEz.models.toGroupBalancesResponseDto
import com.splitEz.models.toGroupListItemResponse
import com.splitEz.service.BalanceService
import com.splitEz.service.GroupService
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import java.util.UUID

fun Route.groupRoutes(
    groupService: GroupService,
    balanceService: BalanceService?,
    authProvider: AuthProvider,
) {
    route("/groups") {
        get {
            val auth = authProvider.resolve(call)
            val userId = UUID.fromString(auth.userId)
            val groups = groupService.getGroupsForUser(userId)
            call.respond(groups.map { it.toGroupListItemResponse() })
        }
        post {
            val auth = authProvider.resolve(call)
            val creatorId = UUID.fromString(auth.userId)

            val body = call.receive<CreateGroupRequest>()
            val created =
                groupService.createGroup(
                    creatorId = creatorId,
                    creatorEmail = auth.email,
                    name = body.name,
                    memberEmails = body.memberEmails,
                )

            call.respond(HttpStatusCode.Created, created.toCreateGroupResponse())
        }

        if (balanceService != null) {
            route("{groupId}") {
                get("balances") {
                    val groupIdRaw = call.parameters["groupId"]?.trim().orEmpty()
                    if (groupIdRaw.isEmpty()) {
                        call.respond(HttpStatusCode.BadRequest, ApiError("invalid groupId"))
                        return@get
                    }

                    val auth = authProvider.resolve(call)
                    val requesterId = UUID.fromString(auth.userId)
                    val result =
                        try {
                            balanceService.getPairwiseBalancesForGroupFromRequest(requesterId, groupIdRaw)
                        } catch (e: IllegalArgumentException) {
                            call.respond(HttpStatusCode.BadRequest, ApiError(e.message ?: "invalid groupId"))
                            return@get
                        }
                    call.respond(result.toGroupBalancesResponseDto())
                }
            }
        }
    }
}
