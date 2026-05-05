package org.example.pagerank;

import org.example.graph.Graph;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.DoubleAdder;

public class ParallelPageRank {

    private final double dampingFactor;
    private final double epsilon;
    private final int maxIterations;
    private final int threadCount;
    private final ParallelStrategy strategy;

    public ParallelPageRank(double dampingFactor, double epsilon,
                            int maxIterations, int threadCount,
                            ParallelStrategy strategy) {
        this.dampingFactor = dampingFactor;
        this.epsilon = epsilon;
        this.maxIterations = maxIterations;
        this.threadCount = threadCount;
        this.strategy = strategy;
    }

    public double[] compute(Graph graph) {
        return switch (strategy) {
            case FORK_JOIN -> computeForkJoin(graph);
            case EXECUTOR_SERVICE -> computeExecutorService(graph);
            case THREAD_POOL -> computeThreadPool(graph);
            default -> throw new IllegalArgumentException("Use SequentialPageRank for SEQUENTIAL strategy");
        };
    }

    private double[] computeForkJoin(Graph graph) {
        int n = graph.getNodeCount();
        List<List<Integer>> inEdges = graph.buildInEdges();

        double[] rank = initRank(n);
        double[] newRank = new double[n];
        double base = (1.0 - dampingFactor) / n;

        ForkJoinPool pool = new ForkJoinPool(threadCount);

        try {
            for (int iter = 0; iter < maxIterations; iter++) {
                double[] rankSnapshot = rank;
                double[] newRankTarget = newRank;

                pool.invoke(new PageRankAction(graph, inEdges, rankSnapshot, newRankTarget,
                        base, dampingFactor, 0, n));

                double delta = pool.invoke(new DeltaAction(rankSnapshot, newRankTarget, 0, n));

                double[] tmp = rank;
                rank = newRank;
                newRank = tmp;

                if (delta < epsilon) break;
            }
        } finally {
            pool.shutdown();
        }

        return rank;
    }

    private static class PageRankAction extends RecursiveAction {
        private static final int THRESHOLD = 512;

        private final Graph graph;
        private final List<List<Integer>> inEdges;
        private final double[] rank;
        private final double[] newRank;
        private final double base;
        private final double d;
        private final int from;
        private final int to;

        PageRankAction(Graph graph, List<List<Integer>> inEdges,
                       double[] rank, double[] newRank,
                       double base, double d, int from, int to) {
            this.graph = graph;
            this.inEdges = inEdges;
            this.rank = rank;
            this.newRank = newRank;
            this.base = base;
            this.d = d;
            this.from = from;
            this.to = to;
        }

        @Override
        protected void compute() {
            if (to - from <= THRESHOLD) {
                for (int i = from; i < to; i++) {
                    double sum = 0.0;
                    for (int j : inEdges.get(i)) {
                        sum += rank[j] / graph.getOutDegree(j);
                    }
                    newRank[i] = base + d * sum;
                }
            } else {
                int mid = (from + to) >>> 1;
                invokeAll(
                        new PageRankAction(graph, inEdges, rank, newRank, base, d, from, mid),
                        new PageRankAction(graph, inEdges, rank, newRank, base, d, mid, to)
                );
            }
        }
    }

    private static class DeltaAction extends RecursiveTask<Double> {
        private static final int THRESHOLD = 512;

        private final double[] a;
        private final double[] b;
        private final int from;
        private final int to;

        DeltaAction(double[] a, double[] b, int from, int to) {
            this.a = a;
            this.b = b;
            this.from = from;
            this.to = to;
        }

        @Override
        protected Double compute() {
            if (to - from <= THRESHOLD) {
                double max = 0.0;
                for (int i = from; i < to; i++) {
                    double d = Math.abs(a[i] - b[i]);
                    if (d > max) max = d;
                }
                return max;
            }
            int mid = (from + to) >>> 1;
            DeltaAction left = new DeltaAction(a, b, from, mid);
            DeltaAction right = new DeltaAction(a, b, mid, to);
            left.fork();
            double rightVal = right.compute();
            double leftVal = left.join();
            return Math.max(leftVal, rightVal);
        }
    }

