package net.openvoxel.server.api;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.openvoxel.engine.net.Protocol;
import net.openvoxel.engine.net.packet.UiOpenPacket;
import net.openvoxel.server.api.Plugin;

/**
 * A server-described UI shown on a player's client (protocol v9).
 * Declarative and bounded by design: the server sends a small element
 * list and the client renders it with its own widgets. The server never
 * sends layout or rendering logic; the client enforces the same caps on
 * parse.
 *
 * <p><b>Ownership.</b> Every UI has a holder: the plugin that built it.
 * Interaction events ({@code PlayerUiEvent}) are delivered ONLY to the
 * holder's listeners -- other plugins cannot see, snoop, or hijack a
 * permissions GUI, and two plugins' UIs can never cross-talk. If one
 * plugin opens a UI over another plugin's UI, the previous holder gets a
 * {@code "close"} event with value {@code "replaced"}.
 *
 * <pre>{@code
 * player.openUi(Ui.builder(this, "Reactor Control")
 *         .label("status", "Core temperature: 812 C")
 *         .progress("heat", "Heat", 0.81f)
 *         .toggle("containment", "Containment field", true)
 *         .choice("mode", "Mode", 0, "Eco", "Normal", "Overdrive")
 *         .textField("target", "Target temp", "600")
 *         .separator()
 *         .button("apply", "Apply")
 *         .build());
 *
 * // later, live-update the open UI:
 * player.updateUi("heat", null, "0.85");
 * }</pre>
 *
 * <p>Windowed desktops ("computer" UIs) use windowSize, absolute
 * positions, image assets and rects:
 *
 * <pre>{@code
 * player.openUi(Ui.builder(this, "OpenOS")
 *         .windowSize(80, 80)
 *         .asset("wallpaper", getResourceBytes("icons/wallpaper.png"))
 *         .asset("icon.terminal", getResourceBytes("icons/terminal.png"))
 *         .image("wallpaper").at(0, 0, 100, 100)        // full-bleed
 *         .rect("taskbar", "#202228").at(0, 94, 100, 6)
 *         .image("app.terminal", "icon.terminal").at(8, 10, 10, 14)
 *         .label("clock", "12:00").at(88, 94, 10, 5)
 *         .build());
 * }</pre>
 *
 * <p>Draggable overlapping windows (computer-desktop style): the root
 * layer is the desktop; each window() is a movable frame whose content
 * is positioned in percent of the window:
 *
 * <pre>{@code
 * Ui.builder(this, "OpenOS")
 *   .windowSize(80, 80)
 *   .image("wallpaper").at(0, 0, 100, 100)                 // desktop
 *   .rect("taskbar", "#202228").at(0, 94, 100, 6)
 *   .window("term", "Terminal").at(10, 10, 50, 60)         // window
 *   .label("out0", "OpenOS Terminal").at(4, 4, 90, 8).inWindow("term")
 *   .textField("cmd", "type...", "").at(4, 84, 70, 10).inWindow("term")
 *   .button("run", "Run").at(76, 84, 20, 10).inWindow("term")
 *   .build();
 * }</pre>
 *
 * <p>Elements with an id can be updated in place via
 * {@code player.updateUi(id, newText, newValue)} (null = leave
 * unchanged). Interactions arrive as {@code PlayerUiEvent}: "click" for
 * buttons, "toggle"/"change" when a toggle/choice flips, "text" with
 * each text field's value (flushed before every click and close so the
 * handler always sees complete form state), and "close" on dismiss.
 */
public final class Ui {
    static final int LABEL = 1, BUTTON = 2, TEXT_FIELD = 3, TOGGLE = 4,
            CHOICE = 5, PROGRESS = 6, SPACER = 7, SEPARATOR = 8,
            IMAGE = 9, RECT = 10, WINDOW = 11, SLIDER = 12, SCROLLBOX = 13,
            INVENTORY_GRID = 14, ITEM_SLOT = 15, SCALEBOX = 16, HBOX = 17,
            VBOX = 18, PANEL = 19, PING_BARS = 20, PLAYER_PREVIEW = 21,
            MENU_BACKDROP = 22, NETWORK_BACKDROP = 23;

