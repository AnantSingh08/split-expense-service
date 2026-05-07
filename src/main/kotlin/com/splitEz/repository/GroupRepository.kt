package com.splitEz.repository

import com.splitEz.db.dbSuspendTransaction
import com.splitEz.db.tables.GroupMemberStatus
import com.splitEz.db.tables.GroupMembers
import com.splitEz.db.tables.Groups
import com.splitEz.models.MemberStatus
import org.jetbrains.exposed.dao.id.EntityID
import org.jetbrains.exposed.sql.insert
import java.util.UUID

data class GroupMemberInsert(
    val email: String,
    val userId: UUID?,
    val status: MemberStatus,
)

interface GroupRepository {
    suspend fun insertGroupWithMembers(
        name: String,
        createdBy: UUID,
        members: List<GroupMemberInsert>,
    ): UUID
}

class GroupRepositoryImpl : GroupRepository {
    override suspend fun insertGroupWithMembers(
        name: String,
        createdBy: UUID,
        members: List<GroupMemberInsert>,
    ): UUID =
        dbSuspendTransaction {
            val groupId = UUID.randomUUID()
            Groups.insert {
                it[Groups.id] = EntityID(groupId, Groups)
                it[Groups.name] = name
                it[Groups.createdBy] = createdBy
            }
            for (m in members) {
                GroupMembers.insert {
                    it[GroupMembers.id] = EntityID(UUID.randomUUID(), GroupMembers)
                    it[GroupMembers.groupId] = EntityID(groupId, Groups)
                    it[GroupMembers.userId] = m.userId
                    it[GroupMembers.email] = m.email
                    it[GroupMembers.status] = m.status.toPersistence()
                }
            }
            groupId
        }
}

private fun MemberStatus.toPersistence(): GroupMemberStatus =
    when (this) {
        MemberStatus.ACTIVE -> GroupMemberStatus.ACTIVE
        MemberStatus.INVITED -> GroupMemberStatus.INVITED
    }
