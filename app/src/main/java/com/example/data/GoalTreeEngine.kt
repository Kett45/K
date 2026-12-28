package com.example.data

import androidx.compose.runtime.Immutable

@Immutable
data class GoalTreeNode(
    val goal: GoalEntity,
    val depth: Int,
    val directChildrenTotal: Int,
    val directChildrenDone: Int,
    val isExpanded: Boolean
) {
    val hasChildren: Boolean get() = directChildrenTotal > 0
}

/**
 * Pure, cycle-safe multi-level goal tree builder & auto-completion propagator
 * backed by the existing `GoalEntity.parentGoalId` column (zero DB migration required).
 */
object GoalTreeEngine {

    /**
     * Flattens goals into depth-first tree order for a given scope/period list.
     * Any goal whose parent is missing from [scopedGoals] (e.g., cross-period link)
     * is treated as a root within this view so no goal is ever hidden.
     */
    fun buildVisibleTree(
        scopedGoals: List<GoalEntity>,
        allGoalsById: Map<Long, GoalEntity> = emptyMap(),
        collapsedIds: Set<Long> = emptySet(),
        maxDepth: Int = 8
    ): List<GoalTreeNode> {
        if (scopedGoals.isEmpty()) return emptyList()

        val sorted = scopedGoals.sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val scopedIds = sorted.mapTo(HashSet(sorted.size * 2)) { it.id }

        val childrenMap = HashMap<Long?, MutableList<GoalEntity>>()
        for (goal in sorted) {
            val pid = goal.parentGoalId?.takeIf { it in scopedIds && it != goal.id }
            childrenMap.getOrPut(pid) { mutableListOf() }.add(goal)
        }

        val result = ArrayList<GoalTreeNode>(sorted.size)
        val visited = HashSet<Long>(sorted.size * 2)

        fun dfs(goal: GoalEntity, depth: Int) {
            if (!visited.add(goal.id)) return
            val children = childrenMap[goal.id].orEmpty()
            val doneChildren = children.count { it.done }
            val expanded = goal.id !in collapsedIds
            result.add(
                GoalTreeNode(
                    goal = goal,
                    depth = depth.coerceAtMost(maxDepth),
                    directChildrenTotal = children.size,
                    directChildrenDone = doneChildren,
                    isExpanded = expanded
                )
            )
            if (expanded && depth < maxDepth) {
                for (child in children) {
                    dfs(child, depth + 1)
                }
            }
        }

        for (root in childrenMap[null].orEmpty()) {
            dfs(root, 0)
        }
        // Safety pass: emit any remaining nodes that formed an isolated cycle
        for (goal in sorted) {
            if (goal.id !in visited) {
                dfs(goal, 0)
            }
        }

        return result
    }

    /**
     * Flattens goals into full tree order (ignoring collapse state) for Android App Widgets.
     */
    fun buildWidgetTree(goals: List<GoalEntity>): List<Pair<GoalEntity, Int>> {
        if (goals.isEmpty()) return emptyList()
        return buildVisibleTree(scopedGoals = goals, collapsedIds = emptySet(), maxDepth = 4)
            .map { it.goal to it.depth }
    }

    /**
     * Computes all goal updates required when toggling [target] to [newDone]:
     * - Updates [target] itself.
     * - Walks up the ancestor chain:
     *   - If all direct children of an ancestor are now done, marks ancestor `done = true`.
     *   - If any direct child of an ancestor is not done, marks ancestor `done = false`.
     * Guards against cycles via a visited set.
     */
    fun computeToggleUpdates(
        target: GoalEntity,
        newDone: Boolean,
        allGoals: List<GoalEntity>
    ): List<GoalEntity> {
        val byId = allGoals.associateBy { it.id }.toMutableMap()
        val childrenByParent = allGoals
            .filter { it.parentGoalId != null }
            .groupBy { it.parentGoalId }

        val updatedMap = LinkedHashMap<Long, GoalEntity>()
        val targetUpdated = target.copy(done = newDone)
        byId[target.id] = targetUpdated
        updatedMap[target.id] = targetUpdated

        val visited = HashSet<Long>()
        visited.add(target.id)
        var currentParentId = target.parentGoalId

        while (currentParentId != null && visited.add(currentParentId)) {
            val parent = byId[currentParentId] ?: break
            val children = childrenByParent[currentParentId].orEmpty()
                .map { child -> byId[child.id] ?: child }
            if (children.isEmpty()) break

            val allChildrenDone = children.all { it.done }
            if (parent.done != allChildrenDone) {
                val updatedParent = parent.copy(done = allChildrenDone)
                byId[parent.id] = updatedParent
                updatedMap[parent.id] = updatedParent
            }
            currentParentId = parent.parentGoalId
        }

        return updatedMap.values.toList()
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
