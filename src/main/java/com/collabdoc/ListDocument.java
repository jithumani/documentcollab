package com.collabdoc;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Concrete implementation of Document using a list-based model.
 * Thread-safe implementation with version tracking for reconciliation.
 */
public class ListDocument<T> implements Document<T> {
    private final List<T> elements;
    private int version;
    private final ReentrantReadWriteLock lock;

    public ListDocument() {
        this.elements = new ArrayList<>();
        this.version = 0;
        this.lock = new ReentrantReadWriteLock();
    }

    public ListDocument(List<T> initialElements) {
        this.elements = new ArrayList<>(initialElements);
        this.version = 0;
        this.lock = new ReentrantReadWriteLock();
    }

    @Override
    public List<T> getElements() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(elements);
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public void applyOperation(EditOperation<T> operation) {
        lock.writeLock().lock();
        try {
            switch (operation.getType()) {
                case INSERT:
                    applyInsert(operation);
                    version++;
                    break;
                case DELETE:
                    applyDelete(operation);
                    version++;
                    break;
                case RETAIN:
                    // No-op for retain operations, don't increment version
                    break;
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void applyInsert(EditOperation<T> operation) {
        int position = operation.getPosition();
        T element = operation.getElement();
        
        if (position < 0 || position > elements.size()) {
            throw new IndexOutOfBoundsException("Insert position " + position + 
                    " is out of bounds for document size " + elements.size());
        }
        
        elements.add(position, element);
    }

    private void applyDelete(EditOperation<T> operation) {
        int position = operation.getPosition();
        int length = operation.getLength();
        
        if (length <= 0) {
            return; // No-op for zero or negative length deletes
        }
        
        if (position < 0 || position >= elements.size()) {
            throw new IndexOutOfBoundsException("Delete position " + position + 
                    " is out of bounds for document size " + elements.size());
        }
        
        if (position + length > elements.size()) {
            // Truncate length if it exceeds document size
            length = elements.size() - position;
        }
        
        // Remove elements from position to position + length
        for (int i = 0; i < length; i++) {
            elements.remove(position);
        }
    }

    @Override
    public int getVersion() {
        lock.readLock().lock();
        try {
            return version;
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public int size() {
        lock.readLock().lock();
        try {
            return elements.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get a specific element at the given position.
     * @param position the position of the element
     * @return the element at that position
     */
    public T get(int position) {
        lock.readLock().lock();
        try {
            return elements.get(position);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Create a copy of this document.
     * @return a new document with the same elements
     */
    public ListDocument<T> copy() {
        lock.readLock().lock();
        try {
            return new ListDocument<>(this.elements);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Set the elements of this document (used for initialization).
     * @param newElements the new elements
     */
    public void setElements(List<T> newElements) {
        lock.writeLock().lock();
        try {
            elements.clear();
            elements.addAll(newElements);
        } finally {
            lock.writeLock().unlock();
        }
    }
}