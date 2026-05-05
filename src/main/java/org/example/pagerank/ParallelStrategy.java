package org.example.pagerank;

public enum ParallelStrategy {
    SEQUENTIAL,
    FORK_JOIN,
    EXECUTOR_SERVICE,
    THREAD_POOL
}