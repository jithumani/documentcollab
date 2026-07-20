package com.collabdoc;

/**
 * Interface for edit operations on a collaborative document.
 * Operations include insert, delete, and retain (no-op) operations.
 */
public interface EditOperation<T> {
    /**
     * Get the type of this operation.
     * @return the operation type
     */
    OperationType getType();

    /**
     * Get the position where this operation should be applied.
     * @return the position index
     */
    int getPosition();

    /**
     * Get the element(s) involved in this operation.
     * For insert operations, this is the element to insert.
     * For delete operations, this is the element being deleted (if known).
     * @return the element(s)
     */
    T getElement();

    /**
     * Get the length/count of elements affected by this operation.
     * @return the number of elements
     */
    int getLength();

    /**
     * Transform this operation against another concurrent operation.
     * This ensures that when two operations are applied in different orders,
     * the final document state converges to the same result.
     * @param other the concurrent operation to transform against
     * @return the transformed operation
     */
    EditOperation<T> transform(EditOperation<T> other);

    /**
     * Get the user/client ID that originated this operation.
     * @return the user ID
     */
    String getUserId();

    /**
     * Get the timestamp when this operation was created.
     * @return the timestamp in milliseconds
     */
    long getTimestamp();

    /**
     * Types of edit operations.
     */
    enum OperationType {
        INSERT,
        DELETE,
        RETAIN
    }
}