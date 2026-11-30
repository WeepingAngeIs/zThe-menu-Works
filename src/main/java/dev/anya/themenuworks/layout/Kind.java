package dev.anya.themenuworks.layout;

public enum Kind {
    IMAGE, TEXT, BUTTON, RECT, PROGRESS, STATUS;

    /** Working controls and actual loading information must not be obscured by decoration. */
    public boolean isProtected() {
        return this == BUTTON || isIndicator();
    }

    public boolean isIndicator() {
        return this == PROGRESS || this == STATUS;
    }
}
