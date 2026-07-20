package com.collabdoc;

import java.util.Objects;
import java.util.UUID;

/**
 * Concrete implementation of EditOperation for list-based documents.
 * Implements operational transformation for concurrent edit reconciliation.
 */
public class ListEditOperation<T> implements EditOperation<T> {
    private final String operationId;
    private final OperationType type;
    private final int position;
    private final T element;
    private final int length;
    private final String userId;
    private final long timestamp;

    public ListEditOperation(OperationType type, int position, T element, String userId) {
        this.operationId = UUID.randomUUID().toString();
        this.type = type;
        this.position = position;
        this.element = element;
        this.length = 1;
        this.userId = userId;
        this.timestamp = System.currentTimeMillis();
    }

    public ListEditOperation(OperationType type, int position, int length, String userId) {
        this.operationId = UUID.randomUUID().toString();
        this.type = type;
        this.position = position;
        this.element = null;
        this.length = length;
        this.userId = userId;
        this.timestamp = System.currentTimeMillis();
    }

    @Override
    public OperationType getType() {
        return type;
    }

    @Override
    public int getPosition() {
        return position;
    }

    @Override
    public T getElement() {
        return element;
    }

    @Override
    public int getLength() {
        return length;
    }

    @Override
    public String getUserId() {
        return userId;
    }

    @Override
    public long getTimestamp() {
        return timestamp;
    }

    public String getOperationId() {
        return operationId;
    }

    /**
     * Transform this operation against another concurrent operation.
     * This is the core reconciliation logic - it ensures that when two operations
     * are applied in different orders, the final document state converges.
     */
    @Override
    public EditOperation<T> transform(EditOperation<T> other) {
        if (other.getType() == OperationType.RETAIN) {
            return this;
        }

        if (this.type == OperationType.RETAIN) {
            return other;
        }

        // Transform this operation against other based on operation types
        switch (this.type) {
            case INSERT:
                return transformInsertAgainst(other);
            case DELETE:
                return transformDeleteAgainst(other);
            default:
                return this;
        }
    }

    private EditOperation<T> transformInsertAgainst(EditOperation<T> other) {
        switch (other.getType()) {
            case INSERT:
                // Two concurrent inserts - use tie-breaking for same position
                if (this.position < other.getPosition()) {
                    // This insert comes before other
                    return this;
                } else if (this.position > other.getPosition()) {
                    // This insert comes after other, so shift position by 1
                    return new ListEditOperation<>(this.type, this.position + 1, this.element, this.userId);
                } else {
                    // Same position - use user ID for deterministic ordering
                    // This ensures both clients make the same decision
                    if (this.userId.compareTo(other.getUserId()) < 0) {
                        // This user comes first alphabetically, keep position
                        return this;
                    } else {
                        // This user comes after, shift position by 1
                        return new ListEditOperation<>(this.type, this.position + 1, this.element, this.userId);
                    }
                }
            case DELETE:
                // Insert against delete
                if (this.position < other.getPosition()) {
                    // Insert before delete, keep position
                    return this;
                } else if (this.position >= other.getPosition() && 
                           this.position < other.getPosition() + other.getLength()) {
                    // Insert within deleted range, shift to delete position
                    return new ListEditOperation<>(this.type, other.getPosition(), this.element, this.userId);
                } else {
                    // Insert after delete, shift left by delete length
                    return new ListEditOperation<>(this.type, this.position - other.getLength(), this.element, this.userId);
                }
            default:
                return this;
        }
    }

    private EditOperation<T> transformDeleteAgainst(EditOperation<T> other) {
        switch (other.getType()) {
            case INSERT:
                // Delete against insert
                if (this.position < other.getPosition()) {
                    // Delete before insert, keep position
                    return this;
                } else {
                    // Delete after or at insert, shift position right by 1
                    return new ListEditOperation<>(this.type, this.position + 1, this.length, this.userId);
                }
            case DELETE:
                // Two concurrent deletes - handle overlap
                int newStart = this.position;
                int newEnd = this.position + this.length;
                int otherStart = other.getPosition();
                int otherEnd = other.getPosition() + other.getLength();

                // Calculate overlap
                if (newEnd <= otherStart) {
                    // This delete comes completely before other, no overlap
                    return this;
                } else if (newStart >= otherEnd) {
                    // This delete comes completely after other, shift left by other's length
                    return new ListEditOperation<>(this.type, this.position - other.getLength(), this.length, this.userId);
                } else {
                    // There is overlap - for simplicity, we'll use a conservative approach
                    // Calculate how much of this delete remains after removing the overlap
                    int overlapStart = Math.max(newStart, otherStart);
                    int overlapEnd = Math.min(newEnd, otherEnd);
                    int overlapLength = overlapEnd - overlapStart;
                    
                    // The remaining length is original length minus overlap
                    int remainingLength = this.length - overlapLength;
                    
                    if (remainingLength <= 0) {
                        // Delete is completely overlapped, return no-op
                        return new ListEditOperation<>(OperationType.RETAIN, 0, 0, this.userId);
                    }
                    
                    // Calculate new position - if overlap was at start, move to after overlap
                    int newPosition;
                    if (overlapStart == newStart) {
                        // Overlap at beginning, move position to after overlap
                        newPosition = overlapEnd;
                    } else {
                        // Overlap not at beginning, keep original position
                        newPosition = newStart;
                    }
                    
                    // Adjust position based on other delete if needed
                    if (newStart > otherStart) {
                        newPosition -= other.getLength();
                    }
                    
                    return new ListEditOperation<>(this.type, newPosition, remainingLength, this.userId);
                }
            default:
                return this;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ListEditOperation<?> that = (ListEditOperation<?>) o;
        return position == that.position && 
               length == that.length && 
               timestamp == that.timestamp && 
               type == that.type && 
               Objects.equals(element, that.element) && 
               Objects.equals(userId, that.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(operationId, type, position, element, length, userId, timestamp);
    }

    @Override
    public String toString() {
        return "ListEditOperation{" +
                "type=" + type +
                ", position=" + position +
                ", element=" + element +
                ", length=" + length +
                ", userId='" + userId + '\'' +
                ", timestamp=" + timestamp +
                '}';
    }
}