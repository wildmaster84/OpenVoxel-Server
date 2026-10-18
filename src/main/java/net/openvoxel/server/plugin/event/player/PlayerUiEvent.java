package net.openvoxel.server.plugin.event.player;

import net.openvoxel.server.plugin.Player;
import net.openvoxel.server.plugin.ui.Ui;

/**
 * A player interacted with a server-driven UI (see
 * {@code net.openvoxel.server.plugin.ui.Ui}). Fires on the player's
 * connection thread and is delivered ONLY to the UI's holder plugin --
 * other plugins never see it, so UIs cannot be snooped or hijacked.
 *
 * <p>Actions:
 * <ul>
 *   <li>{@code "click"} -- a button was pressed; elementId is the button
 *       id. Preceded by the full state flush (below).</li>
 *   <li>{@code "text"} -- a text field's current value; elementId is the
 *       field id. Sent (with "toggle"/"change" for those controls)
 *       before every click and close, so handlers always see complete
 *       form state.</li>
 *   <li>{@code "toggle"} -- a toggle flipped; value is "true"/"false".
 *       Fires immediately on flip AND in the state flush.</li>
 *   <li>{@code "change"} -- a choice cycled; value is the newly selected
 *       option. Fires immediately on cycle AND in the state flush.</li>
 *   <li>{@code "close"} -- the UI ended; elementId is empty. Value is ""
 *       when the player dismissed it (ESC), or "replaced" when another
 *       plugin's UI opened over it.</li>
 * </ul>
 */
public class PlayerUiEvent extends PlayerEvent {
    private final Ui ui;
    private final int uiId;
    private final String elementId;
    private final String action;
    private final String value;

    public PlayerUiEvent(Player player, Ui ui, int uiId, String elementId,
                         String action, String value) {
        super(player);
        this.ui = ui;
        this.uiId = uiId;
        this.elementId = elementId;
        this.action = action;
        this.value = value;
    }

    /** The UI this event belongs to (title, holder). */
    public Ui getUi() { return ui; }

    /** The plugin that owns the UI -- always your own plugin when this
     *  event fires, since delivery is holder-scoped. */
    public Object getHolder() { return ui.getHolder(); }

    /** Server-assigned id of the UI this event belongs to. */
    public int getUiId() { return uiId; }

    /** The button/field/toggle/choice id, or "" for window-level
     *  actions ("close"). */
    public String getElementId() { return elementId; }

    /** "click", "text", "toggle", "change", or "close". */
    public String getAction() { return action; }

    /** The payload for the action (text, "true"/"false", selected
     *  option, "replaced"); empty for clicks. */
    public String getValue() { return value; }
}
