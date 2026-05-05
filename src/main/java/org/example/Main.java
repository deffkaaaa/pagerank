package org.example;

import org.example.graph.Graph;
import org.example.graph.CSRGraph;
import org.example.pagerank.ParallelPageRank;
import org.example.pagerank.ParallelCSRPageRank;
import org.example.pagerank.ParallelStrategy;
import org.example.pagerank.SequentialPageRank;

public class Main {

    private static final int ITERATIONS = 20;
    private static final double DAMPING  = 0.85;
    private static final int WARMUP      = 2;
    private static final int MEASURED    = 5;

    public static void main(String[] args) {
        int threads = Runtime.getRuntime().availableProcessors();

        System.out.println("CPU logical cores: " + threads);
        System.out.println("Warmup runs: " + WARMUP + ", Measured runs: " + MEASURED);
        System.out.println("Iterations per run: " + ITERATIONS);

        // =====================================================================
        // Series 1: List-based vs CSR (однакові ітерації, чесне порівняння)
        // =====================================================================
        int n1 = 50_000;
        System.out.println("\n=== Series 1: Data Structure Impact" +
                " (Barabasi-Albert, nodes=" + n1 + ", threads=" + threads + ") ===");

        Graph    g1   = Graph.generateBarabasiAlbert(n1, 10, 42L);
        CSRGraph csr1 = new CSRGraph(g1);

        double seqMs  = measureSeq(g1);
        double listMs = measurePar(g1, ParallelStrategy.FORK_JOIN, threads);
        double csrMs  = measureCsr(csr1);

        System.out.printf("%-16s  %12s  %12s  %10s%n",
                "Structure", "Seq (ms)", "Par (ms)", "Speedup");
        System.out.println("-".repeat(54));
        System.out.printf("%-16s  %12.2f  %12.2f  %9.2fx%n",
                "List-based",    seqMs, listMs, seqMs / listMs);
        System.out.printf("%-16s  %12.2f  %12.2f  %9.2fx%n",
                "CSR-optimized", seqMs, csrMs,  seqMs / csrMs);

        // =====================================================================
        // Series 2: Node count scaling (CSR + ForkJoin, фіксована щільність m=10)
        // =====================================================================
        int[] counts = {1_000, 5_000, 10_000, 25_000, 50_000, 75_000, 100_000};
        double[] seqHist = new double[counts.length];
        double[] parHist = new double[counts.length];

        System.out.println("\n=== Series 2: Node count scaling" +
                " (CSR + ForkJoin, m=10, threads=" + threads + ") ===");
        System.out.printf("%-10s  %12s  %12s  %10s%n",
                "Nodes", "Seq (ms)", "Par (ms)", "Speedup");
        System.out.println("-".repeat(50));

        for (int i = 0; i < counts.length; i++) {
            Graph    g   = Graph.generateBarabasiAlbert(counts[i], 10, 42L);
            CSRGraph csr = new CSRGraph(g);
            seqHist[i] = measureSeq(g);
            parHist[i] = measureCsr(csr);
            System.out.printf("%-10d  %12.2f  %12.2f  %9.2fx%n",
                    counts[i], seqHist[i], parHist[i], seqHist[i] / parHist[i]);
        }

        // =====================================================================
        // Series 3: Strategy comparison (List-based, n=50 000)
        // =====================================================================
        System.out.println("\n=== Series 3: Strategy comparison" +
                " (nodes=" + n1 + ", threads=" + threads + ") ===");
        System.out.printf("%-20s  %12s  %12s  %10s%n",
                "Strategy", "Par (ms)", "Seq (ms)", "Speedup");
        System.out.println("-".repeat(58));

        double seqMs3 = measureSeq(g1);
        double forkMs = measurePar(g1, ParallelStrategy.FORK_JOIN,       threads);
        double execMs = measurePar(g1, ParallelStrategy.EXECUTOR_SERVICE, threads);
        double poolMs = measurePar(g1, ParallelStrategy.THREAD_POOL,      threads);

        System.out.printf("%-20s  %12.2f  %12.2f  %9.2fx%n",
                "Sequential",      seqMs3, seqMs3, 1.0);
        System.out.printf("%-20s  %12.2f  %12.2f  %9.2fx%n",
                "ForkJoin",        forkMs, seqMs3, seqMs3 / forkMs);
        System.out.printf("%-20s  %12.2f  %12.2f  %9.2fx%n",
                "ExecutorService", execMs, seqMs3, seqMs3 / execMs);
        System.out.printf("%-20s  %12.2f  %12.2f  %9.2fx%n",
                "ThreadPool",      poolMs, seqMs3, seqMs3 / poolMs);

        // CSV для графіків
        System.out.println("\nNodes,Sequential_ms,Parallel_ms,Speedup");
        for (int i = 0; i < counts.length; i++) {
            System.out.printf("%d,%.2f,%.2f,%.2f%n",
                    counts[i], seqHist[i], parHist[i], seqHist[i] / parHist[i]);
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static double measureSeq(Graph g) {
        SequentialPageRank solver = new SequentialPageRank(DAMPING, 0.0, ITERATIONS);
        for (int i = 0; i < WARMUP; i++) solver.compute(g);
        long t = System.nanoTime();
        for (int i = 0; i < MEASURED; i++) solver.compute(g);
        return (System.nanoTime() - t) / 1_000_000.0 / MEASURED;
    }

    private static double measurePar(Graph g, ParallelStrategy strategy, int threads) {
        ParallelPageRank solver =
                new ParallelPageRank(DAMPING, 0.0, ITERATIONS, threads, strategy);
        for (int i = 0; i < WARMUP; i++) solver.compute(g);
        long t = System.nanoTime();
        for (int i = 0; i < MEASURED; i++) solver.compute(g);
        return (System.nanoTime() - t) / 1_000_000.0 / MEASURED;
    }

    private static double measureCsr(CSRGraph g) {
        ParallelCSRPageRank solver = new ParallelCSRPageRank(g, DAMPING);
        for (int i = 0; i < WARMUP; i++) solver.compute(ITERATIONS);
        long t = System.nanoTime();
        for (int i = 0; i < MEASURED; i++) solver.compute(ITERATIONS);
        return (System.nanoTime() - t) / 1_000_000.0 / MEASURED;
    }
}