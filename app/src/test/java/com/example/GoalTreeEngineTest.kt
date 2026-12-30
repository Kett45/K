package com.example

import com.example.data.GoalEntity
import com.example.data.GoalTreeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalTreeEngineTest {

    @Test
    fun treeConnectorLinesTrackHasNextSiblingAndAncestorContinuesExactly() {
        val root = GoalEntity(id = 1, scope = "MONTH", periodKey = "2026-12", text = "Root", sortOrder = 0)
        val childA = GoalEntity(id = 2, scope = "MONTH", periodKey = "2026-12", text = "A", parentGoalId = 1, sortOrder = 1)
        val grandA1 = GoalEntity(id = 3, scope = "MONTH", periodKey = "2026-12", text = "A1", parentGoalId = 2, sortOrder = 2)
        val childB = GoalEntity(id = 4, scope = "MONTH", periodKey = "2026-12", text = "B", parentGoalId = 1, sortOrder = 3)
        val grandB1 = GoalEntity(id = 5, scope = "MONTH", periodKey = "2026-12", text = "B1", parentGoalId = 4, sortOrder = 4)

        val rows = GoalTreeEngine.buildWidgetTree(listOf(root, childA, grandA1, childB, grandB1))
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), rows.map { it.goal.id })

        // Root
        assertEquals(0, rows[0].depth)
        assertTrue(rows[0].ancestorContinues.isEmpty())

        // Child A (has sibling B below it)
        assertEquals(1, rows[1].depth)
        assertTrue(rows[1].hasNextSibling)
        assertEquals(emptyList<Boolean>(), rows[1].ancestorContinues)

        // Grandchild A1 under A (column 0 continues to B)
        assertEquals(2, rows[2].depth)
        assertFalse(rows[2].hasNextSibling)
        assertEquals(listOf(true), rows[2].ancestorContinues)

        // Child B (last sibling under Root)
        assertEquals(1, rows[3].depth)
        assertFalse(rows[3].hasNextSibling)
        assertEquals(emptyList<Boolean>(), rows[3].ancestorContinues)

        // Grandchild B1 under B (column 0 must NOT continue below B!)
        assertEquals(2, rows[4].depth)
        assertFalse(rows[4].hasNextSibling)
        assertEquals(listOf(false), rows[4].ancestorContinues)
    }

    @Test
    fun widgetTreeCountsLinkedCopiesAcrossAllPeriods() {
        val monthGoal = GoalEntity(
            id = 1, scope = "MONTH", periodKey = "2026-12", text = "Play", linkedGroupId = "grp-1"
        )
        val weekGoal = GoalEntity(
            id = 2, scope = "WEEK", periodKey = "2026-W53", text = "Play", linkedGroupId = "grp-1"
        )
        val soloGoal = GoalEntity(
            id = 3, scope = "MONTH", periodKey = "2026-12", text = "Solo"
        )

        val monthRows = GoalTreeEngine.buildWidgetTree(
            goals = listOf(monthGoal, soloGoal),
            allGoals = listOf(monthGoal, weekGoal, soloGoal)
        )
        assertEquals(2, monthRows.first { it.goal.id == 1L }.linkedCount)
        assertTrue(monthRows.first { it.goal.id == 1L }.isLinked)
        assertEquals(1, monthRows.first { it.goal.id == 3L }.linkedCount)
        assertFalse(monthRows.first { it.goal.id == 3L }.isLinked)
    }

    @Test
    fun togglePropagatesAcrossLinkedGroupAndCrossPeriodAncestors() {
        val monthParent = GoalEntity(
            id = 10, scope = "MONTH", periodKey = "2026-12", text = "Launch", done = false, linkedGroupId = "grp-parent"
        )
        val monthChild = GoalEntity(
            id = 11, scope = "MONTH", periodKey = "2026-12", text = "Test", done = false, parentGoalId = 10, linkedGroupId = "grp-test"
        )
        val weekParentCopy = GoalEntity(
            id = 20, scope = "WEEK", periodKey = "2026-W53", text = "Launch", done = false, linkedGroupId = "grp-parent"
        )
        val weekChildCopy = GoalEntity(
            id = 21, scope = "WEEK", periodKey = "2026-W53", text = "Test", done = false, linkedGroupId = "grp-test"
        )

        val updates = GoalTreeEngine.computeToggleUpdates(
            target = weekChildCopy,
            newDone = true,
            allGoals = listOf(monthParent, monthChild, weekParentCopy, weekChildCopy)
        ).associateBy { it.id }

        assertEquals(true, updates[21L]?.done)
        assertEquals(true, updates[11L]?.done)
        assertEquals(true, updates[10L]?.done)
        assertEquals(true, updates[20L]?.done)

        // Now uncheck in Month -> unchecks Week copy, Month parent, and Week parent copy
        val afterDone = listOf(monthParent, monthChild, weekParentCopy, weekChildCopy).map { it.copy(done = true) }
        val undoUpdates = GoalTreeEngine.computeToggleUpdates(
            target = afterDone.first { it.id == 11L },
            newDone = false,
            allGoals = afterDone
        ).associateBy { it.id }

        assertEquals(false, undoUpdates[11L]?.done)
        assertEquals(false, undoUpdates[21L]?.done)
        assertEquals(false, undoUpdates[10L]?.done)
        assertEquals(false, undoUpdates[20L]?.done)
    }

    @Test
    fun metadataSyncUpdatesTextWithoutOverwritingPeriodOrParent() {
        val g1 = GoalEntity(
            id = 1, scope = "MONTH", periodKey = "2026-12", text = "Old",
            done = false, sortOrder = 0, parentGoalId = null, linkedGroupId = "grp-x"
        )
        val g2 = GoalEntity(
            id = 2, scope = "WEEK", periodKey = "2026-W53", text = "Old",
            done = true, sortOrder = 5, parentGoalId = 99L, linkedGroupId = "grp-x"
        )

        val updates = GoalTreeEngine.computeLinkedMetadataUpdates(
            editedGoal = g1.copy(text = "Renamed", category = "Work", targetDate = "2026-12-30"),
            allGoals = listOf(g1, g2)
        ).associateBy { it.id }

        val updatedG2 = updates[2L]!!
        assertEquals("Renamed", updatedG2.text)
        assertEquals("Work", updatedG2.category)
        assertEquals("2026-12-30", updatedG2.targetDate)
        assertEquals("WEEK", updatedG2.scope)
        assertEquals("2026-W53", updatedG2.periodKey)
        assertEquals(99L, updatedG2.parentGoalId)
        assertEquals(5, updatedG2.sortOrder)
        assertTrue(updatedG2.done)
    }

    @Test
    fun collectLinkedGroupForDeleteReturnsAllLinkedCopies() {
        val a = GoalEntity(id = 1, scope = "MONTH", periodKey = "2026-12", text = "A", linkedGroupId = "g1")
        val b = GoalEntity(id = 2, scope = "WEEK", periodKey = "2026-W53", text = "A", linkedGroupId = "g1")
        val c = GoalEntity(id = 3, scope = "DAY", periodKey = "2026-12-28", text = "C")

        val toDelete = GoalTreeEngine.collectLinkedGroupForDelete(a, listOf(a, b, c))
        assertEquals(setOf(1L, 2L), toDelete.map { it.id }.toSet())

        val soloDelete = GoalTreeEngine.collectLinkedGroupForDelete(c, listOf(a, b, c))
        assertEquals(listOf(3L), soloDelete.map { it.id })
    }
}
