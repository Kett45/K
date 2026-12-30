package com.example.data

import androidx.compose.runtime.Immutable

@Immutable
data class GoalTreeNode(
    val goal: GoalEntity,
    val depth: Int,
    val directChildrenTotal: Int,
    val directChildrenDone: Int,
    val isExpanded: Boolean,
    val hasNextSibling: Boolean = false,
    val ancestorContinues: List<Boolean> = emptyList(),
    val linkedCount: Int = 1
) {
    val hasChildren: Boolean get() = directChildrenTotal > 0
    val isLinked: Boolean get() = linkedCount > 1
}

@Immutable
data class WidgetGoalTreeRow(
    val goal: GoalEntity,
    val depth: Int,
    val hasNextSibling: Boolean,
    val ancestorContinues: List<Boolean>,
    val hasChildren: Boolean,
    val directChildrenDone: Int,
    val directChildrenTotal: Int,
    val linkedCount: Int
) {
    val isLinked: Boolean get() = linkedCount > 1
}

/**
 * Pure, cycle-safe multi-level goal tree builder & cross-period sync propagator
 * backed by `GoalEntity.parentGoalId` (hierarchy) and `GoalEntity.linkedGroupId` (full sync).
 */
object GoalTreeEngine {

    /**
     * Flattens goals into depth-first tree order for a given scope/period list,
     * computing exact connector guide lines (`hasNextSibling`, `ancestorContinues`)
     * and synced copy counts (`linkedCount`).
     */
    fun buildVisibleTree(
        scopedGoals: List<GoalEntity>,
        allGoalsById: Map<Long, GoalEntity> = emptyMap(),
        collapsedIds: Set<Long> = emptySet(),
        maxDepth: Int = 8
    ): List<GoalTreeNode> {
        if (scopedGoals.isEmpty()) return emptyList()

        val countSource = if (allGoalsById.isNotEmpty()) allGoalsById.values else scopedGoals
        val linkedCounts = HashMap<String, Int>()
        for (g in countSource) {
            val gid = g.linkedGroupId?.takeIf { it.isNotBlank() } ?: continue
            linkedCounts[gid] = (linkedCounts[gid] ?: 0) + 1
        }

        val sorted = scopedGoals.sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val scopedIds = sorted.mapTo(HashSet(sorted.size * 2)) { it.id }

        val childrenMap = HashMap<Long?, MutableList<GoalEntity>>()
        for (goal in sorted) {
            val pid = goal.parentGoalId?.takeIf { it in scopedIds && it != goal.id }
            childrenMap.getOrPut(pid) { mutableListOf() }.add(goal)
        }

        val result = ArrayList<GoalTreeNode>(sorted.size)
        val visited = HashSet<Long>(sorted.size * 2)

        fun dfs(
            goal: GoalEntity,
            depth: Int,
            hasNextSibling: Boolean,
            ancestorContinues: List<Boolean>
        ) {
            if (!visited.add(goal.id)) return
            val children = childrenMap[goal.id].orEmpty()
            val doneChildren = children.count { it.done }
            val expanded = goal.id !in collapsedIds
            val clampedDepth = depth.coerceAtMost(maxDepth)
            val linkedCount = goal.linkedGroupId?.takeIf { it.isNotBlank() }
                ?.let { linkedCounts[it] ?: 1 } ?: 1

            result.add(
                GoalTreeNode(
                    goal = goal,
                    depth = clampedDepth,
                    directChildrenTotal = children.size,
                    directChildrenDone = doneChildren,
                    isExpanded = expanded,
                    hasNextSibling = hasNextSibling,
                    ancestorContinues = ancestorContinues,
                    linkedCount = linkedCount
                )
            )
            if (expanded && depth < maxDepth && children.isNotEmpty()) {
                val childAncestors = if (depth == 0) {
                    emptyList()
                } else {
                    ancestorContinues + hasNextSibling
                }
                children.forEachIndexed { idx, child ->
                    dfs(
                        goal = child,
                        depth = depth + 1,
                        hasNextSibling = idx < children.lastIndex,
                        ancestorContinues = childAncestors
                    )
                }
            }
        }

        val roots = childrenMap[null].orEmpty()
        roots.forEachIndexed { idx, root ->
            dfs(root, 0, idx < roots.lastIndex, emptyList())
        }
        // Safety pass: emit any remaining nodes that formed an isolated cycle
        val remaining = sorted.filter { it.id !in visited }
        remaining.forEachIndexed { idx, goal ->
            dfs(goal, 0, idx < remaining.lastIndex, emptyList())
        }

        return result
    }

    /**
     * Flattens goals into full tree order (ignoring collapse state) with connector
     * guide lines and linked-copy counts for Android App Widgets.
     */
    fun buildWidgetTree(
        goals: List<GoalEntity>,
        allGoals: List<GoalEntity> = goals
    ): List<WidgetGoalTreeRow> {
        if (goals.isEmpty()) return emptyList()
        val allById = allGoals.associateBy { it.id }
        return buildVisibleTree(
            scopedGoals = goals,
            allGoalsById = allById,
            collapsedIds = emptySet(),
            maxDepth = 4
        ).map { node ->
            WidgetGoalTreeRow(
                goal = node.goal,
                depth = node.depth,
                hasNextSibling = node.hasNextSibling,
                ancestorContinues = node.ancestorContinues,
                hasChildren = node.hasChildren,
                directChildrenDone = node.directChildrenDone,
                directChildrenTotal = node.directChildrenTotal,
                linkedCount = node.linkedCount
            )
        }
    }

