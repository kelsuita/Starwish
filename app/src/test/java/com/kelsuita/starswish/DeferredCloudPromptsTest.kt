package com.kelsuita.starswish

import com.kelsuita.starswish.sync.DeferredCloudPrompts
import com.kelsuita.starswish.sync.WebDavBackup
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeferredCloudPromptsTest {
    private val file = WebDavBackup("a.swenc", 2000, 100, "/dav/a.swenc")
    private val session = DeferredCloudPrompts()

    @Test fun cancelSurvivesRepeatedListingsButNotProcessRestart() {
        session.defer("server/", "a", file)
        repeat(3) { assertTrue(session.contains("server", "a", file.copy(href = "a.swenc"))) }
        assertFalse(DeferredCloudPrompts().contains("server", "a", file))
    }

    @Test fun changedCloudVersionsStillPrompt() {
        session.defer("server", "a", file)
        assertFalse(session.contains("server", "a", file.copy(modified = 3000)))
        assertFalse(session.contains("server", "a", file.copy(length = 200)))
        assertFalse(session.contains("server", "a", file.copy(name = "b.swenc")))
    }

    @Test fun accountsAndServersHaveIndependentDismissals() {
        session.defer("server", "a", file)
        assertFalse(session.contains("server", "b", file))
        assertFalse(session.contains("other", "a", file))
    }
}