    static final class Element {
        final int type;
        final String id, text, value;
        String extra;
        int x, y, w, h; // % of panel; all-zero = automatic flow
        String windowId = ""; // parent window/group id; "" = root panel layer
        int color = -1; // text color 0xRRGGBB; -1 = theme default (v15)
        // ---- v16 widget options ----
        String bgColor = "";    // "#RRGGBB[AA]"; "" = theme default
        String hoverColor = ""; // "#RRGGBB[AA]"; "" = theme default
        int textScale = 100;    // percent 50..250
        int align = 0;          // label align 0 left / 1 center / 2 right
        int weight = 0;         // container child fill weight 0..100
        int pad = 0;            // container child padding px 0..64
        int crossAlign = 0;     // container cross-axis 0 fill 1 start 2 center 3 end
        Element(int type, String id, String text, String value, String extra) {
            this.type = type; this.id = id; this.text = text;
            this.value = value; this.extra = extra;
        }
    }

    private final Plugin holder;
    private final String title;
    private final List<Element> elements;
    private final Map<String, byte[]> assets;   // assetId -> PNG bytes
    private final int windowWPct, windowHPct;   // 0 = default size

    private Ui(Plugin holder, String title, List<Element> elements,
               Map<String, byte[]> assets, int windowWPct, int windowHPct) {
        this.holder = holder;
        this.title = title;
        this.elements = elements;
        this.assets = assets;
        this.windowWPct = windowWPct;
        this.windowHPct = windowHPct;
    }

    /** Starts a UI owned by {@code holder}. The holder is the only plugin
     *  that receives this UI's interaction events. */
    public static Builder builder(Plugin holder, String title) {
        if (holder == null) throw new IllegalArgumentException("holder plugin is required");
        return new Builder(holder, title);
    }

    /** The plugin that owns this UI (receives its events). */
    public Plugin getHolder() { return holder; }

    public String getTitle() { return title; }

    /** Image assets to push (UI_ASSET) before this UI opens. */
    public Map<String, byte[]> getAssets() { return assets; }

    /** Copies window size + title + element list into a UI_OPEN packet. */
    public void fill(UiOpenPacket p) {
        p.title = title;
        p.widthPct = windowWPct;
        p.heightPct = windowHPct;
        p.elements.clear();
        for (Element e : elements) {
            UiOpenPacket.Element oe = new UiOpenPacket.Element();
            oe.type = e.type;
            oe.id = e.id; oe.text = e.text; oe.value = e.value; oe.extra = e.extra;
            oe.x = e.x; oe.y = e.y; oe.w = e.w; oe.h = e.h;
            oe.windowId = e.windowId;
            oe.color = e.color;
            oe.bgColor = e.bgColor;
            oe.hoverColor = e.hoverColor;
            oe.textScale = e.textScale;
            oe.align = e.align;
            oe.weight = e.weight;
            oe.pad = e.pad;
            oe.crossAlign = e.crossAlign;
            p.elements.add(oe);
        }
    }

    public static final class Builder {
        private final Plugin holder;
        private final String title;
        private final List<Element> elements = new ArrayList<>();
        private final Map<String, byte[]> assets = new LinkedHashMap<>();
        private int windowWPct, windowHPct;

        private Builder(Plugin holder, String title) {
            this.holder = holder;
            this.title = cap(title, Protocol.UI_MAX_TITLE);
        }

        /** A static text line (not updatable). */
        public Builder label(String text) {
            return label("", text);
        }

        /** A text line that can be updated later via updateUi(id, ...). */
        public Builder label(String id, String text) {
            return add(new Element(LABEL, id(id), cap(text, Protocol.UI_MAX_TEXT), "", ""));
        }

        /** A clickable button; the id comes back as a "click" event. */
        public Builder button(String id, String text) {
            return add(new Element(BUTTON, id(id), cap(text, Protocol.UI_MAX_TEXT), "", ""));
        }

