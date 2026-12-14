package com.sectorzero.citydefense.domain.usecase

import com.sectorzero.citydefense.domain.model.DefenseBuilding
import com.sectorzero.citydefense.domain.model.DeployableBlueprint
import com.sectorzero.citydefense.domain.model.GeoPoint
import com.sectorzero.citydefense.domain.model.RealRoadCorridor
import java.util.PriorityQueue
import kotlin.math.hypot

data class StreetNode(
    val id: Int,
    val x: Float,
    val y: Float
)

data class StreetEdge(
    val toNodeId: Int,
    val length: Float
)

class StreetGraph(
    val nodes: List<StreetNode>,
    val adjacency: List<List<StreetEdge>>
) {
    fun nearestNodeId(px: Float, py: Float): Int {
        if (nodes.isEmpty()) return -1
        var bestId = 0
        var bestDist = Float.MAX_VALUE
        for (n in nodes) {
            val d = hypot(n.x - px, n.y - py)
            if (d < bestDist) {
                bestDist = d
                bestId = n.id
            }
        }
        return bestId
    }
}

/**
 * Interconnected real-city street intersection graph + A* pathfinder.
 * - Merges OSM road polyline intersections into shared graph nodes
 * - Bridges disconnected highway fragments so every street reaches the city network
 * - Applies dynamic barricade weight penalties so zombies intelligently flank around
 *   blocked streets (or assault sealed chokepoints if no short detour exists)
 */
object StreetGraphPathfinder {

    private const val INTERSECTION_MERGE_DIST = 0.0045f

    fun buildGraph(roads: List<RealRoadCorridor>): StreetGraph {
        if (roads.isEmpty()) return StreetGraph(emptyList(), emptyList())

        val nodes = mutableListOf<StreetNode>()
        val adj = mutableListOf<MutableList<StreetEdge>>()

        fun findOrAddNode(x: Float, y: Float): Int {
            for (n in nodes) {
                if (hypot(n.x - x, n.y - y) <= INTERSECTION_MERGE_DIST) {
                    return n.id
                }
            }
            val id = nodes.size
            nodes.add(StreetNode(id, x, y))
            adj.add(mutableListOf())
            return id
        }

        fun addUndirectedEdge(a: Int, b: Int) {
            if (a == b || a < 0 || b < 0) return
            val len = hypot(nodes[a].x - nodes[b].x, nodes[a].y - nodes[b].y)
            if (len < 0.001f) return
            if (adj[a].none { it.toNodeId == b }) {
                adj[a].add(StreetEdge(b, len))
            }
            if (adj[b].none { it.toNodeId == a }) {
                adj[b].add(StreetEdge(a, len))
            }
        }

        // 1. Add all road segments
        for (road in roads) {
            val wps = road.waypoints
            if (wps.size < 2) continue
            var prevId = findOrAddNode(wps[0].x, wps[0].y)
            for (i in 1 until wps.size) {
                val curId = findOrAddNode(wps[i].x, wps[i].y)
                addUndirectedEdge(prevId, curId)
                prevId = curId
            }
        }

        // 2. Connect nearby T-junctions / overpass neighbors (within 0.009f on whole-city scale)
        for (i in nodes.indices) {
            for (j in (i + 1) until nodes.size) {
                val d = hypot(nodes[i].x - nodes[j].x, nodes[i].y - nodes[j].y)
                if (d <= 0.009f) {
                    addUndirectedEdge(i, j)
                }
            }
        }

        // 3. Ensure full graph connectivity by bridging any disconnected components to the nearest node
        if (nodes.size > 1) {
            val visited = BooleanArray(nodes.size)
            fun flood(start: Int): MutableList<Int> {
                val comp = mutableListOf<Int>()
                val q = ArrayDeque<Int>()
                visited[start] = true
                q.add(start)
                while (q.isNotEmpty()) {
                    val u = q.removeFirst()
                    comp.add(u)
                    for (e in adj[u]) {
                        if (!visited[e.toNodeId]) {
                            visited[e.toNodeId] = true
                            q.add(e.toNodeId)
                        }
                    }
                }
                return comp
            }

            val mainComp = flood(0)
            for (i in nodes.indices) {
                if (!visited[i]) {
                    val island = flood(i)
                    var bestA = island[0]
                    var bestB = mainComp[0]
                    var bestDist = Float.MAX_VALUE
                    for (a in island) {
                        for (b in mainComp) {
                            val d = hypot(nodes[a].x - nodes[b].x, nodes[a].y - nodes[b].y)
                            if (d < bestDist) {
                                bestDist = d
                                bestA = a
                                bestB = b
                            }
                        }
                    }
                    addUndirectedEdge(bestA, bestB)
                    mainComp.addAll(island)
                }
            }
        }

        return StreetGraph(nodes, adj)
    }