    /**
     * Computes all goal updates required when toggling [target] to [newDone]:
     * - Updates [target] itself.
     * - Mirrors `done = newDone` to every other goal sharing [target.linkedGroupId].
     * - Re-evaluates ancestor completion across every affected hierarchy to a fixed point
     *   (so completing a linked child in Week auto-completes its parent in Month, and if
     *   that parent is itself linked across periods, its peers update too).
     * Cycle-safe with a strict iteration cap.
     */
    fun computeToggleUpdates(
        target: GoalEntity,
        newDone: Boolean,
        allGoals: List<GoalEntity>
    ): List<GoalEntity> {
        val byId = allGoals.associateBy { it.id }.toMutableMap()
        if (target.id !in byId) byId[target.id] = target

        val childrenByParent = byId.values
            .filter { it.parentGoalId != null }
            .groupBy { it.parentGoalId }

        val byLinkedGroup = HashMap<String, MutableList<Long>>()
        for (g in byId.values) {
            val gid = g.linkedGroupId?.takeIf { it.isNotBlank() } ?: continue
            byLinkedGroup.getOrPut(gid) { mutableListOf() }.add(g.id)
        }

        val updatedMap = LinkedHashMap<Long, GoalEntity>()
        val queue = ArrayDeque<Long>()

        fun applyDone(goalId: Long, value: Boolean, forceRecord: Boolean = false) {
            val current = byId[goalId] ?: return
            if (current.done == value && !forceRecord) return
            val next = current.copy(done = value)
            byId[goalId] = next
            updatedMap[goalId] = next
            queue.add(goalId)
        }

        // Seed target itself
        applyDone(target.id, newDone, forceRecord = true)

        // Safety guard against pathological cycles across linked/parent chains
        var ops = 0
        val maxOps = (byId.size * 8).coerceAtLeast(32)
        while (queue.isNotEmpty() && ops < maxOps) {
            ops++
            val currentId = queue.removeFirst()
            val current = byId[currentId] ?: continue

            // 1. Propagate to all peers in the same linked group
            val gid = current.linkedGroupId?.takeIf { it.isNotBlank() }
            if (gid != null) {
                for (peerId in byLinkedGroup[gid].orEmpty()) {
                    if (peerId != currentId) {
                        applyDone(peerId, current.done)
                    }
                }
            }

            // 2. Re-evaluate direct parent's completion from its direct children
            val parentId = current.parentGoalId
            if (parentId != null && parentId != currentId && parentId in byId) {
                val siblings = childrenByParent[parentId].orEmpty()
                    .map { child -> byId[child.id] ?: child }
                if (siblings.isNotEmpty()) {
                    val allChildrenDone = siblings.all { it.done }
                    applyDone(parentId, allChildrenDone)
                }
            }
        }

        return updatedMap.values.toList()
    }

    /**
     * Computes updates propagating shared task metadata (`text`, `category`, `targetDate`)
     * to every other goal sharing [editedGoal.linkedGroupId].
     */
    fun computeLinkedMetadataUpdates(
        editedGoal: GoalEntity,
        allGoals: List<GoalEntity>
    ): List<GoalEntity> {
        val gid = editedGoal.linkedGroupId?.takeIf { it.isNotBlank() } ?: return listOf(editedGoal)
        val result = ArrayList<GoalEntity>()
        var includedSelf = false
        for (g in allGoals) {
            if (g.id == editedGoal.id) {
                result.add(editedGoal)
                includedSelf = true
            } else if (g.linkedGroupId == gid) {
                val synced = g.copy(
                    text = editedGoal.text,
                    category = editedGoal.category,
                    targetDate = editedGoal.targetDate
                )
                if (synced != g) {
                    result.add(synced)
                }
            }
        }
        if (!includedSelf) result.add(editedGoal)
        return result
    }

    /**
     * Returns all goals belonging to the same linked group as [target] for synced deletion.
     */
    fun collectLinkedGroupForDelete(
        target: GoalEntity,
        allGoals: List<GoalEntity>
    ): List<GoalEntity> {
        val gid = target.linkedGroupId?.takeIf { it.isNotBlank() } ?: return listOf(target)
        val group = allGoals.filter { it.linkedGroupId == gid }
        return if (group.isEmpty()) listOf(target) else group
    }

    /**
     * Collects all descendant goals under [rootId] in BFS order (cycle-safe).
     */
    fun collectDescendants(rootId: Long, allGoals: List<GoalEntity>): Map<Long, List<GoalEntity>> {
        val childrenByParent = allGoals
            .filter { it.parentGoalId != null }
            .groupBy { it.parentGoalId }
        val result = HashMap<Long, List<GoalEntity>>()
        val queue = ArrayDeque<Long>()
        val visited = HashSet<Long>()
        queue.add(rootId)
        visited.add(rootId)
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            val kids = childrenByParent[id].orEmpty().sortedWith(compareBy({ it.sortOrder }, { it.id }))
            if (kids.isNotEmpty()) {
                result[id] = kids
                for (kid in kids) {
                    if (visited.add(kid.id)) queue.add(kid.id)
                }
            }
        }
        return result
    }
}