    private double[] computeExecutorService(Graph graph) {
        int n = graph.getNodeCount();
        List<List<Integer>> inEdges = graph.buildInEdges();

        double[] rank = initRank(n);
        double[] newRank = new double[n];
        double base = (1.0 - dampingFactor) / n;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        int chunkSize = Math.max(1, (n + threadCount - 1) / threadCount);

        try {
            for (int iter = 0; iter < maxIterations; iter++) {
                double[] rankSnapshot = rank;
                double[] newRankTarget = newRank;

                List<Future<Double>> futures = new ArrayList<>(threadCount);

                for (int t = 0; t < threadCount; t++) {
                    int start = t * chunkSize;
                    int end = Math.min(start + chunkSize, n);
                    if (start >= n) break;

                    futures.add(executor.submit(() -> {
                        double localMax = 0.0;
                        for (int i = start; i < end; i++) {
                            double sum = 0.0;
                            for (int j : inEdges.get(i)) {
                                sum += rankSnapshot[j] / graph.getOutDegree(j);
                            }
                            newRankTarget[i] = base + dampingFactor * sum;
                            double d = Math.abs(rankSnapshot[i] - newRankTarget[i]);
                            if (d > localMax) localMax = d;
                        }
                        return localMax;
                    }));
                }

                double delta = 0.0;
                for (Future<Double> f : futures) {
                    try {
                        double d = f.get();
                        if (d > delta) delta = d;
                    } catch (InterruptedException | ExecutionException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                }

                double[] tmp = rank;
                rank = newRank;
                newRank = tmp;

                if (delta < epsilon) break;
            }
        } finally {
            executor.shutdown();
        }

        return rank;
    }

    private double[] computeThreadPool(Graph graph) {
        int n = graph.getNodeCount();
        List<List<Integer>> inEdges = graph.buildInEdges();

        double[] rank = initRank(n);
        double[] newRank = new double[n];
        double base = (1.0 - dampingFactor) / n;

        int chunkSize = Math.max(1, (n + threadCount - 1) / threadCount);
        int actualChunks = Math.min(threadCount, (n + chunkSize - 1) / chunkSize);

        ThreadPoolExecutor pool = (ThreadPoolExecutor) Executors.newFixedThreadPool(threadCount);

        try {
            for (int iter = 0; iter < maxIterations; iter++) {
                double[] rankSnapshot = rank;
                double[] newRankTarget = newRank;

                CountDownLatch latch = new CountDownLatch(actualChunks);
                DoubleAdder maxDelta = new DoubleAdder();

                for (int t = 0; t < actualChunks; t++) {
                    int start = t * chunkSize;
                    int end = Math.min(start + chunkSize, n);

                    pool.execute(() -> {
                        double localMax = 0.0;
                        for (int i = start; i < end; i++) {
                            double sum = 0.0;
                            for (int j : inEdges.get(i)) {
                                sum += rankSnapshot[j] / graph.getOutDegree(j);
                            }
                            newRankTarget[i] = base + dampingFactor * sum;
                            double d = Math.abs(rankSnapshot[i] - newRankTarget[i]);
                            if (d > localMax) localMax = d;
                        }
                        // DoubleAdder is not max-semantics, so use a CAS-loop for correctness
                        updateMax(maxDelta, localMax);
                        latch.countDown();
                    });
                }

                try {
                    latch.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }

                double delta = maxDelta.sum();

                double[] tmp = rank;
                rank = newRank;
                newRank = tmp;

                if (delta < epsilon) break;
            }
        } finally {
            pool.shutdown();
        }

        return rank;
    }

    private static synchronized void updateMax(DoubleAdder adder, double candidate) {
        double current = adder.sum();
        if (candidate > current) {
            adder.add(candidate - current);
        }
    }

    private static double[] initRank(int n) {
        double[] rank = new double[n];
        double v = 1.0 / n;
        for (int i = 0; i < n; i++) rank[i] = v;
        return rank;
    }
}