    /**
     * Runs A* shortest path over the real street graph.
     * When [barricades] is non-empty and [avoidBarricades] is true, edges blocked by a
     * Road Barricade or Checkpoint incur a detour penalty so hordes dynamically flank via open streets.
     */
    fun findStreetPath(
        graph: StreetGraph,
        startX: Float,
        startY: Float,
        targetX: Float,
        targetY: Float,
        barricades: List<DefenseBuilding> = emptyList(),
        avoidBarricades: Boolean = false
    ): List<GeoPoint> {
        if (graph.nodes.isEmpty()) {
            return listOf(GeoPoint(targetX, targetY))
        }
        val startId = graph.nearestNodeId(startX, startY)
        val goalId = graph.nearestNodeId(targetX, targetY)
        if (startId == -1 || goalId == -1) return listOf(GeoPoint(targetX, targetY))
        if (startId == goalId) return listOf(GeoPoint(graph.nodes[goalId].x, graph.nodes[goalId].y))

        val n = graph.nodes.size
        val gScore = FloatArray(n) { Float.MAX_VALUE }
        val cameFrom = IntArray(n) { -1 }
        val closed = BooleanArray(n)

        val goalNode = graph.nodes[goalId]
        val activeBlockers = if (avoidBarricades) {
            barricades.filter {
                it.hp > 0f && (it.blueprint == DeployableBlueprint.ROAD_BARRICADE ||
                    it.blueprint == DeployableBlueprint.ROAD_CHECKPOINT)
            }
        } else {
            emptyList()
        }

        data class PQItem(val nodeId: Int, val fScore: Float) : Comparable<PQItem> {
            override fun compareTo(other: PQItem): Int = fScore.compareTo(other.fScore)
        }

        val open = PriorityQueue<PQItem>()
        gScore[startId] = 0f
        open.add(PQItem(startId, hypot(graph.nodes[startId].x - goalNode.x, graph.nodes[startId].y - goalNode.y)))

        while (open.isNotEmpty()) {
            val current = open.poll()?.nodeId ?: break
            if (current == goalId) break
            if (closed[current]) continue
            closed[current] = true

            val curNode = graph.nodes[current]
            for (edge in graph.adjacency[current]) {
                val next = edge.toNodeId
                if (closed[next]) continue
                var stepCost = edge.length
                if (activeBlockers.isNotEmpty()) {
                    val nextNode = graph.nodes[next]
                    val blocked = activeBlockers.any { b ->
                        pointToSegmentDist(b.normX, b.normY, curNode.x, curNode.y, nextNode.x, nextNode.y) <= 0.014f
                    }
                    if (blocked) {
                        stepCost += 0.60f // Strong incentive to flank 1-2 city blocks via open parallel streets!
                    }
                }
                val tentativeG = gScore[current] + stepCost
                if (tentativeG < gScore[next]) {
                    cameFrom[next] = current
                    gScore[next] = tentativeG
                    val h = hypot(graph.nodes[next].x - goalNode.x, graph.nodes[next].y - goalNode.y)
                    open.add(PQItem(next, tentativeG + h))
                }
            }
        }

        // Reconstruct path
        val path = mutableListOf<GeoPoint>()
        var curr = goalId
        if (cameFrom[curr] == -1) {
            return listOf(GeoPoint(graph.nodes[startId].x, graph.nodes[startId].y), GeoPoint(goalNode.x, goalNode.y))
        }
        while (curr != -1) {
            val node = graph.nodes[curr]
            path.add(GeoPoint(node.x, node.y))
            curr = cameFrom[curr]
        }
        path.reverse()
        return path
    }

    private fun pointToSegmentDist(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float
    ): Float {
        val dx = bx - ax
        val dy = by - ay
        val lenSq = dx * dx + dy * dy
        if (lenSq <= 1e-8f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = ax + t * dx
        val projY = ay + t * dy
        return hypot(px - projX, py - projY)
    }
}
