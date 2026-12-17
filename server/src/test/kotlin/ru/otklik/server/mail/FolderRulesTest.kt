package ru.otklik.server.mail

import ru.otklik.server.mail.service.Folder
import ru.otklik.server.mail.service.FolderRules
import kotlin.test.Test
import kotlin.test.assertTrue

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
