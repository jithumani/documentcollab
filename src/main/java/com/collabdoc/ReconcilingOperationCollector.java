package com.collabdoc;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Implementation of OperationCollector that provides reconciliation using operational transformation.
 * This ensures that all clients converge to the same document state regardless of operation order.
 */
public class ReconcilingOperationCollector<T> implements OperationCollector<T> {
    private final List<EditOperation<T>> operationLog;
    private final Set<String> appliedOperationIds;
    private final Map<String, List<EditOperation<T>>> pendingOperationsByUser;
    private final List<OperationListener<T>> listeners;
    private final ReentrantReadWriteLock lock;
    private int currentVersion;

    public ReconcilingOperationCollector() {
        this.operationLog = new ArrayList<>();
        this.appliedOperationIds = ConcurrentHashMap.newKeySet();
        this.pendingOperationsByUser = new ConcurrentHashMap<>();
        this.listeners = new CopyOnWriteArrayList<>();
        this.lock = new ReentrantReadWriteLock();
        this.currentVersion = 0;
    }

    @Override
    public java.util.concurrent.CompletableFuture<Void> submitOperation(EditOperation<T> operation) {
        return java.util.concurrent.CompletableFuture.runAsync(() -> {
            lock.writeLock().lock();
            try {
                // Add to user's pending operations
                String userId = operation.getUserId();
                pendingOperationsByUser.computeIfAbsent(userId, k -> new ArrayList<>()).add(operation);

                // Transform against all operations in the log
                EditOperation<T> transformedOperation = transformAgainstLog(operation);

                // Add to operation log
                operationLog.add(transformedOperation);
                currentVersion++;

                // Notify listeners
                notifyListeners(Collections.singletonList(transformedOperation));

            } finally {
                lock.writeLock().unlock();
            }
        });
    }

    private EditOperation<T> transformAgainstLog(EditOperation<T> operation) {
        EditOperation<T> transformed = operation;
        
        // Transform against all operations in the log (except from same user)
        for (EditOperation<T> logOp : operationLog) {
            if (!logOp.getUserId().equals(operation.getUserId())) {
                transformed = transformed.transform(logOp);
            }
        }
        
        return transformed;
    }

    @Override
    public List<EditOperation<T>> getPendingOperations() {
        lock.readLock().lock();
        try {
            List<EditOperation<T>> allPending = new ArrayList<>();
            for (List<EditOperation<T>> userOps : pendingOperationsByUser.values()) {
                allPending.addAll(userOps);
            }
            return allPending;
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public List<EditOperation<T>> getOperationsAfterVersion(int afterVersion) {
        lock.readLock().lock();
        try {
            if (afterVersion >= currentVersion) {
                return Collections.emptyList();
            }
            
            // Return operations from afterVersion to current
            // Since our log is 0-indexed and version counts operations applied
            return new ArrayList<>(operationLog.subList(afterVersion, operationLog.size()));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public void markOperationsApplied(List<String> operationIds) {
        lock.writeLock().lock();
        try {
            appliedOperationIds.addAll(operationIds);
            
            // Remove from pending operations
            for (String userId : pendingOperationsByUser.keySet()) {
                List<EditOperation<T>> userOps = pendingOperationsByUser.get(userId);
                userOps.removeIf(op -> operationIds.contains(getOperationId(op)));
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public int getLatestVersion() {
        lock.readLock().lock();
        try {
            return currentVersion;
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public void registerOperationListener(OperationListener<T> listener) {
        listeners.add(listener);
    }

    @Override
    public void unregisterOperationListener(OperationListener<T> listener) {
        listeners.remove(listener);
    }

    private void notifyListeners(List<EditOperation<T>> operations) {
        for (OperationListener<T> listener : listeners) {
            try {
                listener.onNewOperations(operations);
            } catch (Exception e) {
                // Don't let one listener failure affect others
                System.err.println("Listener notification failed: " + e.getMessage());
            }
        }
    }

    private String getOperationId(EditOperation<T> operation) {
        if (operation instanceof ListEditOperation) {
            return ((ListEditOperation<T>) operation).getOperationId();
        }
        return String.valueOf(operation.hashCode());
    }

    /**
     * Get the complete operation log.
     * @return all operations in order
     */
    public List<EditOperation<T>> getOperationLog() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(operationLog);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Reconcile a client's local operations against the server's operation log.
     * This is used when a client reconnects after being offline.
     * @param clientOperations the client's local operations
     * @return the reconciled operations that should be applied
     */
    public List<EditOperation<T>> reconcileClientOperations(List<EditOperation<T>> clientOperations) {
        lock.writeLock().lock();
        try {
            List<EditOperation<T>> reconciledOperations = new ArrayList<>();
            
            for (EditOperation<T> clientOp : clientOperations) {
                // Transform client operation against all operations in the log
                EditOperation<T> transformed = transformAgainstLog(clientOp);
                reconciledOperations.add(transformed);
                
                // Add to log
                operationLog.add(transformed);
                currentVersion++;
            }
            
            return reconciledOperations;
        } finally {
            lock.writeLock().unlock();
        }
    }
}