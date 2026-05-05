package org.example.graph;

import java.util.List;

public class CSRGraph {
    public final int nodeCount;
    public final int[] rowPtr;    // Вказівники на початок ребер кожного вузла
    public final int[] colIndices; // Індекси вхідних вузлів
    public final int[] outDegrees; // Вихідні степені (для ділення рангу)

    public CSRGraph(Graph g) {
        this.nodeCount = g.getNodeCount();
        this.outDegrees = new int[nodeCount];
        for (int i = 0; i < nodeCount; i++) {
            outDegrees[i] = g.getOutDegree(i);
        }

        List<List<Integer>> inEdges = g.buildInEdges();
        int totalEdges = 0;
        for (List<Integer> edges : inEdges) totalEdges += edges.size();

        this.rowPtr = new int[nodeCount + 1];
        this.colIndices = new int[totalEdges];

        int currentEdge = 0;
        for (int i = 0; i < nodeCount; i++) {
            rowPtr[i] = currentEdge;
            for (Integer fromNode : inEdges.get(i)) {
                colIndices[currentEdge++] = fromNode;
            }
        }
        rowPtr[nodeCount] = currentEdge;
    }
}