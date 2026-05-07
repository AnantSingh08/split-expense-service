package com.splitEz.service

import com.splitEz.models.CreatedGroup
import com.splitEz.models.Group
import com.splitEz.models.GroupMember
import com.splitEz.models.MemberStatus
import com.splitEz.repository.GroupMemberInsert
import com.splitEz.repository.GroupReadRepository
import com.splitEz.repository.GroupRepository
import java.util.UUID

class GroupServiceImpl(
    private val groupRepository: GroupRepository,
    private val groupReadRepository: GroupReadRepository,
    private val userLookup: UserLookupPort,
) : GroupService {

    override suspend fun createGroup(
        creatorId: UUID,
        creatorEmail: String,
        name: String,
        memberEmails: List<String>,
    ): CreatedGroup {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "name must not be blank" }
        require(trimmedName.length <= 255) { "name is too long" }

        val normalizedCreatorEmail = creatorEmail.trim().lowercase()
        require(normalizedCreatorEmail.isNotEmpty()) { "creator email must not be blank" }
        require(emailPattern.matches(normalizedCreatorEmail)) { "invalid creator email" }

        val normalizedEmails =
            normalizeEmails(memberEmails).filter { it != normalizedCreatorEmail }
        for (email in normalizedEmails) {
            require(emailPattern.matches(email)) { "invalid email: $email" }
        }

        val rows = mutableListOf<GroupMemberInsert>()
        // TODO: Optional requestId from routes → createGroup → here for correlated user-service logs on member lookups
        for (email in normalizedEmails) {
            val userId = userLookup.findUserIdByEmail(email)
            if (userId != null) {
                rows += GroupMemberInsert(email = email, userId = userId, status = MemberStatus.ACTIVE)
            } else {
                rows += GroupMemberInsert(email = email, userId = null, status = MemberStatus.INVITED)
            }
        }

        if (!rows.any { it.userId == creatorId }) {
            rows.add(
                0,
                GroupMemberInsert(
                    email = normalizedCreatorEmail,
                    userId = creatorId,
                    status = MemberStatus.ACTIVE,
                ),
            )
        }

        val groupId =
            groupRepository.insertGroupWithMembers(
                name = trimmedName,
                createdBy = creatorId,
                members = rows,
            )

        return CreatedGroup(
            group =
                Group(
                    id = groupId,
                    name = trimmedName,
                    createdBy = creatorId,
                ),
            members =
                rows.map { m ->
                    GroupMember(
                        email = m.email,
                        userId = m.userId,
                        status = m.status,
                    )
                },
        )
    }

    override suspend fun getGroupsForUser(userId: UUID): List<CreatedGroup> =
        groupReadRepository.getGroupsForUser(userId)

    private companion object {
        private val emailPattern = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$".toRegex(RegexOption.IGNORE_CASE)

        private fun normalizeEmails(raw: List<String>): List<String> =
            raw.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
    }
}
