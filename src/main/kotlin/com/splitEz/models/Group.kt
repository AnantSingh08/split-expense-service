package com.splitEz.models

import java.util.UUID

data class Group(
    val id: UUID,
    val name: String,
    val createdBy: UUID,
)

data class GroupMember(
    val email: String,
    val userId: UUID?,
    val status: MemberStatus,
)

data class CreatedGroup(
    val group: Group,
    val members: List<GroupMember>,
)
