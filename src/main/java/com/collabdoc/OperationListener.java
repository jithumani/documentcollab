package com.collabdoc;

import java.util.List;

/**
 * Listener interface for receiving notifications about new operations.
 * Implementations can react to new operations being submitted to the collector.
 */
@FunctionalInterface
public interface OperationListener<T> {
    /**
     * Called when new operations are submitted to the collector.
     * @param operations the new operations that were submitted
     */
    void onNewOperations(List<EditOperation<T>> operations);
}