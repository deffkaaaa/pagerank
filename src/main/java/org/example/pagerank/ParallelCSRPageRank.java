package org.example.pagerank;

import org.example.graph.CSRGraph;
import java.util.concurrent.RecursiveAction;
import java.util.concurrent.ForkJoinPool;

public class ParallelCSRPageRank {
    private final CSRGraph graph;
    private final double damping;
    private final ForkJoinPool pool;

    public ParallelCSRPageRank(CSRGraph graph, double damping) {
        this.graph = graph;
        this.damping = damping;
        this.pool = new ForkJoinPool();
    }

    public double[] compute(int iterations) {
        int n = graph.nodeCount;
        double[] rank = new double[n];
        java.util.Arrays.fill(rank, 1.0 / n);

        for (int iter = 0; iter < iterations; iter++) {
            double[] nextRank = new double[n];
            pool.invoke(new PageRankTask(0, n, rank, nextRank));
            rank = nextRank;
        }
        return rank;
    }

    private class PageRankTask extends RecursiveAction {
        private final int start, end;
        private final double[] rank, nextRank;
        private static final int THRESHOLD = 1000;

        PageRankTask(int start, int end, double[] rank, double[] nextRank) {
            this.start = start; this.end = end;
            this.rank = rank; this.nextRank = nextRank;
        }

        @Override
        protected void compute() {
            if (end - start <= THRESHOLD) {
                for (int i = start; i < end; i++) {
                    double sum = 0;
                    int rowStart = graph.rowPtr[i];
                    int rowEnd = graph.rowPtr[i + 1];
                    for (int p = rowStart; p < rowEnd; p++) {
                        int j = graph.colIndices[p];
                        sum += rank[j] / graph.outDegrees[j];
                    }
                    nextRank[i] = (1 - damping) / graph.nodeCount + damping * sum;
                }
            } else {
                int mid = (start + end) / 2;
                invokeAll(new PageRankTask(start, mid, rank, nextRank),
                        new PageRankTask(mid, end, rank, nextRank));
            }
        }
    }
}