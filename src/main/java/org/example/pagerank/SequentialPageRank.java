package org.example.pagerank;

import org.example.graph.Graph;

import java.util.List;
public class SequentialPageRank {

    private final double dampingFactor;
    private final double epsilon;
    private final int maxIterations;

    public SequentialPageRank(double dampingFactor, double epsilon, int maxIterations) {
        this.dampingFactor = dampingFactor;
        this.epsilon = epsilon;
        this.maxIterations = maxIterations;
    }

    public double[] compute(Graph graph) {
        int n = graph.getNodeCount();
        List<List<Integer>> inEdges = graph.buildInEdges();

        double[] rank = new double[n];
        double[] newRank = new double[n];
        double initial = 1.0 / n;

        for (int i = 0; i < n; i++) {
            rank[i] = initial;
        }

        double base = (1.0 - dampingFactor) / n;

        for (int iter = 0; iter < maxIterations; iter++) {
            for (int i = 0; i < n; i++) {
                double sum = 0.0;
                for (int j : inEdges.get(i)) {
                    sum += rank[j] / graph.getOutDegree(j);
                }
                newRank[i] = base + dampingFactor * sum;
            }

            double delta = maxDelta(rank, newRank, n);

            double[] tmp = rank;
            rank = newRank;
            newRank = tmp;

            if (delta < epsilon) {
                break;
            }
        }

        return rank;
    }

    private static double maxDelta(double[] a, double[] b, int n) {
        double max = 0.0;
        for (int i = 0; i < n; i++) {
            double d = Math.abs(a[i] - b[i]);
            if (d > max) max = d;
        }
        return max;
    }
}