        /** A single-line text input. Its current value is reported as a
         *  "text" event before every click and close. */
        public Builder textField(String id, String placeholder, String initialValue) {
            return add(new Element(TEXT_FIELD, id(id),
                    cap(placeholder, Protocol.UI_MAX_TEXT),
                    cap(initialValue, Protocol.UI_MAX_TEXT), ""));
        }

        /** An on/off switch. Flips fire an immediate "toggle" event with
         *  value "true"/"false". */
        public Builder toggle(String id, String label, boolean initial) {
            return add(new Element(TOGGLE, id(id), cap(label, Protocol.UI_MAX_TEXT),
                    initial ? "true" : "false", ""));
        }

        /** A picker that cycles through {@code options} on click
         *  ("label: <current>"). Flips fire a "change" event with the
         *  newly selected option. Max 12 options, 32 chars each. */
        public Builder choice(String id, String label, int selected, String... options) {
            if (options == null || options.length == 0) {
                throw new IllegalArgumentException("choice needs at least one option");
            }
            if (options.length > Protocol.UI_MAX_OPTIONS) {
                throw new IllegalArgumentException(
                        "choice option cap (" + Protocol.UI_MAX_OPTIONS + ") exceeded");
            }
            for (String o : options) {
                if (o == null || o.indexOf('\n') >= 0 || o.length() > 32) {
                    throw new IllegalArgumentException("bad choice option: " + o);
                }
            }
            int sel = Math.floorMod(selected, options.length);
            return add(new Element(CHOICE, id(id), cap(label, Protocol.UI_MAX_TEXT),
                    options[sel], String.join("\n", options)));
        }

        /** A progress bar (fraction 0..1). Not interactive; update it
         *  with updateUi(id, null, fraction). */
        public Builder progress(String id, String label, float fraction) {
            float f = Math.max(0f, Math.min(1f, fraction));
            return add(new Element(PROGRESS, id(id), cap(label, Protocol.UI_MAX_TEXT),
                    Float.toString(f), ""));
        }

        /** An empty row (layout breathing room). */
        public Builder spacer() {
            return add(new Element(SPACER, "", "", "", ""));
        }

        /** A horizontal divider line. */
        public Builder separator() {
            return add(new Element(SEPARATOR, "", "", "", ""));
        }

        /** A solid-color rect ("#RRGGBB" or "#RRGGBBAA") -- window
         *  chrome, taskbars, backgrounds. Clickable when it has an id. */
        public Builder rect(String id, String colorHex) {
            validateColor(colorHex);
            return add(new Element(RECT, id(id), "", colorHex, ""));
        }

        /** Registers a PNG image asset (max 64KB, 256x256 px) under
         *  {@code assetId} for this UI's image() elements. Pushed to the
         *  client before the UI opens; decoded and cached there. */
        public Builder asset(String assetId, byte[] png) {
            if (assets.size() >= Protocol.UI_MAX_ASSETS
                    && !assets.containsKey(assetId)) {
                throw new IllegalStateException(
                        "UI asset cap (" + Protocol.UI_MAX_ASSETS + ") exceeded");
            }
            if (png == null || png.length == 0
                    || png.length > Protocol.UI_MAX_ASSET_BYTES) {
                throw new IllegalArgumentException("asset '" + assetId
                        + "' must be 1.." + Protocol.UI_MAX_ASSET_BYTES + " bytes");
            }
            assets.put(id(assetId), png);
            return this;
        }

        /** An image showing a registered asset. Clickable ("click"
         *  event) when it has an id; updateUi(id, null, assetId) swaps
         *  the image in place. */
        public Builder image(String id, String assetId) {
            return add(new Element(IMAGE, id(id), "", "", id(assetId)));
        }

        /** A non-clickable image showing a registered asset. */
        public Builder image(String assetId) {
            return image("", assetId);
        }

        /** Declares a draggable, overlapping window group. {@code at()}
         *  sets its initial rect in percent of the panel (default
         *  15,15,60,60). Elements tagged with {@link #inWindow(String)}
         *  lay out inside the window's content area (percent of the
         *  window) and move with it. The client owns chrome, z-order and
         *  dragging; the window's [x] button fires a "close" event with
         *  elementId = windowId and value "window". Windows are declared
         *  in z-order: later windows start on top. */
        public Builder window(String windowId, String title) {
            return add(new Element(WINDOW, id(windowId),
                    cap(title, Protocol.UI_MAX_TITLE), "", ""));
        }

