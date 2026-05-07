package com.splitEz.models

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class CreateGroupRequest(
    val name: String,
    @JsonNames("members")
    val memberEmails: List<String> = emptyList(),
)

private fun List<GroupMember>.toGroupMemberDtos(): List<GroupMemberDto> =
    map { m ->
        GroupMemberDto(
            email = m.email,
            userId = m.userId?.toString(),
            status = m.status.name,
        )
    }

fun CreatedGroup.toCreateGroupResponse(): CreateGroupResponse =
    CreateGroupResponse(
        id = group.id.toString(),
        name = group.name,
        createdBy = group.createdBy.toString(),
        members = members.toGroupMemberDtos(),
    )

fun CreatedGroup.toGroupListItemResponse(): GroupListItemResponse =
    GroupListItemResponse(
        id = group.id.toString(),
        name = group.name,
        members = members.toGroupMemberDtos(),
    )

@Serializable
data class CreateGroupResponse(
    val id: String,
    val name: String,
    val createdBy: String,
    val members: List<GroupMemberDto>,
)

@Serializable
data class GroupMemberDto(
    val email: String,
    val userId: String?,
    val status: String,
)

@Serializable
data class GroupListItemResponse(
    val id: String,
    val name: String,
    val members: List<GroupMemberDto>,
)
