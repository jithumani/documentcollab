package com.collabdoc;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Interface for collecting and managing concurrent edit operations from multiple users.
 * This interface provides methods to submit operations from different clients
 * and retrieve operations that need to be applied for convergence.
 */
public interface OperationCollector<T> {
    /**
     * Submit an edit operation from a specific user.
     * This method should be thread-safe to handle concurrent submissions.
     * @param operation the edit operation to submit
     * @return a CompletableFuture that completes when the operation is processed
     */
    CompletableFuture<Void> submitOperation(EditOperation<T> operation);

    /**
     * Get all pending operations that have been submitted but not yet applied.
     * @return list of pending operations
     */
    List<EditOperation<T>> getPendingOperations();

    /**
     * Get operations that were submitted after a specific version.
     * This is used by clients to sync their local state.
     * @param afterVersion the version to get operations after
     * @return list of operations after the specified version
     */
    List<EditOperation<T>> getOperationsAfterVersion(int afterVersion);

    /**
     * Mark operations as applied/completed.
     * @param operationIds the IDs of operations to mark as applied
     */
    void markOperationsApplied(List<String> operationIds);

    /**
     * Get the current latest version known to the collector.
     * @return the latest version number
     */
    int getLatestVersion();

    /**
     * Register a listener to be notified when new operations are submitted.
     * @param listener the listener to register
     */
    void registerOperationListener(OperationListener<T> listener);

    /**
     * Unregister a previously registered listener.
     * @param listener the listener to unregister
     */
    void unregisterOperationListener(OperationListener<T> listener);
}