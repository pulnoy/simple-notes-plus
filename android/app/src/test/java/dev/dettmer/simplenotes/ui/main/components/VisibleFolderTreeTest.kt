package dev.dettmer.simplenotes.ui.main.components

import dev.dettmer.simplenotes.models.Folder
import org.junit.Assert.assertEquals
import org.junit.Test

class VisibleFolderTreeTest {
    private val folders = listOf(
        Folder("Parent"),
        Folder("Child", parentName = "Parent"),
        Folder("Grandchild", parentName = "Child"),
        Folder("Other")
    )

    @Test fun branchesStartClosed() {
        assertEquals(listOf("Other", "Parent"), visibleFolderTree(folders, emptySet()).map { it.first.name })
    }

    @Test fun expandingParentRevealsOnlyItsImmediateChildren() {
        assertEquals(
            listOf("Other" to 0, "Parent" to 0, "Child" to 1),
            visibleFolderTree(folders, setOf("Parent")).map { it.first.name to it.second }
        )
    }

    @Test fun expandingNestedBranchRevealsGrandchildren() {
        assertEquals(
            listOf("Other" to 0, "Parent" to 0, "Child" to 1, "Grandchild" to 2),
            visibleFolderTree(folders, setOf("Parent", "Child")).map { it.first.name to it.second }
        )
    }
}
