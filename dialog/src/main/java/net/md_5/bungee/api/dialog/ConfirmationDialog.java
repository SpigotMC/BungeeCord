package net.md_5.bungee.api.dialog;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import lombok.experimental.Accessors;
import net.md_5.bungee.api.dialog.action.ActionButton;

/**
 * Represents a simple dialog with text and two actions at the bottom ("yes", "no").
 */
@Data
@ToString
@EqualsAndHashCode
@AllArgsConstructor
@Accessors(fluent = true)
public final class ConfirmationDialog implements Dialog
{

    @NonNull
    @Accessors(fluent = false)
    private DialogBase base;
    /**
     * The "yes" click action / bottom (appears on the left).
     */
    @NonNull
    private ActionButton yes;
    /**
     * The "no" click action / bottom (appears on the right).
     */
    @NonNull
    private ActionButton no;
}
