package ru.otklik.server.mail

import ru.otklik.server.common.DomainException
import ru.otklik.server.common.ErrorKind
import ru.otklik.server.mail.service.AddressedRecipients
import ru.otklik.server.mail.service.Folder
import ru.otklik.server.mail.service.FolderRules
import ru.otklik.server.mail.service.KnownMailbox
import ru.otklik.server.mail.service.MailingList
import ru.otklik.server.mail.service.RecipientResolver
import ru.otklik.server.mail.service.RecipientType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RecipientResolverTest {
    private val sender = 1L
    private val mailboxes = listOf(
        KnownMailbox(1, "me@otklik.local", active = true),
        KnownMailbox(2, "anna@otklik.local", active = true),
        KnownMailbox(3, "boris@otklik.local", active = true),
        KnownMailbox(4, "blocked@otklik.local", active = false),
    ).associateBy { it.email }
    private val devList = MailingList(10, "dev@otklik.local", "Разработка", memberIds = setOf(1, 2, 3, 4))
    private val lists = mapOf(devList.address to devList)
    private val activeUsers = setOf(1L, 2L, 3L)

    private fun resolve(
        to: List<String> = emptyList(),
        cc: List<String> = emptyList(),
        bcc: List<String> = emptyList(),
    ) = RecipientResolver.resolve(AddressedRecipients(to, cc, bcc), sender, mailboxes, lists, activeUsers)

    @Test
    fun `mailing list expands to active members except sender`() {
        val recipients = resolve(to = listOf("dev@otklik.local"))
        assertEquals(setOf(2L, 3L), recipients.map { it.userId }.toSet())
        assertTrue(recipients.all { it.type == RecipientType.TO && it.viaListId == 10L })
    }

    @Test
    fun `person addressed twice gets one copy with most visible type`() {
        val recipients = resolve(to = listOf("anna@otklik.local"), bcc = listOf("dev@otklik.local"))
        val anna = recipients.single { it.userId == 2L }
        assertEquals(RecipientType.TO, anna.type)
        assertEquals(null, anna.viaListId)
        assertEquals(RecipientType.BCC, recipients.single { it.userId == 3L }.type)
    }

    @Test
    fun `addresses are case insensitive`() {
        assertEquals(listOf(2L), resolve(to = listOf("  Anna@Otklik.Local ")).map { it.userId })
    }

    @Test
    fun `unknown and blocked addresses are reported per field`() {
        val error = assertFailsWith<DomainException> {
            resolve(to = listOf("anna@otklik.local", "ghost@otklik.local"), cc = listOf("blocked@otklik.local"))
        }
        assertEquals(ErrorKind.VALIDATION, error.kind)
        assertEquals(listOf("to[1]", "cc[0]"), error.details.map { it.field })
    }

    @Test
    fun `message only to yourself has no recipients`() {
        val error = assertFailsWith<DomainException> { resolve(to = listOf("me@otklik.local")) }
        assertEquals("to", error.details.single().field)
    }
}

class FolderRulesTest {
    @Test
    fun `received message cannot go to sent and own message cannot go to inbox`() {
        assertTrue(FolderRules.canMove(isOutgoing = false, Folder.INBOX))
        assertTrue(!FolderRules.canMove(isOutgoing = false, Folder.SENT))
        assertTrue(FolderRules.canMove(isOutgoing = true, Folder.SENT))
        assertTrue(!FolderRules.canMove(isOutgoing = true, Folder.INBOX))
        Folder.entries.filter { it == Folder.ARCHIVE || it == Folder.TRASH }.forEach {
            assertTrue(FolderRules.canMove(isOutgoing = true, it))
            assertTrue(FolderRules.canMove(isOutgoing = false, it))
        }
    }
}
