package org.example.benchmark;

import org.example.graph.Graph;
import org.example.pagerank.ParallelPageRank;
import org.example.pagerank.ParallelStrategy;
import org.example.pagerank.SequentialPageRank;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Runs three benchmark series and prints results to console + CSV files.
 *
 *  Series 1 – node count scaling    (fixed threads = CPU count)
 *  Series 2 – thread count impact   (fixed nodes = 50 000)
 *  Series 3 – strategy comparison   (fixed nodes = 50 000, threads = CPU count)
 */
public class BenchmarkRunner {

    private static final long SEED = 42L;
    private static final int EDGES_PER_NODE = 5;
    private static final double DAMPING = 0.85;
    private static final double EPSILON = 1e-6;
    private static final int MAX_ITER = 100;

    private static final int WARMUP_RUNS = 1;
    private static final int MEASURED_RUNS = 5;

    private static final String RESULTS_DIR = "results";

    public static void runAll() {
        try {
            Files.createDirectories(Paths.get(RESULTS_DIR));
        } catch (IOException e) {
            System.err.println("Cannot create results dir: " + e.getMessage());
        }

        int cores = Runtime.getRuntime().availableProcessors();
        System.out.printf("CPU logical cores: %d%n", cores);
        System.out.printf("Warmup runs: %d, Measured runs: %d%n%n", WARMUP_RUNS, MEASURED_RUNS);

        runSeries1(cores);
        runSeries2();
        runSeries3(cores);
    }

    // -------------------------------------------------------------------------
    // Series 1: node count scaling
    // -------------------------------------------------------------------------

    public static void runSeries1(int threadCount) {
        System.out.println("=== Series 1: Node count scaling (threads = " + threadCount + ") ===");
        printHeader("Nodes");

        int[] nodeCounts = {1_000, 5_000, 10_000, 25_000, 50_000, 75_000, 100_000};

        try (PrintWriter csv = openCsv("series1.csv")) {
            csv.println("nodeCount,seqMs,parMs,speedup");

            for (int n : nodeCounts) {
                Graph g = Graph.generateRandom(n, EDGES_PER_NODE, SEED);
                double seqMs = measureSeq(g);
                double parMs = measurePar(g, ParallelStrategy.FORK_JOIN, threadCount);
                double speedup = seqMs / parMs;

                System.out.printf("%-10d  %12.2f  %12.2f  %8.2fx%n", n, seqMs, parMs, speedup);
                csv.printf("%d,%.4f,%.4f,%.4f%n", n, seqMs, parMs, speedup);
            }
        }

        System.out.println();
    }

    // -------------------------------------------------------------------------
    // Series 2: thread count impact
    // -------------------------------------------------------------------------

    public static void runSeries2() {
        int n = 50_000;
        Graph g = Graph.generateRandom(n, EDGES_PER_NODE, SEED);
        double seqMs = measureSeq(g);

        System.out.println("=== Series 2: Thread count impact (nodes = " + n + ") ===");
        System.out.printf("Sequential baseline: %.2f ms%n", seqMs);
        printHeader("Threads");

        int[] threadCounts = {1, 2, 4, 6, 8, 12, 16};

        try (PrintWriter csv = openCsv("series2.csv")) {
            csv.println("threads,seqMs,parMs,speedup");

            for (int t : threadCounts) {
                double parMs = measurePar(g, ParallelStrategy.FORK_JOIN, t);
                double speedup = seqMs / parMs;

                System.out.printf("%-10d  %12.2f  %12.2f  %8.2fx%n", t, seqMs, parMs, speedup);
                csv.printf("%d,%.4f,%.4f,%.4f%n", t, seqMs, parMs, speedup);
            }
        }

        System.out.println();
    }

    // -------------------------------------------------------------------------
    // Series 3: strategy comparison
    // -------------------------------------------------------------------------

    public static void runSeries3(int threadCount) {
        int n = 50_000;
        Graph g = Graph.generateRandom(n, EDGES_PER_NODE, SEED);

        System.out.println("=== Series 3: Strategy comparison (nodes = " + n
                + ", threads = " + threadCount + ") ===");
        System.out.printf("%-20s  %12s  %12s  %10s%n", "Strategy", "Time (ms)", "Seq (ms)", "Speedup");
        System.out.println("-".repeat(58));

        double seqMs = measureSeq(g);
        double forkMs = measurePar(g, ParallelStrategy.FORK_JOIN, threadCount);
        double execMs = measurePar(g, ParallelStrategy.EXECUTOR_SERVICE, threadCount);
        double poolMs = measurePar(g, ParallelStrategy.THREAD_POOL, threadCount);

        System.out.printf("%-20s  %12.2f  %12.2f  %9.2fx%n", "Sequential", seqMs, seqMs, 1.0);
        System.out.printf("%-20s  %12.2f  %12.2f  %9.2fx%n", "ForkJoin", forkMs, seqMs, seqMs / forkMs);
        System.out.printf("%-20s  %12.2f  %12.2f  %9.2fx%n", "ExecutorService", execMs, seqMs, seqMs / execMs);
        System.out.printf("%-20s  %12.2f  %12.2f  %9.2fx%n", "ThreadPool", poolMs, seqMs, seqMs / poolMs);

        try (PrintWriter csv = openCsv("series3.csv")) {
            csv.println("strategy,seqMs,parMs,speedup");
            csv.printf("Sequential,%.4f,%.4f,%.4f%n", seqMs, seqMs, 1.0);
            csv.printf("ForkJoin,%.4f,%.4f,%.4f%n", seqMs, forkMs, seqMs / forkMs);
            csv.printf("ExecutorService,%.4f,%.4f,%.4f%n", seqMs, execMs, seqMs / execMs);
            csv.printf("ThreadPool,%.4f,%.4f,%.4f%n", seqMs, poolMs, seqMs / poolMs);
        }

        System.out.println();
    }

    // -------------------------------------------------------------------------
    // Measurement helpers
    // -------------------------------------------------------------------------

    private static double measureSeq(Graph g) {
        SequentialPageRank seq = new SequentialPageRank(DAMPING, EPSILON, MAX_ITER);
        return measure(() -> seq.compute(g));
    }

    private static double measurePar(Graph g, ParallelStrategy strategy, int threads) {
        ParallelPageRank par = new ParallelPageRank(DAMPING, EPSILON, MAX_ITER, threads, strategy);
        return measure(() -> par.compute(g));
    }

    private static double measure(Runnable task) {
        // warmup
        for (int i = 0; i < WARMUP_RUNS; i++) task.run();

        // measured
        long total = 0;
        for (int i = 0; i < MEASURED_RUNS; i++) {
            long start = System.nanoTime();
            task.run();
            total += System.nanoTime() - start;
        }
        return total / 1_000_000.0 / MEASURED_RUNS;
    }

    private static void printHeader(String paramName) {
        System.out.printf("%-10s  %12s  %12s  %10s%n", paramName, "Seq (ms)", "Par (ms)", "Speedup");
        System.out.println("-".repeat(50));
    }

    private static PrintWriter openCsv(String filename) {
        try {
            return new PrintWriter(new FileWriter(RESULTS_DIR + "/" + filename));
        } catch (IOException e) {
            System.err.println("Cannot open CSV: " + e.getMessage());
            return new PrintWriter(System.out);
        }
    }
}