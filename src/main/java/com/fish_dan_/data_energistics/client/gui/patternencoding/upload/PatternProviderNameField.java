package com.fish_dan_.data_energistics.client.gui.patternencoding.upload;

import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;

import org.jspecify.annotations.NullMarked;
import org.lwjgl.glfw.GLFW;

/** A binding callback starts editing; Enter commits, while losing focus discards an unfinished name. */
@NullMarked
final class PatternProviderNameField extends TextField {

    private final PatternUploadActions actions;
    private final long group;
    private final long leaf;
    private final boolean openable;
    private final boolean renameable;
    private String savedName;

    PatternProviderNameField(String name, boolean renameable, boolean openable, long group, long leaf, PatternUploadActions actions) {
        this.savedName = name;
        this.renameable = renameable;
        this.actions = actions;
        this.group = group;
        this.leaf = leaf;
        this.openable = openable;
        addClass("terminal-field");
        addClass("terminal-upload-name");
        setText(name, false);
        setCursor(0);
        setTextRegexValidator(".{0,50}");
        setFocusable(false);
    }

    boolean openProvider() {
        if (!openable) return false;
        actions.open(group, leaf);
        return true;
    }

    @Override
    protected void onMouseDown(UIEvent event) {
        if (isEditable()) {
            super.onMouseDown(event);
            event.stopPropagation();
        }
    }

    boolean beginEditing() {
        if (!renameable) return false;
        setFocusable(true);
        focus();
        setCursor(getValue().length());
        setSelection(0, getValue().length());
        return true;
    }

    @Override
    protected void onKeyDown(UIEvent event) {
        if (event.keyCode == GLFW.GLFW_KEY_ENTER || event.keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            savedName = getValue();
            blur();
            actions.rename(group, leaf, savedName);
            event.stopPropagation();
        } else if (event.keyCode == GLFW.GLFW_KEY_ESCAPE) {
            blur();
            event.stopPropagation();
        } else super.onKeyDown(event);
    }

    @Override
    protected void onBlur(UIEvent event) {
        super.onBlur(event);
        setFocusable(false);
        setText(savedName, false);
        setCursor(0);
    }
}
