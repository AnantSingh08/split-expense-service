package com.splitEz.repository

import com.splitEz.db.dbSuspendTransaction
import com.splitEz.db.tables.GroupMemberStatus
import com.splitEz.db.tables.GroupMembers
import com.splitEz.db.tables.Groups
import com.splitEz.models.CreatedGroup
import com.splitEz.models.Group
import com.splitEz.models.GroupMember
import com.splitEz.models.MemberStatus
import org.jetbrains.exposed.dao.id.EntityID
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.selectAll
import java.util.UUID
import org.slf4j.LoggerFactory

interface GroupReadRepository {
    suspend fun groupExists(groupId: UUID): Boolean

    suspend fun userIsMemberOfGroup(groupId: UUID, userId: UUID): Boolean

    /** [userId] matches a row with [GroupMemberStatus.ACTIVE] in [groupId]. */
    suspend fun userIsActiveMemberOfGroup(groupId: UUID, userId: UUID): Boolean

    /** Returns user ids in [userIds] that appear as members of [groupId] (non-null [GroupMembers.userId] rows only). */
    suspend fun memberUserIdsPresentInGroup(groupId: UUID, userIds: Set<UUID>): Set<UUID>

    /**
     * Lowercase-trimmed emails on the group's membership rows (any status, including **INVITED**).
     * Used to allow invited-by-email users as expense participants once their email resolves in the user service.
     */
    suspend fun memberEmailsPresentInGroup(groupId: UUID, emails: Set<String>): Set<String>

    /**
     * Groups where [userId] has an **ACTIVE** row in [GroupMembers], each with **all** members of that group.
     */
    suspend fun getGroupsForUser(userId: UUID): List<CreatedGroup>
}

class GroupReadRepositoryImpl : GroupReadRepository {

    override suspend fun groupExists(groupId: UUID): Boolean =
        dbSuspendTransaction {
            Groups
                .selectAll()
                .where { Groups.id eq EntityID(groupId, Groups) }
                .firstOrNull() != null
        }

    override suspend fun userIsMemberOfGroup(groupId: UUID, userId: UUID): Boolean =
        dbSuspendTransaction {
            GroupMembers
                .selectAll()
                .where {
                    (GroupMembers.groupId eq EntityID(groupId, Groups)) and (GroupMembers.userId eq userId)
                }
                .firstOrNull() != null
        }

    override suspend fun userIsActiveMemberOfGroup(groupId: UUID, userId: UUID): Boolean =
        dbSuspendTransaction {
            GroupMembers
                .selectAll()
                .where {
                    (GroupMembers.groupId eq EntityID(groupId, Groups)) and
                        (GroupMembers.userId eq userId) and
                        (GroupMembers.status eq GroupMemberStatus.ACTIVE)
                }
                .firstOrNull() != null
        }

    override suspend fun memberUserIdsPresentInGroup(groupId: UUID, userIds: Set<UUID>): Set<UUID> {
        if (userIds.isEmpty()) return emptySet()
        return dbSuspendTransaction {
            GroupMembers
                .selectAll()
                .where {
                    (GroupMembers.groupId eq EntityID(groupId, Groups)) and
                        (GroupMembers.userId inList userIds.toList())
                }
                .mapNotNull { it[GroupMembers.userId] }
                .toSet()
        }
    }

    override suspend fun memberEmailsPresentInGroup(groupId: UUID, emails: Set<String>): Set<String> {
        if (emails.isEmpty()) return emptySet()
        val want = emails.map { it.trim().lowercase() }.toSet()
        return dbSuspendTransaction {
            GroupMembers
                .selectAll()
                .where { GroupMembers.groupId eq EntityID(groupId, Groups) }
                .map { it[GroupMembers.email].trim().lowercase() }
                .filter { it in want }
                .toSet()
        }
    }

    override suspend fun getGroupsForUser(userId: UUID): List<CreatedGroup> =
        dbSuspendTransaction {
            log.debug("Fetching groups for userId: {}", userId)

            // Equivalent: JOIN groups ON ... WHERE gm.user_id = userId AND gm.status = 'ACTIVE'
            val memberGroupIds: List<UUID> =
                GroupMembers
                    .selectAll()
                    .where {
                        (GroupMembers.userId eq userId) and (GroupMembers.status eq GroupMemberStatus.ACTIVE)
                    }
                    .map { it[GroupMembers.groupId].value }
                    .distinct()
            if (memberGroupIds.isEmpty()) {
                return@dbSuspendTransaction emptyList()
            }

            val groupIdEntities = memberGroupIds.map { EntityID(it, Groups) }

            val groupsById: Map<UUID, Group> =
                Groups
                    .selectAll()
                    .where { Groups.id inList groupIdEntities }
                    .associate { row ->
                        val gid = row[Groups.id].value
                        gid to
                            Group(
                                id = gid,
                                name = row[Groups.name],
                                createdBy = row[Groups.createdBy],
                            )
                    }

            val membersByGroup = mutableMapOf<UUID, MutableList<GroupMember>>()
            GroupMembers
                .selectAll()
                .where { GroupMembers.groupId inList groupIdEntities }
                .forEach { row ->
                    val gid = row[GroupMembers.groupId].value
                    val member =
                        GroupMember(
                            email = row[GroupMembers.email],
                            userId = row[GroupMembers.userId],
                            status = row[GroupMembers.status].toMemberStatus(),
                        )
                    membersByGroup.getOrPut(gid, ::mutableListOf).add(member)
                }

            val result =
                memberGroupIds
                    .mapNotNull { gid ->
                        groupsById[gid]?.let { g ->
                            CreatedGroup(group = g, members = membersByGroup[gid].orEmpty())
                        }
                    }
                    .sortedBy { it.group.name.lowercase() }

            result.forEach { log.debug("Group returned: {}", it.group.id) }
            result
        }

    private companion object {
        private val log = LoggerFactory.getLogger(GroupReadRepositoryImpl::class.java)
    }
}

private fun GroupMemberStatus.toMemberStatus(): MemberStatus =
    when (this) {
        GroupMemberStatus.ACTIVE -> MemberStatus.ACTIVE
        GroupMemberStatus.INVITED -> MemberStatus.INVITED
    }
