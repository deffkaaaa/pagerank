package org.example.graph;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Directed graph stored as adjacency list.
 * Used as input for PageRank computation.
 */
public class Graph {

    private final int nodeCount;
    private final List<List<Integer>> outEdges;  // outEdges.get(i) = list of nodes i points to
    private final int[] outDegree;

    public Graph(int nodeCount) {
        this.nodeCount = nodeCount;
        this.outEdges = new ArrayList<>(nodeCount);
        this.outDegree = new int[nodeCount];
        for (int i = 0; i < nodeCount; i++) {
            outEdges.add(new ArrayList<>());
        }
    }

    public void addEdge(int from, int to) {
        outEdges.get(from).add(to);
        outDegree[from]++;
    }

    public int getNodeCount() {
        return nodeCount;
    }

    public List<Integer> getOutNeighbors(int node) {
        return outEdges.get(node);
    }

    public int getOutDegree(int node) {
        return outDegree[node];
    }

    /**
     * Builds inbound adjacency for PageRank:
     * inEdges[i] = list of nodes that point TO i.
     * Pre-computing this once avoids repeated full-graph scans per node.
     */
    public List<List<Integer>> buildInEdges() {
        List<List<Integer>> inEdges = new ArrayList<>(nodeCount);
        for (int i = 0; i < nodeCount; i++) {
            inEdges.add(new ArrayList<>());
        }
        for (int from = 0; from < nodeCount; from++) {
            for (int to : outEdges.get(from)) {
                inEdges.get(to).add(from);
            }
        }
        return inEdges;
    }

    public static Graph generateBarabasiAlbert(int nodeCount, int m, long seed) {
        Graph g = new Graph(nodeCount);
        Random rng = new Random(seed);
        List<Integer> existingNodes = new ArrayList<>();

        // Початкове ядро (повний граф з m вузлів)
        for (int i = 0; i < m; i++) {
            for (int j = 0; j < m; j++) {
                if (i != j) {
                    g.addEdge(i, j);
                    existingNodes.add(i);
                }
            }
        }

        // Додавання решти вузлів за принципом преференційного приєднання
        for (int i = m; i < nodeCount; i++) {
            for (int e = 0; e < m; e++) {
                int to = existingNodes.get(rng.nextInt(existingNodes.size()));
                g.addEdge(i, to);
                // Додаємо обидва вузли в список для вибору в майбутньому (симуляція популярності)
                existingNodes.add(i);
                existingNodes.add(to);
            }
        }

        // Виправлення dangling вузлів (як у вашому коді)
        for (int i = 0; i < nodeCount; i++) {
            if (g.getOutDegree(i) == 0) g.addEdge(i, 0);
        }
        return g;
    }

    /**
     * Generates a random directed graph with approximately edgesPerNode
     * outgoing edges per node. Self-loops are excluded.
     * Dangling nodes (out-degree 0) are given an edge to node 0
     * so the Markov chain stays ergodic.
     */
    // У файлі Graph.java змініть тип з int на double
    public static Graph generateRandom(int nodeCount, double probability, long seed) {
        Graph g = new Graph(nodeCount);
        java.util.Random rng = new java.util.Random(seed);
        for (int i = 0; i < nodeCount; i++) {
            for (int j = 0; j < nodeCount; j++) {
                if (i != j && rng.nextDouble() < probability) {
                    g.addEdge(i, j);
                }
            }
        }
        // Запобігання "dangling nodes" (вузлів без вихідних посилань)
        for (int i = 0; i < nodeCount; i++) {
            if (g.getOutDegree(i) == 0) g.addEdge(i, 0);
        }
        return g;
    }

    /**
     * Small deterministic graph for correctness tests.
     * Classic 4-node example where PageRank is well-known.
     *
     *  0 → 1, 2
     *  1 → 2
     *  2 → 0
     *  3 → 2
     */
    public static Graph smallExample() {
        Graph g = new Graph(4);
        g.addEdge(0, 1);
        g.addEdge(0, 2);
        g.addEdge(1, 2);
        g.addEdge(2, 0);
        g.addEdge(3, 2);
        return g;
    }
}