package dev.anya.themenuworks.layout;

import java.util.ArrayDeque;
import java.util.Deque;

/** Record the state once before each gesture, then mutate the editor's own layout. */
public final class UndoHistory {
    private final int capacity;
    private final Deque<Layout> undo = new ArrayDeque<>();
    private final Deque<Layout> redo = new ArrayDeque<>();

    public UndoHistory(int capacity) {
        if (capacity < 1 || capacity > 256) throw new IllegalArgumentException("Undo capacity must be 1..256");
        this.capacity = capacity;
    }

    public void reset(Layout current) {
        undo.clear();
        redo.clear();
    }

    public void record(Layout beforeChange) {
        push(undo, beforeChange);
        redo.clear();
    }

    public boolean canUndo() { return !undo.isEmpty(); }
    public boolean canRedo() { return !redo.isEmpty(); }

    public Layout undo(Layout current) {
        if (undo.isEmpty()) return current.copy();
        push(redo, current);
        return undo.removeLast().copy();
    }

    public Layout redo(Layout current) {
        if (redo.isEmpty()) return current.copy();
        push(undo, current);
        return redo.removeLast().copy();
    }

    private void push(Deque<Layout> target, Layout layout) {
        target.addLast(layout.copy());
        while (target.size() > capacity) target.removeFirst();
    }
}
