package com.collabdoc;

import java.util.List;

/**
 * Interface for a collaborative document model.
 * A document is represented as a list of elements that can be edited concurrently.
 **/
public interface Document<T> {
    /**
     * Get the current state of the document as a list of elements.
     * @return the current document elements
     */
    List<T> getElements();

    /**
     * Apply an edit operation to the document.
     * @param operation the edit operation to apply
     */
    void applyOperation(EditOperation<T> operation);

    /**
     * Get the current version/revision of the document.
     * @return the document version
     */
    int getVersion();

    /**
     * Get the current size of the document.
     * @return the number of elements
     */
    int size();
}