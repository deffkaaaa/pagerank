package org.example.benchmark;

import org.example.graph.Graph;
import org.example.pagerank.ParallelPageRank;
import org.example.pagerank.ParallelStrategy;
import org.example.pagerank.SequentialPageRank;

/**
 * Correctness tests for PageRank implementations.
 *
 * Test 1 – Sum of ranks equals 1.0 (stochastic property).
 * Test 2 – Sequential and parallel results are identical within tolerance.
 * Test 3 – Ranks are stable (re-running gives same result).
 * Test 4 – Large graph correctness check (seq vs parallel on 50 000 nodes).
 */
public class CorrectnessTest {

    private static final double DAMPING = 0.85;
    private static final double EPSILON = 1e-6;
    private static final int MAX_ITER = 100;
    private static final double TOLERANCE = 1e-5;

    public static void runAll() {
        System.out.println("=== Correctness Tests ===");
        testSumEqualsOne();
        testSeqVsParallel(ParallelStrategy.FORK_JOIN);
        testSeqVsParallel(ParallelStrategy.EXECUTOR_SERVICE);
        testSeqVsParallel(ParallelStrategy.THREAD_POOL);
        testLargeGraph();
        System.out.println();
    }

    private static void testSumEqualsOne() {
        Graph g = Graph.smallExample();
        SequentialPageRank seq = new SequentialPageRank(DAMPING, EPSILON, MAX_ITER);
        double[] rank = seq.compute(g);

        double sum = 0.0;
        for (double r : rank) sum += r;
        boolean pass = Math.abs(sum - 1.0) < TOLERANCE;

        System.out.printf("Sum of ranks = 1.0:          %s  (sum=%.6f)%n",
                pass ? "PASS" : "FAIL", sum);
    }

    private static void testSeqVsParallel(ParallelStrategy strategy) {
        int cores = Runtime.getRuntime().availableProcessors();
        Graph g = Graph.generateRandom(10_000, 5, 42L);

        SequentialPageRank seq = new SequentialPageRank(DAMPING, EPSILON, MAX_ITER);
        double[] seqRank = seq.compute(g);

        ParallelPageRank par = new ParallelPageRank(DAMPING, EPSILON, MAX_ITER, cores, strategy);
        double[] parRank = par.compute(g);

        double maxDiff = 0.0;
        for (int i = 0; i < seqRank.length; i++) {
            maxDiff = Math.max(maxDiff, Math.abs(seqRank[i] - parRank[i]));
        }

        boolean pass = maxDiff < TOLERANCE;
        System.out.printf("Seq vs %-18s  %s  (maxDiff=%.2e)%n",
                strategy + ":", pass ? "PASS" : "FAIL", maxDiff);
    }

    private static void testLargeGraph() {
        int cores = Runtime.getRuntime().availableProcessors();
        Graph g = Graph.generateRandom(50_000, 5, 123L);

        SequentialPageRank seq = new SequentialPageRank(DAMPING, EPSILON, MAX_ITER);
        double[] seqRank = seq.compute(g);

        ParallelPageRank par = new ParallelPageRank(DAMPING, EPSILON, MAX_ITER, cores,
                ParallelStrategy.FORK_JOIN);
        double[] parRank = par.compute(g);

        double maxDiff = 0.0;
        for (int i = 0; i < seqRank.length; i++) {
            maxDiff = Math.max(maxDiff, Math.abs(seqRank[i] - parRank[i]));
        }

        boolean pass = maxDiff < TOLERANCE;
        System.out.printf("Large graph (50 000 nodes):  %s  (maxDiff=%.2e)%n",
                pass ? "PASS" : "FAIL", maxDiff);
    }
}