        /** Window with a custom title bar: a left-to-right gradient from
         *  {@code barStart} to {@code barEnd} ("#RRGGBB" or "#RRGGBBAA";
         *  pass the same color twice for a flat bar). Omitted (the
         *  two-arg form) keeps the client theme chrome. The client renders
         *  whatever colors arrive -- theming stays in the plugin. */
        public Builder window(String windowId, String title,
                              String barStart, String barEnd) {
            validateColor(barStart);
            validateColor(barEnd);
            return add(new Element(WINDOW, id(windowId),
                    cap(title, Protocol.UI_MAX_TITLE), barStart, barEnd));
        }

        /** Puts the PREVIOUS element into the window declared by
         *  {@link #window(String, String)}. Its at() position is then in
         *  percent of the window's content area instead of the panel. */
        public Builder inWindow(String windowId) {
            return inGroup(windowId);
        }

        /** Puts the PREVIOUS element inside a container group: a window
         *  ({@link #window(String, String)}), or one of the layout
         *  containers ({@link #panel}, {@link #scaleBox}, {@link #vbox},
         *  {@link #hbox}, {@link #scrollBox}). The group must be declared
         *  BEFORE its children. */
        public Builder inGroup(String groupId) {
            if (elements.isEmpty()) {
                throw new IllegalStateException("inGroup() with no preceding element");
            }
            elements.get(elements.size() - 1).windowId = id(groupId);
            return this;
        }

        // ---- v16 widget options ----

        /** Text scale of the PREVIOUS text-bearing element, in percent
         *  (50..250; 100 = default). */
        public Builder textScale(int pct) {
            last("textScale");
            elements.get(elements.size() - 1).textScale = clamp(pct, 50, 250);
            return this;
        }

        /** Horizontal text alignment of the PREVIOUS label: 0 left (default),
         *  1 center, 2 right. The label spans its element box, so this
         *  matters for positioned elements and container children. */
        public Builder align(int align) {
            last("align");
            elements.get(elements.size() - 1).align = clamp(align, 0, 2);
            return this;
        }

        /** Background and hover colors of the PREVIOUS button-family element
         *  ("#RRGGBB" or "#RRGGBBAA"; "" keeps the theme default). */
        public Builder colors(String bg, String hover) {
            last("colors");
            if (bg != null && !bg.isEmpty()) validateColor(bg);
            if (hover != null && !hover.isEmpty()) validateColor(hover);
            Element e = elements.get(elements.size() - 1);
            e.bgColor = bg == null ? "" : bg;
            e.hoverColor = hover == null ? "" : hover;
            return this;
        }

        /** Fill weight (0..100) of the PREVIOUS element inside a stacking
         *  container (vbox/hbox/scrollBox): 0 = desired size, 100 = take the
         *  remaining space. */
        public Builder weight(int weight) {
            last("weight");
            elements.get(elements.size() - 1).weight = clamp(weight, 0, 100);
            return this;
        }

        /** Padding in px (0..64) around the PREVIOUS container child. */
        public Builder padding(int pad) {
            last("padding");
            elements.get(elements.size() - 1).pad = clamp(pad, 0, 64);
            return this;
        }

        /** Cross-axis alignment of the PREVIOUS container child: 0 fill
         *  (default), 1 start, 2 center, 3 end. */
        public Builder crossAlign(int align) {
            last("crossAlign");
            elements.get(elements.size() - 1).crossAlign = clamp(align, 0, 3);
            return this;
        }

        // ---- v16 elements ----

        /** A horizontal slider (fraction 0..1). Dragging scrubs it; the
         *  release fires a "change" event with value "0.000".."1.000".
         *  updateUi(id, null, fraction) moves it from the server. */
        public Builder slider(String id, String label, float fraction) {
            float f = Math.max(0f, Math.min(1f, fraction));
            return add(new Element(SLIDER, id(id), cap(label, Protocol.UI_MAX_TEXT),
                    Float.toString(f), ""));
        }

