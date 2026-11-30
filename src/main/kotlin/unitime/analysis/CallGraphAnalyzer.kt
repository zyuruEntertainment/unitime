package unitime.analysis

import kotlinx.serialization.Serializable

@Serializable
data class CallGraphNode(val id: String)

@Serializable
data class CallGraphEdge(val from: String, val to: String)

@Serializable
data class CallGraph(val nodes: List<String>, val edges: List<CallGraphEdge>)

@Serializable
data class UnresolvedReference(val reference: String)

object CallGraphAnalyzer {
    fun build(
        methodRefs: List<MethodReferenceEntry>,
        classSet: Set<String>,
    ): Pair<CallGraph, List<UnresolvedReference>> {
        val nodes = linkedSetOf<String>()
        val edges = mutableListOf<CallGraphEdge>()
        val unresolved = mutableListOf<UnresolvedReference>()
        val methodKeys = methodRefs.map { "${it.callerClass}->${it.callerMethod}" }.toSet()
        for (mr in methodRefs) {
            val from = "${mr.callerClass}->${mr.callerMethod}"
            nodes.add(from)
            for (callee in mr.callees) {
                // callee format: definingClass->name(params)returnType
                val definingClass = callee.substringBefore("->")
                nodes.add(callee)
                edges.add(CallGraphEdge(from, callee))
                // unresolved if defining class not in APK
                if (definingClass !in classSet) {
                    if (unresolved.none { it.reference == callee }) {
                        unresolved.add(UnresolvedReference(callee))
                    }
                }
            }
        }
        // recursive detection: edges where from==to
        return CallGraph(nodes.toList(), edges) to unresolved
    }
}