        /** A vertical scroll container: children stack top-to-bottom and the
         *  wheel scrolls them. Children use {@link #inGroup(String)}. */
        public Builder scrollBox(String id) {
            return scrollBox(id, 4);
        }

        public Builder scrollBox(String id, int spacing) {
            return add(new Element(SCROLLBOX, id(id), "", "",
                    "spacing=" + clamp(spacing, 0, 64)));
        }

        /** A design-space container: children position in px of a
         *  {@code designW x designH} canvas that is scaled to fit the box
         *  (e.g. 854x480 for a 16:9 layout). */
        public Builder scaleBox(String id, int designW, int designH) {
            return add(new Element(SCALEBOX, id(id), "", "",
                    "w=" + Math.max(16, designW) + ";h=" + Math.max(16, designH)));
        }

        /** A horizontal stacking container (children left-to-right). */
        public Builder hbox(String id) {
            return add(new Element(HBOX, id(id), "", "", ""));
        }

        /** A vertical stacking container (children top-to-bottom). */
        public Builder vbox(String id) {
            return add(new Element(VBOX, id(id), "", "", ""));
        }

        /** A colored panel that also acts as a container: children are
         *  positioned in percent of the panel and scale with it. */
        public Builder panel(String id, String fillColor) {
            if (fillColor != null && !fillColor.isEmpty()) validateColor(fillColor);
            return add(new Element(PANEL, id(id), "", fillColor == null ? "" : fillColor, ""));
        }

        public Builder panel(String id, String fillColor, String borderColor, int borderWidth) {
            if (fillColor != null && !fillColor.isEmpty()) validateColor(fillColor);
            validateColor(borderColor);
            return add(new Element(PANEL, id(id), "", fillColor == null ? "" : fillColor,
                    "border=" + borderColor + ";bw=" + clamp(borderWidth, 1, 16)));
        }

        /** A grid of live inventory slots bound to a slot base
         *  ("player" or "container") starting at index {@code start}. */
        public Builder inventoryGrid(String id, String slotBase, int start, int count) {
            return inventoryGrid(id, slotBase, start, count, 30, 4, false);
        }

        public Builder inventoryGrid(String id, String slotBase, int start, int count,
                                     int slotSize, int spacing, boolean vertical) {
            if (count < 1 || count > 54) {
                throw new IllegalArgumentException("inventoryGrid: count 1..54");
            }
            return add(new Element(INVENTORY_GRID, id(id), "",
                    id(slotBase) + ":" + Math.max(0, start),
                    "count=" + count + ";slotSize=" + clamp(slotSize, 8, 64)
                            + ";spacing=" + clamp(spacing, 0, 32)
                            + ";dir=" + (vertical ? "vertical" : "horizontal")));
        }

        /** A single slot bound to a live inventory address ("player:3",
         *  "container:0", "main_hand", "off_hand"). */
        public Builder itemSlot(String id, String binding) {
            return add(new Element(ITEM_SLOT, id(id), "", id(binding), ""));
        }

        /** A single slot showing a static item stack (not bound). */
        public Builder itemSlot(String id, String material, int count) {
            return add(new Element(ITEM_SLOT, id(id), "",
                    "item:" + id(material) + ":" + clamp(count, 1, 64), ""));
        }

        /** Signal-strength bars (0..5). */
        public Builder pingBars(String id, int level) {
            return add(new Element(PING_BARS, id(id), "",
                    Integer.toString(clamp(level, 0, 5)), ""));
        }

        /** A 3D player preview (model/skin/pose via the preview* modifiers). */
        public Builder playerPreview(String id) {
            return add(new Element(PLAYER_PREVIEW, id(id), "", "", ""));
        }

        public Builder previewModel(String path) {
            return preview("model", path);
        }
        public Builder previewSkin(String path) {
            return preview("skin", path);
        }
        public Builder previewPose(String pose) {
            return preview("pose", pose);
        }
        public Builder previewSpin(boolean spin) {
            return preview("spin", spin ? "true" : "false");
        }
        public Builder previewYaw(float deg) {
            return preview("yaw", Float.toString(deg));
        }
        public Builder previewZoom(float zoom) {
            return preview("zoom", Float.toString(zoom));
        }

        /** The animated menu backdrop (full-bleed). Position with at(). */
        public Builder menuBackdrop() {
            return add(new Element(MENU_BACKDROP, "", "", "", ""));
        }

        /** The network-node backdrop (full-bleed). Position with at(). */
        public Builder networkBackdrop() {
            return add(new Element(NETWORK_BACKDROP, "", "", "", ""));
        }

        private Builder preview(String key, String value) {
            last(key);
            Element e = elements.get(elements.size() - 1);
            if (e.type != PLAYER_PREVIEW) {
                throw new IllegalStateException("preview*() must follow playerPreview()");
            }
            String kv = key + "=" + (value == null ? "" : value);
            e.extra = e.extra.isEmpty() ? kv : e.extra + ";" + kv;
            return this;
        }

        private void last(String what) {
            if (elements.isEmpty()) {
                throw new IllegalStateException(what + "() with no preceding element");
            }
        }

        private static int clamp(int v, int lo, int hi) {
            return v < lo ? lo : (v > hi ? hi : v);
        }

        /** Positions the PREVIOUS element absolutely, in percent of the
         *  panel (0..100). Unpositioned elements stack vertically in the
         *  content area; positioned ones are how desktops/windows are
         *  built (wallpaper at 0,0,100,100; icons on a grid; a taskbar
         *  rect along the bottom). */
        public Builder at(int x, int y, int w, int h) {
            if (elements.isEmpty()) {
                throw new IllegalStateException("at() with no preceding element");
            }
            if (w <= 0 || h <= 0 || x < 0 || y < 0 || x > 100 || y > 100
                    || w > 100 || h > 100) {
                throw new IllegalArgumentException("at(): x/y 0..100, w/h 1..100");
            }
            Element e = elements.get(elements.size() - 1);
            e.x = x; e.y = y; e.w = w; e.h = h;
            return this;
        }

        /** Sets the text color of the PREVIOUS text-bearing element
         *  (label, button, progress label) as 0xRRGGBB. Default keeps the
         *  theme color -- use this for themed UIs (light window content
         *  with dark text, colored taskbar clocks, ...). */
        public Builder textColor(int rgb) {
            if (elements.isEmpty()) {
                throw new IllegalStateException("textColor() with no preceding element");
            }
            if (rgb < 0 || rgb > 0xFFFFFF) {
                throw new IllegalArgumentException("textColor: 0xRRGGBB");
            }
            elements.get(elements.size() - 1).color = rgb;
            return this;
        }

        /** Sizes the window as a percent of the screen (10..100 each).
         *  Default (unset) is the compact auto-sized form window. */
        public Builder windowSize(int wPct, int hPct) {
            if (wPct < 10 || wPct > 100 || hPct < 10 || hPct > 100) {
                throw new IllegalArgumentException("windowSize: 10..100");
            }
            this.windowWPct = wPct;
            this.windowHPct = hPct;
            return this;
        }

        private Builder add(Element e) {
            if (elements.size() >= Protocol.UI_MAX_ELEMENTS) {
                throw new IllegalStateException(
                        "UI element cap (" + Protocol.UI_MAX_ELEMENTS + ") exceeded");
            }
            elements.add(e);
            return this;
        }

        public Ui build() {
            return new Ui(holder, title, new ArrayList<>(elements),
                    new LinkedHashMap<>(assets), windowWPct, windowHPct);
        }

        private static String id(String s) { return cap(s, Protocol.UI_MAX_ID); }

        private static String cap(String s, int max) {
            if (s == null) return "";
            return s.length() <= max ? s : s.substring(0, max);
        }

        private static void validateColor(String hex) {
            try {
                String h = hex.startsWith("#") ? hex.substring(1) : hex;
                if (h.length() != 6 && h.length() != 8) throw new NumberFormatException();
                Long.parseLong(h, 16);
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("bad color (want #RRGGBB or #RRGGBBAA): " + hex);
            }
        }
    }
}
